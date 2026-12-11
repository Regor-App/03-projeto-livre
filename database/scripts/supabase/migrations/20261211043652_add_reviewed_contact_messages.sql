-- Closed, reviewed contact messaging. No automatic approval from discovery or friendship.
create schema regor_chat;
revoke all on schema regor_chat from public,anon,authenticated,service_role;
create table regor_chat.approved_contacts (
 requester_id uuid not null,
 recipient_id uuid not null,
 approved_at timestamptz not null default now(),
 expires_at timestamptz not null,
 age_group text not null check(age_group in ('13-15','16-17','adult')),
 primary key(requester_id,recipient_id),
 foreign key(requester_id,recipient_id) references public.friendships(requester_id,recipient_id) on delete cascade,
 check(expires_at > approved_at and expires_at <= approved_at + interval '30 days')
);
create table regor_chat.messages (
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
create index chat_messages_pair_time on regor_chat.messages(requester_id,recipient_id,created_at desc,id);
create index chat_messages_sender_time on regor_chat.messages(sender_id,created_at desc);
alter table regor_chat.approved_contacts enable row level security;
alter table regor_chat.messages enable row level security;
revoke all on all tables in schema regor_chat from public,anon,authenticated,service_role;
-- Age is never returned by a chat endpoint. Approval also requires independent adult
-- review of known contacts and age, outside the client; missing onboarding denies access.
create function regor_chat.age_group(birth date) returns text
language sql stable security invoker set search_path=''
as $$ select case when birth is null or birth > (current_date - interval '13 years')::date or birth < (current_date - interval '120 years')::date then null
 when birth > (current_date - interval '16 years')::date then '13-15'
 when birth > (current_date - interval '18 years')::date then '16-17'
 else 'adult' end $$;
create function regor_chat.allowed(actor uuid,other_user uuid)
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
create function regor_friends_private.chat_contacts()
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
create function regor_friends_private.chat_thread(target_id uuid)
returns table(id uuid,body text,mine boolean,created_at timestamptz,is_read boolean)
language sql stable security definer set search_path=''
as $$
 select m.id,m.body,m.sender_id=auth.uid(),m.created_at,m.read_at is not null
 from regor_chat.allowed(auth.uid(),target_id) a
 join regor_chat.messages m using(requester_id,recipient_id)
 order by m.created_at desc,m.id desc limit 100
$$;
create function regor_friends_private.chat_send(target_id uuid, message_body text)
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
create function regor_friends_private.chat_read(target_id uuid,through_id uuid)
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
create function public.chat_contacts() returns table(id uuid,display_name text,unread bigint)
language sql stable security invoker set search_path='' as $$ select * from regor_friends_private.chat_contacts() $$;
create function public.chat_thread(target_id uuid) returns table(id uuid,body text,mine boolean,created_at timestamptz,is_read boolean)
language sql stable security invoker set search_path='' as $$ select * from regor_friends_private.chat_thread(target_id) $$;
create function public.chat_send(target_id uuid,message_body text) returns boolean
language sql security invoker set search_path='' as $$ select regor_friends_private.chat_send(target_id,message_body) $$;
create function public.chat_read(target_id uuid,through_id uuid) returns boolean
language sql security invoker set search_path='' as $$ select regor_friends_private.chat_read(target_id,through_id) $$;
revoke all on function public.chat_contacts(),public.chat_thread(uuid),public.chat_send(uuid,text),public.chat_read(uuid,uuid) from public,anon,authenticated,service_role;
grant execute on function public.chat_contacts(),public.chat_thread(uuid),public.chat_send(uuid,text),public.chat_read(uuid,uuid) to authenticated;
