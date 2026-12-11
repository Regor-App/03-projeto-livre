-- Friendships are accessible only through authenticated, actor-scoped RPCs.
create schema regor_friends_private;
revoke all on schema regor_friends_private from public, anon, authenticated;
grant usage on schema regor_friends_private to authenticated;

create table public.friendships (
    requester_id uuid not null references public.profiles(id) on delete cascade,
    recipient_id uuid not null references public.profiles(id) on delete cascade,
    status text not null default 'pending' check (status in ('pending','accepted','declined')),
    created_at timestamptz not null default now(),
    primary key (requester_id, recipient_id),
    check (requester_id <> recipient_id)
);
create unique index friendships_unique_pair
    on public.friendships (least(requester_id, recipient_id), greatest(requester_id, recipient_id));
create index friendships_recipient_idx on public.friendships (recipient_id);
alter table public.friendships enable row level security;
revoke all on table public.friendships from public, anon, authenticated;

create function regor_friends_private.search_profiles(search_name text)
returns table (id uuid, display_name text, bio text, relationship text)
language sql stable security definer set search_path = ''
as $$
    select p.id, p.display_name, p.bio::text,
           case when f.status = 'accepted' then 'friend'
                when f.status = 'declined' then 'unavailable'
                when f.requester_id = (select auth.uid()) then 'outgoing'
                when f.recipient_id = (select auth.uid()) then 'incoming'
                else 'none' end
    from public.profiles p
    left join public.friendships f
      on least(f.requester_id, f.recipient_id) = least(p.id, (select auth.uid()))
     and greatest(f.requester_id, f.recipient_id) = greatest(p.id, (select auth.uid()))
    where (select auth.uid()) is not null
      and p.discoverable and p.id <> (select auth.uid())
      and char_length(btrim(search_name)) <= 60
      and (btrim(search_name) = '' or strpos(lower(p.display_name), lower(btrim(search_name))) > 0)
    order by lower(p.display_name), p.id
    limit 30
$$;

create function regor_friends_private.connections()
returns table (id uuid, display_name text, bio text, relationship text)
language sql stable security definer set search_path = ''
as $$
    select p.id, p.display_name, ''::text,
           case when f.status = 'accepted' then 'friend'
                when f.requester_id = (select auth.uid()) then 'outgoing'
                else 'incoming' end
    from public.friendships f
    join public.profiles p on p.id = case when f.requester_id = (select auth.uid())
                                        then f.recipient_id else f.requester_id end
    where (select auth.uid()) is not null
      and ((select auth.uid()) = f.requester_id or (select auth.uid()) = f.recipient_id)
      and f.status in ('pending','accepted')
    order by lower(p.display_name), p.id
$$;

create function regor_friends_private.act(target_id uuid, action_name text)
returns boolean
language plpgsql security definer set search_path = ''
as $$
declare
    actor uuid := auth.uid();
begin
    if actor is null or target_id is null or actor = target_id then
        return false;
    end if;
    case action_name
        when 'request' then
            -- Both accounts opt in; an explicit request reveals only the sender's name.
            perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended(actor::text, 0));
            if not exists (select 1 from public.profiles where id = actor and discoverable)
                or not exists (select 1 from public.profiles where id = target_id and discoverable)
                or (select count(*) from public.friendships where requester_id = actor and status = 'pending') >= 30
            then return false;
            end if;
            insert into public.friendships (requester_id, recipient_id)
            values (actor, target_id) on conflict do nothing;
            return found;
        when 'accept' then
            update public.friendships set status = 'accepted'
            where requester_id = target_id and recipient_id = actor and status = 'pending';
            return found;
        when 'decline' then
            -- Keep a declined pair to prevent repeated unsolicited requests.
            update public.friendships set status = 'declined'
            where requester_id = target_id and recipient_id = actor and status = 'pending';
            return found;
        when 'cancel' then
            delete from public.friendships
            where requester_id = actor and recipient_id = target_id and status = 'pending';
            return found;
        when 'remove' then
            delete from public.friendships
            where status = 'accepted' and
                ((requester_id = actor and recipient_id = target_id) or
                 (recipient_id = actor and requester_id = target_id));
            return found;
        else return false;
    end case;
end
$$;

revoke all on all functions in schema regor_friends_private from public, anon, authenticated;
grant execute on function regor_friends_private.search_profiles(text),
    regor_friends_private.connections(), regor_friends_private.act(uuid,text) to authenticated;

-- Public RPC entry points run as invoker; privileged functions remain in a non-exposed schema.
create function public.friend_search(search_name text default '')
returns table (id uuid, display_name text, bio text, relationship text)
language sql stable security invoker set search_path = ''
as $$ select * from regor_friends_private.search_profiles(search_name) $$;

create function public.friend_connections()
returns table (id uuid, display_name text, bio text, relationship text)
language sql stable security invoker set search_path = ''
as $$ select * from regor_friends_private.connections() $$;

create function public.friend_action(target_id uuid, action_name text)
returns boolean
language sql security invoker set search_path = ''
as $$ select regor_friends_private.act(target_id, action_name) $$;

revoke all on function public.friend_search(text), public.friend_connections(),
    public.friend_action(uuid,text) from public, anon, authenticated;
grant execute on function public.friend_search(text), public.friend_connections(),
    public.friend_action(uuid,text) to authenticated;
