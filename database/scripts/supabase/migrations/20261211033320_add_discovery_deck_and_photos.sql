-- Photo disclosure is explicit and scoped to discoverable profiles.
create table public.discovery_photos (
 owner_id uuid not null references public.profiles(id) on delete cascade,
 slot integer not null check(slot between 1 and 5),
 jpeg_base64 text not null check(char_length(jpeg_base64) between 4 and 280000),
 primary key(owner_id,slot)
);
alter table public.discovery_photos enable row level security;
revoke all on table public.discovery_photos from public,anon,authenticated;

create table public.discovery_skips (
 actor_id uuid not null references public.profiles(id) on delete cascade,
 target_id uuid not null references public.profiles(id) on delete cascade,
 created_at timestamptz not null default now(),
 primary key(actor_id,target_id),
 check(actor_id<>target_id)
);
create index discovery_skips_target_idx on public.discovery_skips(target_id);
alter table public.discovery_skips enable row level security;
revoke all on table public.discovery_skips from public,anon,authenticated;

create function regor_friends_private.discovery_deck(search_name text)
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

create function regor_friends_private.discovery_skip(target_id uuid) returns boolean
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

create function regor_friends_private.discovery_reset() returns boolean
language plpgsql security definer set search_path=''
as $$
begin
 if auth.uid() is null then return false; end if;
 delete from public.discovery_skips where actor_id=auth.uid();
 return true;
end $$;

create function regor_friends_private.photo_list(target_id uuid)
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

create function regor_friends_private.photo_save(photo_slot integer,photo_data text) returns boolean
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

create function public.discovery_deck(search_name text default '')
returns table(id uuid,display_name text,bio text,relationship text)
language sql stable security invoker set search_path=''
as $$ select * from regor_friends_private.discovery_deck(search_name) $$;
create function public.discovery_skip(target_id uuid) returns boolean
language sql security invoker set search_path=''
as $$ select regor_friends_private.discovery_skip(target_id) $$;
create function public.discovery_reset() returns boolean
language sql security invoker set search_path=''
as $$ select regor_friends_private.discovery_reset() $$;
create function public.discovery_photo_list(target_id uuid)
returns table(slot integer,jpeg_base64 text)
language sql stable security invoker set search_path=''
as $$ select * from regor_friends_private.photo_list(target_id) $$;
create function public.discovery_photo_save(photo_slot integer,photo_data text default null) returns boolean
language sql security invoker set search_path=''
as $$ select regor_friends_private.photo_save(photo_slot,photo_data) $$;
revoke all on function public.discovery_deck(text),public.discovery_skip(uuid),public.discovery_reset(),
public.discovery_photo_list(uuid),public.discovery_photo_save(integer,text) from public,anon,authenticated;
grant execute on function public.discovery_deck(text),public.discovery_skip(uuid),public.discovery_reset(),
public.discovery_photo_list(uuid),public.discovery_photo_save(integer,text) to authenticated;
