-- Shared moderated study spaces; membership is private to each account.
create table public.study_communities (
 slug text primary key check (slug ~ '^[a-z0-9-]{1,40}$'),
 title text not null check (char_length(title) between 1 and 80),
 description text not null check (char_length(description) between 1 and 500),
 active boolean not null default true
);
create table public.study_community_members (
 community_slug text not null references public.study_communities(slug) on delete cascade,
 user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
 joined_at timestamptz not null default now(),
 primary key (community_slug,user_id)
);
create index study_community_members_user_idx on public.study_community_members(user_id,community_slug);
create table public.study_community_notices (
 id uuid primary key default gen_random_uuid(),
 community_slug text not null references public.study_communities(slug) on delete cascade,
 title text not null check(char_length(title) between 1 and 100),
 body text not null check(char_length(body) between 1 and 2000),
 published_at timestamptz not null default now()
);
create index study_community_notices_feed_idx on public.study_community_notices(community_slug,published_at desc);
alter table public.study_communities enable row level security;
alter table public.study_community_members enable row level security;
alter table public.study_community_notices enable row level security;
revoke all on public.study_communities,public.study_community_members,public.study_community_notices from public,anon,authenticated,service_role;
grant select on public.study_communities,public.study_community_notices to authenticated;
grant select,delete on public.study_community_members to authenticated;
grant insert(community_slug) on public.study_community_members to authenticated;
create policy study_catalog_read on public.study_communities for select to authenticated
 using (active and (select auth.uid()) is not null);
create policy study_members_own_read on public.study_community_members for select to authenticated
 using (user_id=(select auth.uid()));
create policy study_members_own_join on public.study_community_members for insert to authenticated
 with check (user_id=(select auth.uid()) and exists(select 1 from public.study_communities c where c.slug=community_slug and c.active));
create policy study_members_own_leave on public.study_community_members for delete to authenticated
 using (user_id=(select auth.uid()));
create policy study_notices_members_read on public.study_community_notices for select to authenticated
 using (published_at<=now() and exists(select 1 from public.study_community_members m join public.study_communities c on c.slug=m.community_slug where m.community_slug=study_community_notices.community_slug and m.user_id=(select auth.uid()) and c.active));
create function public.study_community_list()
returns table(slug text,title text,description text,joined boolean)
language sql stable security invoker set search_path='' as $$
 select c.slug,c.title,c.description,exists(select 1 from public.study_community_members m where m.community_slug=c.slug and m.user_id=auth.uid())
 from public.study_communities c where c.active order by c.title,c.slug limit 100
$$;
create function public.study_community_membership(target_slug text,join_group boolean)
returns boolean language plpgsql security invoker set search_path='' as $$
begin
 if auth.uid() is null or target_slug is null or join_group is null then return false; end if;
 if join_group then
   if not exists(select 1 from public.study_communities c where c.slug=target_slug and c.active) then return false; end if;
   insert into public.study_community_members(community_slug) values(target_slug) on conflict do nothing;
 else
   delete from public.study_community_members m where m.community_slug=target_slug and m.user_id=auth.uid();
 end if;
 return true;
end $$;
create function public.study_community_feed(target_slug text)
returns table(id uuid,title text,body text,published_at timestamptz)
language sql stable security invoker set search_path='' as $$
 select n.id,n.title,n.body,n.published_at from public.study_community_notices n
 where n.community_slug=target_slug order by n.published_at desc,n.id limit 50
$$;
revoke all on function public.study_community_list(),public.study_community_membership(text,boolean),public.study_community_feed(text) from public,anon,authenticated,service_role;
grant execute on function public.study_community_list(),public.study_community_membership(text,boolean),public.study_community_feed(text) to authenticated;
insert into public.study_communities(slug,title,description) values
 ('programacao','Programação','Algoritmos, desenvolvimento de software e boas práticas de código.'),
 ('ciencias','Ciências','Temas de ciência, pesquisa e aprendizagem.'),
 ('design','Design','Interfaces, acessibilidade e criatividade.'),
 ('projetos','Estudos e projetos','Organização de estudos e desenvolvimento de projetos acadêmicos.');
insert into public.study_community_notices(community_slug,title,body)
 select slug,'Boas-vindas','Este é um espaço de estudo compartilhado. Acompanhe os avisos publicados pela administração. Sua participação não revela seu perfil a outros membros.' from public.study_communities;
