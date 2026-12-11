-- Regor baseline: run as the database owner on a fresh Supabase PostgreSQL 15+ project.
-- Assumptions: auth.users, auth.uid(), Supabase roles and gen_random_uuid() already exist.
-- Desktop RPC contracts and private authorization are preserved from existing SQL.
-- Backend JDBC tables were inferred from service queries; no canonical DDL was present.
-- Username is optional (desktop onboarding does not supply it); profiles default private.
-- Text CHECK constraints represent Java enum values because JDBC binds strings.
-- Polymorphic likes use checked target kinds and cleanup triggers rather than a single FK.
-- JDBC uses a trusted server-only role with access to these tables and RLS bypass.
-- Provision the private Storage bucket (default media) separately; no bucket or user seed data.
-- This is a fresh-install baseline, not an upgrade of arbitrary existing tables.
begin;

create table if not exists public.profiles (
    id uuid primary key references auth.users (id) on delete cascade,
    display_name text not null,
    bio varchar(500) not null default '' check (char_length(bio) <= 160),
    discoverable boolean not null default false,
    username text unique check (username ~ '^[a-z0-9_.]{3,32} not null default now(),
    constraint profiles_display_name_valid check (
        char_length(display_name) between 1 and 60
        and display_name ~ '[^[:space:]]'
    )
);

alter table public.profiles enable row level security;

revoke all on table public.profiles from public, anon, authenticated;
grant select on table public.profiles to authenticated;
grant insert (id, display_name) on table public.profiles to authenticated;
grant update (display_name) on table public.profiles to authenticated;

drop policy if exists profiles_select_own on public.profiles;
create policy profiles_select_own on public.profiles for select to authenticated
    using ((select auth.uid()) = id);

drop policy if exists profiles_insert_own on public.profiles;
create policy profiles_insert_own on public.profiles for insert to authenticated
    with check ((select auth.uid()) = id);

drop policy if exists profiles_update_own on public.profiles;
create policy profiles_update_own on public.profiles for update to authenticated
    using ((select auth.uid()) = id)
    with check ((select auth.uid()) = id);),
    avatar_path text,
    is_private boolean not null default true,
    created_at timestamptz not null default now(),
    constraint profiles_display_name_valid check (
        char_length(display_name) between 1 and 60
        and display_name ~ '[^[:space:]]'
    )
);

alter table public.profiles enable row level security;

revoke all on table public.profiles from public, anon, authenticated;
grant select on table public.profiles to authenticated;
grant insert (id, display_name) on table public.profiles to authenticated;
grant update (display_name) on table public.profiles to authenticated;

drop policy if exists profiles_select_own on public.profiles;
create policy profiles_select_own on public.profiles for select to authenticated
    using ((select auth.uid()) = id);

drop policy if exists profiles_insert_own on public.profiles;
create policy profiles_insert_own on public.profiles for insert to authenticated
    with check ((select auth.uid()) = id);

drop policy if exists profiles_update_own on public.profiles;
create policy profiles_update_own on public.profiles for update to authenticated
    using ((select auth.uid()) = id)
    with check ((select auth.uid()) = id);

grant insert (bio), update (bio) on table public.profiles to authenticated;


grant insert (discoverable), update (discoverable) on table public.profiles to authenticated;

-- Keep direct access to the table under the existing own-profile policies.
create or replace function public.discover_profiles(search_name text default '')
returns table (display_name text, bio text)
language sql
stable
security definer
set search_path = ''
as $$
    select p.display_name, p.bio::text
    from public.profiles as p
    where p.discoverable
      and p.id <> (select auth.uid())
      and char_length(btrim(search_name)) <= 60
      and (btrim(search_name) = '' or strpos(lower(p.display_name), lower(btrim(search_name))) > 0)
    order by lower(p.display_name), p.id
    limit 30;
$$;

revoke execute on function public.discover_profiles(text) from public, anon, authenticated;
grant execute on function public.discover_profiles(text) to authenticated;


-- Friendships are accessible only through authenticated, actor-scoped RPCs.
create schema if not exists regor_friends_private;
revoke all on schema regor_friends_private from public, anon, authenticated;
grant usage on schema regor_friends_private to authenticated;

create table if not exists public.friendships (
    requester_id uuid not null references public.profiles(id) on delete cascade,
    recipient_id uuid not null references public.profiles(id) on delete cascade,
    status text not null default 'pending' check (status in ('pending','accepted','declined')),
    created_at timestamptz not null default now(),
    primary key (requester_id, recipient_id),
    check (requester_id <> recipient_id)
);
create unique index if not exists friendships_unique_pair
    on public.friendships (least(requester_id, recipient_id), greatest(requester_id, recipient_id));
create index if not exists friendships_recipient_idx on public.friendships (recipient_id);
alter table public.friendships enable row level security;
revoke all on table public.friendships from public, anon, authenticated;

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
create or replace function public.friend_search(search_name text default '')
returns table (id uuid, display_name text, bio text, relationship text)
language sql stable security invoker set search_path = ''
as $$ select * from regor_friends_private.search_profiles(search_name) $$;

