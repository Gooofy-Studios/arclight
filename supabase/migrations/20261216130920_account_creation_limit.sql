create schema if not exists private;

create table private.account_creations (
  address_hash text not null,
  created_at timestamptz not null default now()
);

create index account_creations_address_time on private.account_creations (address_hash, created_at);

create function public.allow_account_creation(address_hash text, max_per_hour integer)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
  recent integer;
begin
  delete from private.account_creations where created_at < now() - interval '1 hour';

  select count(*) into recent
  from private.account_creations c
  where c.address_hash = allow_account_creation.address_hash;

  if recent >= max_per_hour then
    return false;
  end if;

  insert into private.account_creations (address_hash) values (allow_account_creation.address_hash);
  return true;
end;
$$;

revoke all on schema private from public, anon, authenticated;
revoke all on function public.allow_account_creation(text, integer) from public, anon, authenticated;
grant execute on function public.allow_account_creation(text, integer) to service_role;
