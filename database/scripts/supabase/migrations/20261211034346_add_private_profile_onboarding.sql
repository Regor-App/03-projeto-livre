-- Onboarding information is private and is not returned by discovery APIs.
create table public.profile_onboarding (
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

create function regor_friends_private.onboarding_finish(display_name_input text,birth_date_input date,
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

create function regor_friends_private.onboarding_own()
returns table(age_years integer,gender text,goal text,habits text[],interests text[])
language sql stable security definer set search_path=''
as $$ select extract(year from age(current_date,o.birth_date))::integer,o.gender,o.goal,o.habits,o.interests
from public.profile_onboarding o where o.owner_id=(select auth.uid()) and (select auth.uid()) is not null $$;
revoke all on function regor_friends_private.onboarding_finish(text,date,text,text,text[],text[],jsonb),regor_friends_private.onboarding_own() from public,anon,authenticated;
grant execute on function regor_friends_private.onboarding_finish(text,date,text,text,text[],text[],jsonb),regor_friends_private.onboarding_own() to authenticated;

create function public.onboarding_finish(display_name_input text,birth_date_input date,
 gender_input text,goal_input text,habits_input text[],interests_input text[],photos_input jsonb)
returns boolean language sql security invoker set search_path=''
as $$ select regor_friends_private.onboarding_finish(display_name_input,birth_date_input,gender_input,goal_input,habits_input,interests_input,photos_input) $$;
create function public.onboarding_own()
returns table(age_years integer,gender text,goal text,habits text[],interests text[])
language sql stable security invoker set search_path=''
as $$ select * from regor_friends_private.onboarding_own() $$;
revoke all on function public.onboarding_finish(text,date,text,text,text[],text[],jsonb),public.onboarding_own() from public,anon,authenticated;
grant execute on function public.onboarding_finish(text,date,text,text,text[],text[],jsonb),public.onboarding_own() to authenticated;