create or replace function public.friend_connections()
returns table (id uuid, display_name text, bio text, relationship text)
language sql stable security invoker set search_path = ''
as $$ select * from regor_friends_private.connections() $$;

create or replace function public.friend_action(target_id uuid, action_name text)
returns boolean
language sql security invoker set search_path = ''
as $$ select regor_friends_private.act(target_id, action_name) $$;

revoke all on function public.friend_search(text), public.friend_connections(),
    public.friend_action(uuid,text) from public, anon, authenticated;
grant execute on function public.friend_search(text), public.friend_connections(),
    public.friend_action(uuid,text) to authenticated;


-- Moderation records are private; access is restricted to scoped RPCs.
create table if not exists public.user_blocks (
 blocker_id uuid not null references public.profiles(id) on delete cascade,
 blocked_id uuid not null references public.profiles(id) on delete cascade,
 created_at timestamptz not null default now(),
 primary key (blocker_id, blocked_id),
 check (blocker_id <> blocked_id)
);
create index if not exists user_blocks_blocked_idx on public.user_blocks(blocked_id);
alter table public.user_blocks enable row level security;
revoke all on table public.user_blocks from public, anon, authenticated;

create table if not exists public.user_reports (
 id uuid primary key default gen_random_uuid(),
 reporter_id uuid not null references public.profiles(id) on delete cascade,
 reported_id uuid not null references public.profiles(id) on delete cascade,
 reason text not null check (reason in ('harassment','spam','impersonation','inappropriate','other')),
 status text not null default 'pending' check (status in ('pending','reviewed','dismissed')),
 created_at timestamptz not null default now(),
 check (reporter_id <> reported_id)
);
create unique index if not exists user_reports_pending_unique on public.user_reports(reporter_id,reported_id) where status='pending';
create index if not exists user_reports_reporter_time_idx on public.user_reports(reporter_id,created_at);
create index if not exists user_reports_reported_idx on public.user_reports(reported_id);
alter table public.user_reports enable row level security;
revoke all on table public.user_reports from public, anon, authenticated;

-- The pair lock serializes block/unblock and friendship mutations.
create or replace function regor_friends_private.lock_pair(a uuid,b uuid) returns void
language sql security invoker set search_path=''
as $$ select pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended(least(a,b)::text || greatest(a,b)::text, 710)) $$;
create or replace function regor_friends_private.is_blocked(a uuid,b uuid) returns boolean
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

create or replace function regor_friends_private.block_action(target_id uuid, action_name text) returns boolean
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

create or replace function regor_friends_private.blocked_people()
returns table(id uuid,display_name text,bio text,relationship text)
language sql stable security definer set search_path=''
as $$
 select p.id,p.display_name,''::text,'blocked'::text from public.user_blocks b
 join public.profiles p on p.id=b.blocked_id
 where b.blocker_id=(select auth.uid()) and (select auth.uid()) is not null
 order by lower(p.display_name),p.id
$$;

create or replace function regor_friends_private.report_person(target_id uuid, reason_name text) returns boolean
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

create or replace function public.friend_block(target_id uuid,action_name text) returns boolean
language sql security invoker set search_path=''
as $$ select regor_friends_private.block_action(target_id,action_name) $$;
create or replace function public.friend_blocked() returns table(id uuid,display_name text,bio text,relationship text)
language sql stable security invoker set search_path=''
as $$ select * from regor_friends_private.blocked_people() $$;
create or replace function public.friend_report(target_id uuid,reason_name text) returns boolean
language sql security invoker set search_path=''
as $$ select regor_friends_private.report_person(target_id,reason_name) $$;
revoke all on function public.friend_block(uuid,text),public.friend_blocked(),public.friend_report(uuid,text) from public,anon,authenticated;
grant execute on function public.friend_block(uuid,text),public.friend_blocked(),public.friend_report(uuid,text) to authenticated;


-- Notifications are generated by trusted friendship transitions, never by a client.
create table if not exists public.user_notifications (
 id uuid primary key default gen_random_uuid(),
 recipient_id uuid not null references public.profiles(id) on delete cascade,
 sender_id uuid not null references public.profiles(id) on delete cascade,
 kind text not null check(kind in ('friend_request','friend_accepted')),
 created_at timestamptz not null default now(),
 read_at timestamptz,
 check(recipient_id <> sender_id),
 unique(recipient_id,sender_id,kind)
);
create index if not exists user_notifications_recent_idx on public.user_notifications(recipient_id,created_at desc,id);
create index if not exists user_notifications_unread_idx on public.user_notifications(recipient_id) where read_at is null;
create index if not exists user_notifications_sender_idx on public.user_notifications(sender_id);
alter table public.user_notifications enable row level security;
revoke all on table public.user_notifications from public,anon,authenticated;

