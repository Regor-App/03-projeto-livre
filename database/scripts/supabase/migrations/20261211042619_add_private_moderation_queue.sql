-- Administrative moderation is accessible only through privileged database access,
-- never through the desktop Data API or a client-side role.
create schema regor_moderation;
revoke all on schema regor_moderation from public, anon, authenticated, service_role;

create table regor_moderation.report_decisions (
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
create index report_decisions_report_idx on regor_moderation.report_decisions(report_id,decided_at);
create index user_reports_pending_queue_idx on public.user_reports(created_at,id) where status='pending';

create view regor_moderation.pending_reports with (security_invoker=true) as
 select id, reason, created_at
 from public.user_reports where status='pending';
revoke all on regor_moderation.pending_reports from public, anon, authenticated, service_role;

create function regor_moderation.log_decision() returns trigger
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
create trigger report_decision_audit after update of status on public.user_reports
for each row execute function regor_moderation.log_decision();

create function regor_moderation.resolve_report(target_report uuid, decision text) returns boolean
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
