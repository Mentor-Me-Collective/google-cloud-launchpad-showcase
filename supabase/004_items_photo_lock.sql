-- supabase/004_items_photo_lock.sql
-- Draft by Ramya Kota, revised after review. Run in appbuild only after the PR is approved.
--
-- Goal: app users (signed in through Supabase) cannot set items.photo_ref or
-- items.photo_hash. Only the photo service can.
--
-- How it tells them apart:
--   App users reach the database through Supabase as the role 'authenticated' (or 'anon').
--   The photo service on Cloud Run connects with the database-url login (postgres) and sets
--   rw.internal to the private token in the same transaction, which items_guard requires.
--   The function is SECURITY INVOKER (the default), so current_user is the caller's role.
--   Do not add SECURITY DEFINER: inside a definer function current_user is the owner,
--   and the check below would never fire.
--
-- Trigger order: triggers on one table fire in name order, so items_guard runs first,
-- then items_photo_lock. items_guard is not changed.

create or replace function public.items_photo_lock()
returns trigger
language plpgsql
set search_path to 'public'
as $function$
begin
  -- Only app users are locked out. The photo service and the SQL Editor pass through.
  if current_user not in ('authenticated', 'anon') then
    return new;
  end if;

  if tg_op = 'INSERT' then
    -- A new listing never arrives with a photo reference; the photo service adds it later.
    new.photo_ref := null;
    new.photo_hash := null;
  elsif new.photo_ref is distinct from old.photo_ref
     or new.photo_hash is distinct from old.photo_hash then
    raise exception 'photo_ref and photo_hash can only be set by the photo service';
  end if;

  return new;
end
$function$;

drop trigger if exists items_photo_lock on public.items;

create trigger items_photo_lock
  before insert or update on public.items
  for each row execute function public.items_photo_lock();

-- Tests (run each block on its own in the SQL Editor; each rolls back, so nothing changes).
-- The SQL Editor only shows the last line's result, so read pass/fail by error vs "Success".
-- Replace <lister uuid> with the item's listed_by value, and <item id> with that item's id:
--   select item_id, listed_by from public.items where listed_by is not null limit 1;
--
-- Test 1: an app user cannot change photo_ref.
--   PASS = ERROR "photo_ref and photo_hash can only be set by the photo service". FAIL = "Success".
--   begin;
--   set local role authenticated;
--   set local request.jwt.claims = '{"sub":"<lister uuid>","role":"authenticated"}';
--   update public.items set photo_ref = 'x' where item_id = '<item id>';
--   rollback;
--
-- Test 2: the same user can still edit other fields.
--   PASS = "Success". FAIL = any error.
--   begin;
--   set local role authenticated;
--   set local request.jwt.claims = '{"sub":"<lister uuid>","role":"authenticated"}';
--   update public.items set title = title where item_id = '<item id>';
--   rollback;
--
-- Test 3: the photo service (postgres + rw.internal token) can set it.
--   items_guard refuses changes with no sign-in ("sign in first") unless rw.internal holds the token,
--   so the photo service must set it in the same transaction. This sets it without printing the token.
--   PASS = "Success". FAIL = "sign in first" or any other error.
--   begin;
--   do $$ begin
--     perform set_config('rw.internal', (select token from private.rw_secret limit 1), true);
--   end $$;
--   update public.items set photo_ref = 'test' where item_id = '<item id>';
--   rollback;
--
-- Test 4 (after the deploy): upload a real photo through the app. photo_ref and photo_hash are set.
--
-- Rollback (undo everything this file did):
--   drop trigger if exists items_photo_lock on public.items;
--   drop function if exists public.items_photo_lock();