create or replace function regor_friends_private.notify_friendship() returns trigger
language plpgsql security definer set search_path=''
as $$
begin
 if tg_op='DELETE' then
   delete from public.user_notifications where
     (recipient_id=old.requester_id and sender_id=old.recipient_id)
     or (recipient_id=old.recipient_id and sender_id=old.requester_id);
   return old;
 end if;
 if tg_op='INSERT' and new.status='pending' then
   if not regor_friends_private.is_blocked(new.requester_id,new.recipient_id) then
     insert into public.user_notifications(recipient_id,sender_id,kind)
     values(new.recipient_id,new.requester_id,'friend_request') on conflict do nothing;
   end if;
 elsif tg_op='UPDATE' then
   if old.status='pending' and new.status<>'pending' then
     delete from public.user_notifications where recipient_id=new.recipient_id
       and sender_id=new.requester_id and kind='friend_request';
     if new.status='accepted' and not regor_friends_private.is_blocked(new.requester_id,new.recipient_id) then
       insert into public.user_notifications(recipient_id,sender_id,kind)
       values(new.requester_id,new.recipient_id,'friend_accepted') on conflict do nothing;
     end if;
   end if;
 end if;
 return new;
end $$;
revoke all on function regor_friends_private.notify_friendship() from public,anon,authenticated;
create or replace trigger friendship_notifications after insert or update of status or delete on public.friendships
for each row execute function regor_friends_private.notify_friendship();

create or replace function regor_friends_private.notification_list()
returns table(id uuid, sender_name text,kind text,created_at timestamptz,is_read boolean)
language sql stable security definer set search_path=''
as $$
 select n.id,p.display_name,n.kind,n.created_at,n.read_at is not null
 from public.user_notifications n join public.profiles p on p.id=n.sender_id
 where (select auth.uid()) is not null and n.recipient_id=(select auth.uid())
 and not regor_friends_private.is_blocked(n.recipient_id,n.sender_id)
 order by n.created_at desc,n.id desc limit 100
$$;
create or replace function regor_friends_private.notification_count() returns bigint
language sql stable security definer set search_path=''
as $$
 select count(*) from public.user_notifications n
 where (select auth.uid()) is not null and n.recipient_id=(select auth.uid()) and n.read_at is null
 and not regor_friends_private.is_blocked(n.recipient_id,n.sender_id)
$$;
create or replace function regor_friends_private.notification_read(notification_id uuid) returns boolean
language plpgsql security definer set search_path=''
as $$
declare actor uuid:=auth.uid();
begin
 if actor is null then return false; end if;
 update public.user_notifications n set read_at=now()
 where n.recipient_id=actor and n.read_at is null and (notification_id is null or n.id=notification_id)
 and not regor_friends_private.is_blocked(n.recipient_id,n.sender_id);
 return notification_id is null or found;
end $$;

revoke all on function regor_friends_private.notification_list(),regor_friends_private.notification_count(),
 regor_friends_private.notification_read(uuid) from public,anon,authenticated;
grant execute on function regor_friends_private.notification_list(),regor_friends_private.notification_count(),
 regor_friends_private.notification_read(uuid) to authenticated;

create or replace function public.notification_list()
returns table(id uuid,sender_name text,kind text,created_at timestamptz,is_read boolean)
language sql stable security invoker set search_path=''
as $$ select * from regor_friends_private.notification_list() $$;
create or replace function public.notification_count() returns bigint
language sql stable security invoker set search_path=''
as $$ select regor_friends_private.notification_count() $$;
create or replace function public.notification_read(notification_id uuid default null) returns boolean
language sql security invoker set search_path=''
as $$ select regor_friends_private.notification_read(notification_id) $$;
revoke all on function public.notification_list(),public.notification_count(),public.notification_read(uuid) from public,anon,authenticated;
grant execute on function public.notification_list(),public.notification_count(),public.notification_read(uuid) to authenticated;


-- Photo disclosure is explicit and scoped to discoverable profiles.
create table if not exists public.discovery_photos (
 owner_id uuid not null references public.profiles(id) on delete cascade,
 slot integer not null check(slot between 1 and 5),
 jpeg_base64 text not null check(char_length(jpeg_base64) between 4 and 280000),
 primary key(owner_id,slot)
);
alter table public.discovery_photos enable row level security;
revoke all on table public.discovery_photos from public,anon,authenticated;

create table if not exists public.discovery_skips (
 actor_id uuid not null references public.profiles(id) on delete cascade,
 target_id uuid not null references public.profiles(id) on delete cascade,
 created_at timestamptz not null default now(),
 primary key(actor_id,target_id),
 check(actor_id<>target_id)
);
create index if not exists discovery_skips_target_idx on public.discovery_skips(target_id);
alter table public.discovery_skips enable row level security;
revoke all on table public.discovery_skips from public,anon,authenticated;

