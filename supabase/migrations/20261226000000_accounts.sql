-- WaveDeck's database. Supabase Auth keeps the account itself (name, email, picture); this adds
-- only the backup of each user's custom EQ presets.

create table public.eq_presets (
  user_id uuid primary key default auth.uid() references auth.users (id) on delete cascade,
  presets jsonb not null
    check (jsonb_typeof(presets) = 'array' and pg_column_size(presets) <= 262144),
  updated_at timestamptz not null default now()
);

-- Every request runs as the signed-in user, and may only touch that user's own row.
alter table public.eq_presets enable row level security;

create policy "Read own presets" on public.eq_presets
  for select to authenticated using ((select auth.uid()) = user_id);
create policy "Add own presets" on public.eq_presets
  for insert to authenticated with check ((select auth.uid()) = user_id);
create policy "Change own presets" on public.eq_presets
  for update to authenticated
  using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);

revoke all on public.eq_presets from anon, authenticated;
grant select, insert, update on public.eq_presets to authenticated;

-- In-app account deletion (required by Google Play). Takes no arguments: it can only ever delete
-- the caller, and the preset backup goes with the account.
create function public.delete_my_account() returns void
  language sql security definer set search_path = ''
  as $$ delete from auth.users where id = (select auth.uid()) $$;

revoke all on function public.delete_my_account() from public, anon;
grant execute on function public.delete_my_account() to authenticated;
