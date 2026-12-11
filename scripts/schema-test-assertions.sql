-- CI only: assert the schema has no seed data and blocks direct client access.
do $$
declare t record; n bigint;
begin
  for t in select schemaname,tablename from pg_tables where schemaname in ('public','regor_chat','regor_moderation') loop
    execute format('select count(*) from %I.%I',t.schemaname,t.tablename) into n;
    if n <> 0 then raise exception 'Unexpected initial data in %.%',t.schemaname,t.tablename; end if;
    if not (select relrowsecurity from pg_class where oid=format('%I.%I',t.schemaname,t.tablename)::regclass) then
      raise exception 'RLS disabled for %.%',t.schemaname,t.tablename;
    end if;
    if t.tablename <> 'profiles' and has_table_privilege('authenticated',format('%I.%I',t.schemaname,t.tablename),'SELECT') then
      raise exception 'Unexpected direct client access to %.%',t.schemaname,t.tablename;
    end if;
  end loop;
end $$;
