create table private.account_access (
  account_id uuid primary key references auth.users (id) on delete cascade,
  customer_id text not null unique,
  paid_until timestamptz not null
);

create function public.set_account_access(account_id uuid, customer_id text, paid_until timestamptz)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
begin
  insert into private.account_access as access (account_id, customer_id, paid_until)
  values (set_account_access.account_id, set_account_access.customer_id, set_account_access.paid_until)
  on conflict on constraint account_access_pkey
  do update set customer_id = excluded.customer_id, paid_until = excluded.paid_until;
  return true;
exception when unique_violation then
  return false;
end;
$$;

revoke all on function public.set_account_access(uuid, text, timestamptz) from public, anon, authenticated;
grant execute on function public.set_account_access(uuid, text, timestamptz) to service_role;

create function private.has_paid_access()
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1 from private.account_access a where a.account_id = auth.uid() and a.paid_until > now()
  );
$$;

create function private.has_room()
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select count(*) < 5000 from public.sync_items i where i.account_id = auth.uid();
$$;

create policy "Sync needs paid access" on public.sync_items
  as restrictive for all to authenticated
  using ((select private.has_paid_access()))
  with check ((select private.has_paid_access()));

create policy "Accounts have an item limit" on public.sync_items
  as restrictive for insert to authenticated
  with check ((select private.has_room()));

alter table public.sync_items
  add constraint sync_items_size check (
    length(collection) <= 50 and length(item_key) <= 200 and length(payload) <= 100000
  );
