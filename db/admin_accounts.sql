begin;
create schema regor_account_private;
revoke all on schema regor_account_private from public, anon, authenticated;
grant usage on schema regor_account_private to authenticated;

create table regor_account_private.readers (
    user_id uuid primary key references auth.users(id) on delete cascade
);
alter table regor_account_private.readers enable row level security;
revoke all on regor_account_private.readers from public, anon, authenticated;

create function regor_account_private.accounts(term text, confirmed boolean, page_no integer)
returns jsonb language plpgsql stable security definer set search_path = '' as $$
begin
    if not exists (select 1 from regor_account_private.readers where user_id = auth.uid()) then
        raise insufficient_privilege using message = 'Acesso restrito';
    end if;
    if page_no = -1 then return 'true'::jsonb; end if;
    if page_no is null or page_no < 0 or term is null or length(term) > 128 then
        raise invalid_parameter_value;
    end if;
    return (select coalesce(jsonb_agg(to_jsonb(a)), '[]'::jsonb) from (
        select u.id, p.display_name, p.username, u.email_confirmed_at is not null as verified,
               (u.created_at at time zone 'UTC')::date as registered
        from auth.users u left join public.profiles p on p.id = u.id
        where u.deleted_at is null and u.email is not null
          and (confirmed is null or (u.email_confirmed_at is not null) = confirmed)
          and (term = '' or strpos(lower(p.display_name),lower(term)) > 0
               or strpos(lower(p.username),lower(term)) > 0 or u.id::text = lower(term))
        order by u.created_at desc, u.id
        limit 21 offset page_no::bigint * 20
    ) a);
end;
$$;

create function public.regor_admin_accounts(term text, confirmed boolean, page_no integer)
returns jsonb language sql stable security invoker set search_path = ''
as $$ select regor_account_private.accounts(term, confirmed, page_no) $$;

revoke all on function regor_account_private.accounts(text,boolean,integer),
    public.regor_admin_accounts(text,boolean,integer) from public, anon, authenticated;
grant execute on function regor_account_private.accounts(text,boolean,integer),
    public.regor_admin_accounts(text,boolean,integer) to authenticated;
commit;