create or replace function regor_friends_private.discovery_deck(search_name text)
returns table(id uuid,display_name text,bio text,relationship text)
language sql stable security definer set search_path=''
as $$
 select p.id,p.display_name,p.bio::text,'none'::text
 from public.profiles p
 where (select auth.uid()) is not null
 and exists(select 1 from public.profiles me where me.id=(select auth.uid()) and me.discoverable)
 and p.discoverable and p.id<>(select auth.uid())
 and char_length(btrim(search_name))<=60
 and (btrim(search_name)='' or strpos(lower(p.display_name),lower(btrim(search_name)))>0)
 and not regor_friends_private.is_blocked((select auth.uid()),p.id)
 and not exists(select 1 from public.friendships f
 where least(f.requester_id,f.recipient_id)=least(p.id,(select auth.uid()))
 and greatest(f.requester_id,f.recipient_id)=greatest(p.id,(select auth.uid())))
 and not exists(select 1 from public.discovery_skips s where s.actor_id=(select auth.uid()) and s.target_id=p.id)
 order by lower(p.display_name),p.id limit 30
$$;

create or replace function regor_friends_private.discovery_skip(target_id uuid) returns boolean
language plpgsql security definer set search_path=''
as $$
declare actor uuid:=auth.uid();
begin
 if actor is null or target_id is null or actor=target_id then return false; end if;
 perform regor_friends_private.lock_pair(actor,target_id);
 if regor_friends_private.is_blocked(actor,target_id)
 or not exists(select 1 from public.profiles where id=actor and discoverable)
 or not exists(select 1 from public.profiles where id=target_id and discoverable) then return false; end if;
 insert into public.discovery_skips(actor_id,target_id) values(actor,target_id) on conflict do nothing;
 return true;
end $$;

create or replace function regor_friends_private.discovery_reset() returns boolean
language plpgsql security definer set search_path=''
as $$
begin
 if auth.uid() is null then return false; end if;
 delete from public.discovery_skips where actor_id=auth.uid();
 return true;
end $$;

create or replace function regor_friends_private.photo_list(target_id uuid)
returns table(slot integer,jpeg_base64 text)
language sql stable security definer set search_path=''
as $$
 select d.slot,d.jpeg_base64 from public.discovery_photos d
 where d.owner_id=target_id and (select auth.uid()) is not null
 and (target_id=(select auth.uid()) or (
 exists(select 1 from public.profiles p where p.id=target_id and p.discoverable)
 and exists(select 1 from public.profiles p where p.id=(select auth.uid()) and p.discoverable)
 and not regor_friends_private.is_blocked((select auth.uid()),target_id)))
 order by d.slot
$$;

create or replace function regor_friends_private.photo_save(photo_slot integer,photo_data text) returns boolean
language plpgsql security definer set search_path=''
as $$
declare actor uuid:=auth.uid(); raw bytea;
begin
 if actor is null or photo_slot is null or photo_slot not between 1 and 5
 or not exists(select 1 from public.profiles where id=actor) then return false; end if;
 if photo_data is null then
   delete from public.discovery_photos where owner_id=actor and slot=photo_slot;
   return true;
 end if;
 if char_length(photo_data) not between 4 and 280000 or photo_data !~ '^[A-Za-z0-9+/]+={0,2}$' then return false; end if;
 begin
   raw:=decode(photo_data,'base64');
 exception when invalid_parameter_value or invalid_text_representation then return false;
 end;
 if octet_length(raw)>210000 or octet_length(raw)<4
 or substring(raw from 1 for 3)<>decode('ffd8ff','hex')
 or substring(raw from octet_length(raw)-1 for 2)<>decode('ffd9','hex') then return false; end if;
 insert into public.discovery_photos(owner_id,slot,jpeg_base64) values(actor,photo_slot,photo_data)
 on conflict(owner_id,slot) do update set jpeg_base64=excluded.jpeg_base64;
 return true;
end $$;

revoke all on function regor_friends_private.discovery_deck(text),regor_friends_private.discovery_skip(uuid),
regor_friends_private.discovery_reset(),regor_friends_private.photo_list(uuid),regor_friends_private.photo_save(integer,text)
from public,anon,authenticated;
grant execute on function regor_friends_private.discovery_deck(text),regor_friends_private.discovery_skip(uuid),
regor_friends_private.discovery_reset(),regor_friends_private.photo_list(uuid),regor_friends_private.photo_save(integer,text)
to authenticated;

create or replace function public.discovery_deck(search_name text default '')
returns table(id uuid,display_name text,bio text,relationship text)
language sql stable security invoker set search_path=''
as $$ select * from regor_friends_private.discovery_deck(search_name) $$;
create or replace function public.discovery_skip(target_id uuid) returns boolean
language sql security invoker set search_path=''
as $$ select regor_friends_private.discovery_skip(target_id) $$;
create or replace function public.discovery_reset() returns boolean
language sql security invoker set search_path=''
as $$ select regor_friends_private.discovery_reset() $$;
create or replace function public.discovery_photo_list(target_id uuid)
returns table(slot integer,jpeg_base64 text)
language sql stable security invoker set search_path=''
as $$ select * from regor_friends_private.photo_list(target_id) $$;
create or replace function public.discovery_photo_save(photo_slot integer,photo_data text default null) returns boolean
language sql security invoker set search_path=''
as $$ select regor_friends_private.photo_save(photo_slot,photo_data) $$;
revoke all on function public.discovery_deck(text),public.discovery_skip(uuid),public.discovery_reset(),
public.discovery_photo_list(uuid),public.discovery_photo_save(integer,text) from public,anon,authenticated;
grant execute on function public.discovery_deck(text),public.discovery_skip(uuid),public.discovery_reset(),
public.discovery_photo_list(uuid),public.discovery_photo_save(integer,text) to authenticated;


