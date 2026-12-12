-- CI only: adult friends chat directly; minors still need approval. Rolled back.
begin;
insert into auth.users(id) select ('00000000-0000-0000-0000-00000000000'||n)::uuid from generate_series(1,4) n;
insert into public.profiles(id,display_name) select id,'Teste '||right(id::text,1) from auth.users on conflict (id) do nothing;
-- 1 and 2 are adults; 3 and 4 are minors.
insert into public.profile_onboarding(owner_id,birth_date,gender,goal,habits,interests)
select id, current_date - (case when right(id::text,1) in ('1','2') then interval '25 years' else interval '14 years' end),
 'not_specified', 'undecided', '{}', '{}' from auth.users;
insert into public.friendships(requester_id,recipient_id,status)
select ('00000000-0000-0000-0000-00000000000'||a)::uuid,('00000000-0000-0000-0000-00000000000'||b)::uuid,'accepted'
from (values (1,2),(1,3),(3,4)) v(a,b);
do $$
declare u1 uuid:='00000000-0000-0000-0000-000000000001'; u2 uuid:='00000000-0000-0000-0000-000000000002';
 u3 uuid:='00000000-0000-0000-0000-000000000003'; u4 uuid:='00000000-0000-0000-0000-000000000004';
begin
 perform set_config('request.jwt.claim.sub',u1::text,true);
 if not public.chat_send(u2,'oi') then raise exception 'adult friends must be able to chat'; end if;
 if public.chat_send(u3,'oi') then raise exception 'adult must not reach a minor without approval'; end if;
 if (select count(*) from public.chat_contacts())<>1 then raise exception 'wrong adult contact list'; end if;
 perform set_config('request.jwt.claim.sub',u3::text,true);
 if public.chat_send(u4,'oi') then raise exception 'minors still require approval'; end if;
end $$;
rollback;
