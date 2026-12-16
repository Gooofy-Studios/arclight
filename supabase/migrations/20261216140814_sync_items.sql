create table public.sync_items (
  account_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  collection text not null,
  item_key text not null,
  payload text not null,
  deleted boolean not null default false,
  updated_at timestamptz not null default now(),
  primary key (account_id, collection, item_key)
);

create index sync_items_account_updated on public.sync_items (account_id, updated_at);

alter table public.sync_items enable row level security;

create policy "Own items are readable" on public.sync_items
  for select to authenticated using (account_id = (select auth.uid()));

create policy "Own items can be added" on public.sync_items
  for insert to authenticated with check (account_id = (select auth.uid()));

create policy "Own items can be changed" on public.sync_items
  for update to authenticated using (account_id = (select auth.uid())) with check (account_id = (select auth.uid()));

create function private.touch_sync_item()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  new.updated_at := clock_timestamp();
  return new;
end;
$$;

create trigger sync_items_touch
  before insert or update on public.sync_items
  for each row execute function private.touch_sync_item();

revoke all on public.sync_items from anon;
grant select, insert, update on public.sync_items to authenticated;