-- Onboarding information is private and is not returned by discovery APIs.
create table if not exists public.profile_onboarding (
 owner_id uuid primary key references public.profiles(id) on delete cascade,
 birth_date date not null,
 gender text not null check(gender in ('not_specified','woman','man','nonbinary','other')),
 goal text not null check(goal in ('friendship','study','communities','undecided')),
 habits text[] not null default '{}' check(cardinality(habits)<=6 and habits <@ array['reading','studying','sports','creative','games','outdoors']::text[]),
 interests text[] not null default '{}' check(cardinality(interests)<=10 and interests <@ array['technology','music','movies','books','games','art','sports','science','nature','languages']::text[]),
 completed_at timestamptz not null default now()
);
alter table public.profile_onboarding enable row level security;
revoke all on public.profile_onboarding from public,anon,authenticated;

create or replace function regor_friends_private.onboarding_finish(display_name_input text,birth_date_input date,
 gender_input text,goal_input text,habits_input text[],interests_input text[],photos_input jsonb)
returns boolean language plpgsql security definer set search_path=''
as $$
declare actor uuid:=auth.uid(); item jsonb; position integer:=0;
begin
 if actor is null or display_name_input is null or char_length(btrim(display_name_input)) not between 1 and 60
 or birth_date_input is null or birth_date_input > (current_date - interval '13 years')::date
 or birth_date_input < (current_date - interval '120 years')::date
 or gender_input is null or gender_input not in ('not_specified','woman','man','nonbinary','other')
 or goal_input is null or goal_input not in ('friendship','study','communities','undecided')
 or habits_input is null or cardinality(habits_input)>6 or not (habits_input <@ array['reading','studying','sports','creative','games','outdoors']::text[])
 or interests_input is null or cardinality(interests_input)>10 or not (interests_input <@ array['technology','music','movies','books','games','art','sports','science','nature','languages']::text[])
 or photos_input is null or jsonb_typeof(photos_input)<>'array' or jsonb_array_length(photos_input)>5
 then return false; end if;
 perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended(actor::text,712));
 if exists(select 1 from public.profiles where id=actor) then return false; end if;
 -- Nothing is shared by completing this wizard; discovery is a separate opt-in.
 insert into public.profiles(id,display_name,discoverable) values(actor,btrim(display_name_input),false);
 insert into public.profile_onboarding(owner_id,birth_date,gender,goal,habits,interests)
 values(actor,birth_date_input,gender_input,goal_input,habits_input,interests_input);
 for item in select value from jsonb_array_elements(photos_input) loop
   position:=position+1;
   if jsonb_typeof(item)<>'string' or not regor_friends_private.photo_save(position,item #>> '{}') then
     raise exception 'Invalid profile photo' using errcode='22023';
   end if;
 end loop;
 return true;
end $$;

create or replace function regor_friends_private.onboarding_own()
returns table(age_years integer,gender text,goal text,habits text[],interests text[])
language sql stable security definer set search_path=''
as $$ select extract(year from age(current_date,o.birth_date))::integer,o.gender,o.goal,o.habits,o.interests
from public.profile_onboarding o where o.owner_id=(select auth.uid()) and (select auth.uid()) is not null $$;
revoke all on function regor_friends_private.onboarding_finish(text,date,text,text,text[],text[],jsonb),regor_friends_private.onboarding_own() from public,anon,authenticated;
grant execute on function regor_friends_private.onboarding_finish(text,date,text,text,text[],text[],jsonb),regor_friends_private.onboarding_own() to authenticated;

create or replace function public.onboarding_finish(display_name_input text,birth_date_input date,
 gender_input text,goal_input text,habits_input text[],interests_input text[],photos_input jsonb)
returns boolean language sql security invoker set search_path=''
as $$ select regor_friends_private.onboarding_finish(display_name_input,birth_date_input,gender_input,goal_input,habits_input,interests_input,photos_input) $$;
create or replace function public.onboarding_own()
returns table(age_years integer,gender text,goal text,habits text[],interests text[])
language sql stable security invoker set search_path=''
as $$ select * from regor_friends_private.onboarding_own() $$;
revoke all on function public.onboarding_finish(text,date,text,text,text[],text[],jsonb),public.onboarding_own() from public,anon,authenticated;
grant execute on function public.onboarding_finish(text,date,text,text,text[],text[],jsonb),public.onboarding_own() to authenticated;


-- Administrative moderation is accessible only through privileged database access,
-- never through the desktop Data API or a client-side role.
create schema if not exists regor_moderation;
revoke all on schema regor_moderation from public, anon, authenticated, service_role;

create table if not exists regor_moderation.report_decisions (
 decision_id bigint generated always as identity primary key,
 report_id uuid not null,
 previous_status text not null check (previous_status in ('pending','reviewed','dismissed')),
 new_status text not null check (new_status in ('pending','reviewed','dismissed')),
 decided_at timestamptz not null default clock_timestamp(),
 database_role name not null,
 check(previous_status <> new_status)
);
alter table regor_moderation.report_decisions enable row level security;
revoke all on table regor_moderation.report_decisions from public, anon, authenticated, service_role;
revoke all on all sequences in schema regor_moderation from public, anon, authenticated, service_role;
create index if not exists report_decisions_report_idx on regor_moderation.report_decisions(report_id,decided_at);
create index if not exists user_reports_pending_queue_idx on public.user_reports(created_at,id) where status='pending';

create or replace view regor_moderation.pending_reports with (security_invoker=true) as
 select id, reason, created_at
 from public.user_reports where status='pending';
revoke all on regor_moderation.pending_reports from public, anon, authenticated, service_role;

create or replace function regor_moderation.log_decision() returns trigger
language plpgsql security invoker set search_path=''
as $$
begin
 if old.status is distinct from new.status then
   insert into regor_moderation.report_decisions(report_id,previous_status,new_status,database_role)
   values(new.id,old.status,new.status,current_user);
 end if;
 return new;
end $$;
revoke all on function regor_moderation.log_decision() from public, anon, authenticated, service_role;
create or replace trigger report_decision_audit after update of status on public.user_reports
for each row execute function regor_moderation.log_decision();

create or replace function regor_moderation.resolve_report(target_report uuid, decision text) returns boolean
language plpgsql security invoker set search_path=''
as $$
begin
 if target_report is null or decision is null or decision not in ('reviewed','dismissed') then return false; end if;
 update public.user_reports set status=decision where id=target_report and status='pending';
 return found;
end $$;
revoke all on function regor_moderation.resolve_report(uuid,text) from public, anon, authenticated, service_role;

-- New reports continue to be submitted through the existing actor-scoped RPC.
-- Prevent direct administrative status changes through the service API as well.
revoke all on public.user_reports from service_role;


-- Closed, reviewed contact messaging. No automatic approval from discovery or friendship.
create schema if not exists regor_chat;
revoke all on schema regor_chat from public,anon,authenticated,service_role;
create table if not exists regor_chat.approved_contacts (
 requester_id uuid not null,
 recipient_id uuid not null,
 approved_at timestamptz not null default now(),
 expires_at timestamptz not null,
 age_group text not null check(age_group in ('13-15','16-17','adult')),
 primary key(requester_id,recipient_id),
 foreign key(requester_id,recipient_id) references public.friendships(requester_id,recipient_id) on delete cascade,
 check(expires_at > approved_at and expires_at <= approved_at + interval '30 days')
);
create table if not exists regor_chat.messages (
 id uuid primary key default gen_random_uuid(),
 requester_id uuid not null,
 recipient_id uuid not null,
 sender_id uuid not null,
 body text not null check(char_length(btrim(body)) between 1 and 1000),
 created_at timestamptz not null default clock_timestamp(),
 read_at timestamptz,
 foreign key(requester_id,recipient_id) references regor_chat.approved_contacts(requester_id,recipient_id) on delete cascade,
 check(sender_id in (requester_id,recipient_id))
);
create index if not exists chat_messages_pair_time on regor_chat.messages(requester_id,recipient_id,created_at desc,id);
create index if not exists chat_messages_sender_time on regor_chat.messages(sender_id,created_at desc);
alter table regor_chat.approved_contacts enable row level security;
alter table regor_chat.messages enable row level security;
revoke all on all tables in schema regor_chat from public,anon,authenticated,service_role;
-- Age is never returned by a chat endpoint. Approval also requires independent adult
-- review of known contacts and age, outside the client; missing onboarding denies access.
create or replace function regor_chat.age_group(birth date) returns text
language sql stable security invoker set search_path=''
as $$ select case when birth is null or birth > (current_date - interval '13 years')::date or birth < (current_date - interval '120 years')::date then null
 when birth > (current_date - interval '16 years')::date then '13-15'
 when birth > (current_date - interval '18 years')::date then '16-17'
 else 'adult' end $$;
create or replace function regor_chat.allowed(actor uuid,other_user uuid)
returns table(requester_id uuid,recipient_id uuid)
language sql stable security invoker set search_path=''
as $$
 select a.requester_id,a.recipient_id from regor_chat.approved_contacts a
 join public.friendships f using(requester_id,recipient_id)
 join public.profile_onboarding x on x.owner_id=a.requester_id
 join public.profile_onboarding y on y.owner_id=a.recipient_id
 where actor is not null and other_user is not null and actor<>other_user
 and least(a.requester_id,a.recipient_id)=least(actor,other_user)
 and greatest(a.requester_id,a.recipient_id)=greatest(actor,other_user)
 and a.approved_at<=now() and a.expires_at>now() and f.status='accepted'
 and a.age_group=regor_chat.age_group(x.birth_date) and a.age_group=regor_chat.age_group(y.birth_date)
 and not regor_friends_private.is_blocked(actor,other_user)
$$;
create or replace function regor_friends_private.chat_contacts()
returns table(id uuid,display_name text,unread bigint)
language sql stable security definer set search_path=''
as $$
 select p.id,p.display_name::text,
 (select count(*) from regor_chat.messages m where m.requester_id=a.requester_id and m.recipient_id=a.recipient_id and m.sender_id<>auth.uid() and m.read_at is null)
 from regor_chat.approved_contacts a
 join public.profiles p on p.id=case when a.requester_id=auth.uid() then a.recipient_id else a.requester_id end
 where auth.uid() in (a.requester_id,a.recipient_id)
 and exists(select 1 from regor_chat.allowed(auth.uid(),p.id))
 order by lower(p.display_name),p.id limit 100
$$;
create or replace function regor_friends_private.chat_thread(target_id uuid)
returns table(id uuid,body text,mine boolean,created_at timestamptz,is_read boolean)
language sql stable security definer set search_path=''
as $$
 select m.id,m.body,m.sender_id=auth.uid(),m.created_at,m.read_at is not null
 from regor_chat.allowed(auth.uid(),target_id) a
 join regor_chat.messages m using(requester_id,recipient_id)
 order by m.created_at desc,m.id desc limit 100
$$;
create or replace function regor_friends_private.chat_send(target_id uuid, message_body text)
returns boolean language plpgsql security definer set search_path=''
as $$
declare actor uuid:=auth.uid(); pair record;
begin
 if actor is null or target_id is null or actor=target_id or message_body is null
 or char_length(btrim(message_body)) not between 1 and 1000 then return false; end if;
 -- Plain text only; reject obvious links and contact-number patterns.
 if message_body ~* '(https?://|www\.|[[:alnum:]_.+-]+@[[:alnum:].-]+\.[[:alpha:]]{2,}|([0-9][[:space:]().+-]*){8,})' then return false; end if;
 perform regor_friends_private.lock_pair(actor,target_id);
 select * into pair from regor_chat.allowed(actor,target_id);
 if not found then return false; end if;
 perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended(actor::text,923));
 if (select count(*) from regor_chat.messages where sender_id=actor and created_at>now()-interval '1 minute')>=10
 or (select count(*) from regor_chat.messages where sender_id=actor and created_at>now()-interval '1 day')>=100 then return false; end if;
 insert into regor_chat.messages(requester_id,recipient_id,sender_id,body) values(pair.requester_id,pair.recipient_id,actor,btrim(message_body));
 return true;
