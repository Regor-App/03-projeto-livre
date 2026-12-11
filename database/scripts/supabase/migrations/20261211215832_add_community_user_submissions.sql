create table public.study_community_submissions (
 id uuid primary key default gen_random_uuid(),
 owner_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
 kind text not null check(kind in ('community','notice')),
 community_slug text references public.study_communities(slug) on delete cascade,
 title text not null check(char_length(btrim(title)) between 1 and 80),
 body text not null check(char_length(btrim(body)) between 1 and 2000),
 status text not null default 'pending' check(status in ('pending','approved','rejected')),
 created_at timestamptz not null default now(),
 reviewed_at timestamptz,
 check ((kind='community' and community_slug is null and char_length(btrim(body))<=500) or (kind='notice' and community_slug is not null))
);
create index study_submissions_owner_idx on public.study_community_submissions(owner_id,created_at desc);
create index study_submissions_review_idx on public.study_community_submissions(created_at) where status='pending';
alter table public.study_community_submissions enable row level security;
revoke all on public.study_community_submissions from public,anon,authenticated,service_role;
grant select on public.study_community_submissions to authenticated;
grant insert(kind,community_slug,title,body) on public.study_community_submissions to authenticated;
create policy study_submission_own_read on public.study_community_submissions for select to authenticated using(owner_id=(select auth.uid()));
create policy study_submission_own_insert on public.study_community_submissions for insert to authenticated with check(
 owner_id=(select auth.uid()) and status='pending' and reviewed_at is null and
 (kind='community' or exists(select 1 from public.study_community_members m join public.study_communities c on c.slug=m.community_slug where m.community_slug=study_community_submissions.community_slug and m.user_id=(select auth.uid()) and c.active))
);
create function public.study_submission_limit() returns trigger language plpgsql security invoker set search_path='' as $$
begin
 if new.owner_id is distinct from auth.uid() or auth.uid() is null then raise exception 'Invalid submission'; end if;
 perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended(new.owner_id::text,519));
 if (select count(*) from public.study_community_submissions s where s.owner_id=new.owner_id and s.created_at>now()-interval '1 day')>=10 then raise exception 'Daily submission limit'; end if;
 new.title=btrim(new.title); new.body=btrim(new.body);
 return new;
end $$;
revoke all on function public.study_submission_limit() from public,anon,authenticated,service_role;
create trigger study_submission_limit before insert on public.study_community_submissions for each row execute function public.study_submission_limit();
create function public.study_submit_content(submission_kind text,target_slug text,submission_title text,submission_body text)
returns boolean language plpgsql security invoker set search_path='' as $$
begin
 if auth.uid() is null then return false; end if;
 insert into public.study_community_submissions(kind,community_slug,title,body) values(submission_kind,target_slug,submission_title,submission_body);
 return true;
end $$;
create function public.study_my_submissions()
returns table(id uuid,kind text,title text,status text,created_at timestamptz)
language sql stable security invoker set search_path='' as $$
 select s.id,s.kind,s.title,s.status,s.created_at from public.study_community_submissions s where s.owner_id=auth.uid() order by s.created_at desc,s.id limit 50
$$;
revoke all on function public.study_submit_content(text,text,text,text),public.study_my_submissions() from public,anon,authenticated,service_role;
grant execute on function public.study_submit_content(text,text,text,text),public.study_my_submissions() to authenticated;
create function regor_moderation.review_community_submission(submission_id uuid,approve boolean)
returns boolean language plpgsql security invoker set search_path='' as $$
declare item public.study_community_submissions%rowtype; new_slug text;
begin
 if approve is null then return false; end if;
 select * into item from public.study_community_submissions s where s.id=submission_id and s.status='pending' for update;
 if not found then return false; end if;
 if approve then
   if item.kind='community' then
     new_slug='c-'||replace(item.id::text,'-','');
     insert into public.study_communities(slug,title,description) values(new_slug,item.title,item.body);
     insert into public.study_community_members(community_slug,user_id) values(new_slug,item.owner_id);
   else
     if not exists(select 1 from public.study_community_members m join public.study_communities c on c.slug=m.community_slug where m.user_id=item.owner_id and m.community_slug=item.community_slug and c.active) then return false; end if;
     insert into public.study_community_notices(community_slug,title,body) values(item.community_slug,item.title,item.body);
   end if;
 end if;
 update public.study_community_submissions set status=case when approve then 'approved' else 'rejected' end,reviewed_at=now() where id=item.id;
 return true;
end $$;
revoke all on function regor_moderation.review_community_submission(uuid,boolean) from public,anon,authenticated,service_role;
