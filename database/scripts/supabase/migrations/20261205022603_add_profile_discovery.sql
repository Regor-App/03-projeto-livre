alter table public.profiles
    add column discoverable boolean not null default false;

grant insert (discoverable), update (discoverable) on table public.profiles to authenticated;

-- Keep direct access to the table under the existing own-profile policies.
create function public.discover_profiles(search_name text default '')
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