end $$;
create or replace function regor_friends_private.chat_read(target_id uuid,through_id uuid)
returns boolean language plpgsql security definer set search_path=''
as $$
declare actor uuid:=auth.uid(); pair record; boundary timestamptz;
begin
 if actor is null or target_id is null or actor=target_id or through_id is null then return false; end if;
 perform regor_friends_private.lock_pair(actor,target_id);
 select * into pair from regor_chat.allowed(actor,target_id);
 if not found then return false; end if;
 select created_at into boundary from regor_chat.messages where id=through_id and requester_id=pair.requester_id and recipient_id=pair.recipient_id;
 if not found then return false; end if;
 update regor_chat.messages set read_at=clock_timestamp()
 where requester_id=pair.requester_id and recipient_id=pair.recipient_id and sender_id<>actor and read_at is null and (created_at,id)<=(boundary,through_id);
 return true;
end $$;
revoke all on all functions in schema regor_chat from public,anon,authenticated,service_role;
revoke all on function regor_friends_private.chat_contacts(),regor_friends_private.chat_thread(uuid),regor_friends_private.chat_send(uuid,text),regor_friends_private.chat_read(uuid,uuid) from public,anon,authenticated,service_role;
grant execute on function regor_friends_private.chat_contacts(),regor_friends_private.chat_thread(uuid),regor_friends_private.chat_send(uuid,text),regor_friends_private.chat_read(uuid,uuid) to authenticated;
create or replace function public.chat_contacts() returns table(id uuid,display_name text,unread bigint)
language sql stable security invoker set search_path='' as $$ select * from regor_friends_private.chat_contacts() $$;
create or replace function public.chat_thread(target_id uuid) returns table(id uuid,body text,mine boolean,created_at timestamptz,is_read boolean)
language sql stable security invoker set search_path='' as $$ select * from regor_friends_private.chat_thread(target_id) $$;
create or replace function public.chat_send(target_id uuid,message_body text) returns boolean
language sql security invoker set search_path='' as $$ select regor_friends_private.chat_send(target_id,message_body) $$;
create or replace function public.chat_read(target_id uuid,through_id uuid) returns boolean
language sql security invoker set search_path='' as $$ select regor_friends_private.chat_read(target_id,through_id) $$;
revoke all on function public.chat_contacts(),public.chat_thread(uuid),public.chat_send(uuid,text),public.chat_read(uuid,uuid) from public,anon,authenticated,service_role;
grant execute on function public.chat_contacts(),public.chat_thread(uuid),public.chat_send(uuid,text),public.chat_read(uuid,uuid) to authenticated;


