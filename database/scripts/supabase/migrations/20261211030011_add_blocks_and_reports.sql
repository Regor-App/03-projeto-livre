-- Moderation records are private; access is restricted to scoped RPCs.
create table public.user_blocks (
 blocker_id uuid not null references public.profiles(id) on delete cascade,
 blocked_id uuid not null references public.profiles(id) on delete cascade,
 created_at timestamptz not null default now(),
 primary key (blocker_id, blocked_id),
 check (blocker_id <> blocked_id)
);
create index user_blocks_blocked_idx on public.user_blocks(blocked_id);
alter table public.user_blocks enable row level security;
revoke all on table public.user_blocks from public, anon, authenticated;

create table public.user_reports (
 id uuid primary key default gen_random_uuid(),
 reporter_id uuid not null references public.profiles(id) on delete cascade,
 reported_id uuid not null references public.profiles(id) on delete cascade,
 reason text not null check (reason in ('harassment','spam','impersonation','inappropriate','other')),
 status text not null default 'pending' check (status in ('pending','reviewed','dismissed')),
 created_at timestamptz not null default now(),
 check (reporter_id <> reported_id)
);
create unique index user_reports_pending_unique on public.user_reports(reporter_id,reported_id) where status='pending';
create index user_reports_reporter_time_idx on public.user_reports(reporter_id,created_at);
create index user_reports_reported_idx on public.user_reports(reported_id);
alter table public.user_reports enable row level security;
revoke all on table public.user_reports from public, anon, authenticated;

-- The pair lock serializes block/unblock and friendship mutations.
create function regor_friends_private.lock_pair(a uuid,b uuid) returns void
language sql security invoker set search_path=''
as $$ select pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended(least(a,b)::text || greatest(a,b)::text, 710)) $$;
create function regor_friends_private.is_blocked(a uuid,b uuid) returns boolean
language sql stable security invoker set search_path=''
as $$ select exists(select 1 from public.user_blocks x where
 (x.blocker_id=a and x.blocked_id=b) or (x.blocker_id=b and x.blocked_id=a)) $$;
revoke all on function regor_friends_private.lock_pair(uuid,uuid),regor_friends_private.is_blocked(uuid,uuid) from public,anon,authenticated;

create or replace function regor_friends_private.search_profiles(search_name text)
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
      and not regor_friends_private.is_blocked((select auth.uid()),p.id)
      and char_length(btrim(search_name)) <= 60
      and (btrim(search_name) = '' or strpos(lower(p.display_name), lower(btrim(search_name))) > 0)
    order by lower(p.display_name), p.id
    limit 30
$$;
create or replace function regor_friends_private.connections()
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
      and not regor_friends_private.is_blocked((select auth.uid()),p.id)
    order by lower(p.display_name), p.id
$$;
create or replace function regor_friends_private.act(target_id uuid, action_name text)
returns boolean
language plpgsql security definer set search_path = ''
as $$
declare
    actor uuid := auth.uid();
begin
    if actor is null or target_id is null or actor = target_id then
        return false;
    end if;
    perform regor_friends_private.lock_pair(actor,target_id);
    if regor_friends_private.is_blocked(actor,target_id) then return false; end if;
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

-- Compatibility: old clients cannot bypass blocks through legacy discovery.
create or replace function public.discover_profiles(search_name text default '')
returns table (display_name text,bio text)
language sql stable security invoker set search_path=''
as $$ select p.display_name,p.bio from regor_friends_private.search_profiles(search_name) p $$;

create function regor_friends_private.block_action(target_id uuid, action_name text) returns boolean
language plpgsql security definer set search_path=''
as $$
declare actor uuid := auth.uid();
begin
 if actor is null or target_id is null or actor=target_id then return false; end if;
 perform regor_friends_private.lock_pair(actor,target_id);
 if action_name='unblock' then
   delete from public.user_blocks where blocker_id=actor and blocked_id=target_id;
   return found;
 elsif action_name='block' then
   if not exists(select 1 from public.profiles where id=actor) or not (
     exists(select 1 from public.profiles where id=target_id and discoverable)
     or exists(select 1 from public.friendships where
       (requester_id=actor and recipient_id=target_id) or (requester_id=target_id and recipient_id=actor))
     or exists(select 1 from public.user_blocks where blocker_id=actor and blocked_id=target_id)
   ) then return false; end if;
   insert into public.user_blocks(blocker_id,blocked_id) values(actor,target_id) on conflict do nothing;
   delete from public.friendships where status in ('pending','accepted') and
     ((requester_id=actor and recipient_id=target_id) or (requester_id=target_id and recipient_id=actor));
   return true;
 end if;
 return false;
end $$;

create function regor_friends_private.blocked_people()
returns table(id uuid,display_name text,bio text,relationship text)
language sql stable security definer set search_path=''
as $$
 select p.id,p.display_name,''::text,'blocked'::text from public.user_blocks b
 join public.profiles p on p.id=b.blocked_id
 where b.blocker_id=(select auth.uid()) and (select auth.uid()) is not null
 order by lower(p.display_name),p.id
$$;

create function regor_friends_private.report_person(target_id uuid, reason_name text) returns boolean
language plpgsql security definer set search_path=''
as $$
declare actor uuid := auth.uid();
begin
 if actor is null or target_id is null or actor=target_id or reason_name is null
   or reason_name not in ('harassment','spam','impersonation','inappropriate','other') then return false; end if;
 perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended(actor::text, 711));
 if not exists(select 1 from public.profiles where id=actor) or not (
   exists(select 1 from public.profiles where id=target_id and discoverable)
   or exists(select 1 from public.friendships where (requester_id=actor and recipient_id=target_id)
     or (requester_id=target_id and recipient_id=actor))
   or exists(select 1 from public.user_blocks where blocker_id=actor and blocked_id=target_id)
 ) then return false; end if;
 if (select count(*) from public.user_reports where reporter_id=actor and created_at > now()-interval '24 hours') >= 20 then return false; end if;
 insert into public.user_reports(reporter_id,reported_id,reason) values(actor,target_id,reason_name)
 on conflict do nothing;
 return found;
end $$;

revoke all on function regor_friends_private.block_action(uuid,text),regor_friends_private.blocked_people(),regor_friends_private.report_person(uuid,text) from public,anon,authenticated;
grant execute on function regor_friends_private.block_action(uuid,text),regor_friends_private.blocked_people(),regor_friends_private.report_person(uuid,text) to authenticated;

create function public.friend_block(target_id uuid,action_name text) returns boolean
language sql security invoker set search_path=''
as $$ select regor_friends_private.block_action(target_id,action_name) $$;
create function public.friend_blocked() returns table(id uuid,display_name text,bio text,relationship text)
language sql stable security invoker set search_path=''
as $$ select * from regor_friends_private.blocked_people() $$;
create function public.friend_report(target_id uuid,reason_name text) returns boolean
language sql security invoker set search_path=''
as $$ select regor_friends_private.report_person(target_id,reason_name) $$;
revoke all on function public.friend_block(uuid,text),public.friend_blocked(),public.friend_report(uuid,text) from public,anon,authenticated;
grant execute on function public.friend_block(uuid,text),public.friend_blocked(),public.friend_report(uuid,text) to authenticated;
