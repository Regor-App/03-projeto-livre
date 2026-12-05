alter table public.profiles
    add column if not exists bio varchar(500);

update public.profiles set bio = '' where bio is null;

alter table public.profiles
    alter column bio set default '',
    alter column bio set not null,
    add constraint profiles_bio_length check (char_length(bio) <= 160);

grant insert (bio), update (bio) on table public.profiles to authenticated;