-- Backend-only relational tables. No direct client access.
create table if not exists public.users_status (
    user_id uuid primary key references auth.users(id) on delete cascade,
    is_online boolean not null default false,
    is_suspended boolean not null default false,
    is_banned boolean not null default false,
    timeout_end timestamptz,
    timeout_message text,
    updated_at timestamptz not null default now()
);
create table if not exists public.follows (
    follower_id uuid not null references public.profiles(id) on delete cascade,
    following_id uuid not null references public.profiles(id) on delete cascade,
    status text not null check (status in ('pending','accepted','rejected')),
    created_at timestamptz not null default now(),
    primary key (follower_id, following_id),
    check (follower_id <> following_id)
);
create index if not exists follows_following_idx on public.follows(following_id,status);
create table if not exists public.posts (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references public.profiles(id) on delete cascade,
    description text check (char_length(description) <= 2200),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    impressions bigint not null default 0 check (impressions >= 0)
);
create index if not exists posts_owner_time_idx on public.posts(user_id,created_at desc);
create table if not exists public.post_media (
    id uuid primary key default gen_random_uuid(),
    post_id uuid not null references public.posts(id) on delete cascade,
    media_type text not null check (media_type in ('image','video')),
    media_path text not null,
    position integer not null check (position >= 0),
    created_at timestamptz not null default now(),
    unique (post_id,position)
);
create table if not exists public.comments (
    id uuid primary key default gen_random_uuid(),
    post_id uuid not null references public.posts(id) on delete cascade,
    user_id uuid not null references public.profiles(id) on delete cascade,
    body text not null check (char_length(btrim(body)) between 1 and 1000),
    created_at timestamptz not null default now()
);
create index if not exists comments_post_time_idx on public.comments(post_id,created_at);
create index if not exists comments_user_idx on public.comments(user_id);
create table if not exists public.stories (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references public.profiles(id) on delete cascade,
    media_type text not null check (media_type in ('image','video')),
    media_path text not null,
    created_at timestamptz not null default now(),
    expires_at timestamptz not null
);
create index if not exists stories_owner_time_idx on public.stories(user_id,created_at);
create index if not exists stories_expiry_idx on public.stories(expires_at);
create table if not exists public.story_views (
    story_id uuid not null references public.stories(id) on delete cascade,
    user_id uuid not null references public.profiles(id) on delete cascade,
    viewed_at timestamptz not null default now(),
    primary key (story_id,user_id)
);
create index if not exists story_views_user_idx on public.story_views(user_id);
create table if not exists public.likes (
    user_id uuid not null references public.profiles(id) on delete cascade,
    target_type text not null check (target_type in ('post','comment','story')),
    target_id uuid not null,
    created_at timestamptz not null default now(),
    primary key (user_id,target_type,target_id)
);
create index if not exists likes_target_idx on public.likes(target_type,target_id);

