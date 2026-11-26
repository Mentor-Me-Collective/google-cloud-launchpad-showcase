-- supabase/005_items_guard_photo_ref.sql
-- Recreates public.items_guard() with ONE line changed.
-- Run in appbuild after 004_items_photo_lock.sql (PR #28), and only after this PR is approved.
--
-- Change: the "Photo is missing" check (line 53 of the live function) looked only at
-- photo_file, but new uploads only set photo_ref, so approvers could not confirm them.
-- It now checks photo_ref first, then photo_file.
--
-- Everything else is the definition in supabase/resourcewise_supabase.sql (lines 146-197).
-- The trigger items_guard already exists and keeps pointing at this function, so it is
-- not recreated here.

create or replace function public.items_guard() returns trigger language plpgsql security definer set search_path = public as $$
begin
  if public.internal_on() then
    return new;
  end if;
  if auth.uid() is null then
    raise exception 'sign in first';
  end if;

  if tg_op = 'INSERT' then
    if new.school_id is distinct from public.my_school() then
      raise exception 'You can only list items for your own school';
    end if;
    if public.my_role() is distinct from 'lister' then
      raise exception 'Only your school''s lister can post items';
    end if;
    new.status := 'submitted';
    new.listed_by := auth.uid();
    new.confirmed_by := null;
    return new;
  end if;

  -- UPDATE
  if old.school_id is distinct from public.my_school() then
    raise exception 'You can only change records for your own school';
  end if;
  if new.school_id <> old.school_id or new.listed_by is distinct from old.listed_by
     or new.item_id <> old.item_id then
    raise exception 'school, lister and id cannot be changed';
  end if;
  if new.quantity <> old.quantity and old.status <> 'submitted' then
    raise exception 'quantity only changes through a verified handoff';
  end if;

  if new.status is distinct from old.status or new.confirmed_by is distinct from old.confirmed_by then
    -- the only direct status change allowed: submitted -> confirmed by an approver (rule 2)
    if not (old.status = 'submitted' and new.status = 'confirmed') then
      raise exception 'Status can only go from submitted to confirmed here';
    end if;
    if public.my_role() is distinct from 'approver' then
      raise exception 'Only an approver can confirm an item';
    end if;
    if old.listed_by = auth.uid() then
      raise exception 'An approver cannot confirm an item they listed';
    end if;
    -- same checks as the app's confirm checklist
    if new.quantity < 1 then raise exception 'Quantity must be at least 1'; end if;
    if coalesce(new.photo_ref, new.photo_file, '') = '' then raise exception 'Photo is missing'; end if;
    new.confirmed_by := public.my_name();
  end if;
  return new;
end $$;

-- Tests to run after approval:
--   1. As an approver, confirm an item that has photo_ref set and photo_file empty
--      -> now allowed (this was the bug).
--   2. Confirm an item with only photo_file set (an older row) -> still allowed.
--   3. Confirm an item with both photo_ref and photo_file empty -> still fails with "Photo is missing".
--   4. Normal listing, and an approver confirming their own item, behave as before.
--
-- Rollback: run the original function from supabase/resourcewise_supabase.sql
-- (lines 146-196) with "create or replace" in place of "create".