create or replace function regor_friends_private.validate_like_target() returns trigger
language plpgsql set search_path='' as $$
begin
    if new.target_type = 'post' then
        perform 1 from public.posts where id=new.target_id for key share;
    elsif new.target_type = 'comment' then
        perform 1 from public.comments where id=new.target_id for key share;
    elsif new.target_type = 'story' then
        perform 1 from public.stories where id=new.target_id for key share;
    else
        raise exception 'Invalid like target' using errcode='23503';
    end if;
    if not found then raise exception 'Missing like target' using errcode='23503'; end if;
    return new;
end $$;
create or replace function regor_friends_private.cleanup_target_likes() returns trigger
language plpgsql set search_path='' as $$
begin
    delete from public.likes where target_type=tg_argv[0] and target_id=old.id;
    return old;
end $$;
revoke all on function regor_friends_private.validate_like_target(),regor_friends_private.cleanup_target_likes() from public,anon,authenticated;
create or replace trigger likes_target_check before insert or update of target_type,target_id on public.likes
    for each row execute function regor_friends_private.validate_like_target();
create or replace trigger posts_likes_cleanup after delete on public.posts
    for each row execute function regor_friends_private.cleanup_target_likes('post');
create or replace trigger comments_likes_cleanup after delete on public.comments
    for each row execute function regor_friends_private.cleanup_target_likes('comment');
create or replace trigger stories_likes_cleanup after delete on public.stories
    for each row execute function regor_friends_private.cleanup_target_likes('story');

alter table public.users_status enable row level security;
alter table public.follows enable row level security;
alter table public.posts enable row level security;
alter table public.post_media enable row level security;
alter table public.comments enable row level security;
alter table public.stories enable row level security;
alter table public.story_views enable row level security;
alter table public.likes enable row level security;
revoke all on public.users_status,public.follows,public.posts,public.post_media,public.comments,
    public.stories,public.story_views,public.likes from public,anon,authenticated;
commit;
