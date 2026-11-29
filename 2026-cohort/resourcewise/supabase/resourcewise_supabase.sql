-- ResourceWise: Supabase tables + row-level security + insert-only event log
-- Run in Supabase > SQL Editor (project: ResourceWise), whole file at once.
-- Safe to re-run on an EMPTY project. It does not contain any keys or passwords.
-- Column names match src/features/exchange/types/exchange.ts on the dev branch.

------------------------------------------------------------------
-- 0. Tables
------------------------------------------------------------------
create table public.schools (
  school_id      text primary key,
  name           text not null,
  type           text not null,
  region         text not null,
  resource_level text not null
);

-- One row per signed-in person (from users.csv). id = their Supabase Auth user.
create table public.profiles (
  id        uuid primary key references auth.users(id) on delete cascade,
  school_id text not null references public.schools(school_id),
  full_name text not null,
  role      text not null check (role in ('lister','approver'))
);
-- exactly one lister and one approver per school
create unique index profiles_one_role_per_school on public.profiles (school_id, role);

create sequence public.item_seq;
create sequence public.need_seq;
create sequence public.claim_seq;

create table public.items (
  item_id      text primary key default ('I' || lpad(nextval('public.item_seq')::text, 3, '0')),
  school_id    text not null references public.schools(school_id),
  category     text not null check (category in ('paper_writing','books_learning','stem_tech')),
  title        text not null,
  description  text not null default '',
  quantity     integer not null check (quantity >= 0),
  unit         text not null,
  condition    text not null check (condition in ('new','good','usable','needs_repair')),
  photo_file   text not null default '',
  status       text not null default 'submitted'
               check (status in ('submitted','confirmed','available','claimed','transferred')),
  listed_by    uuid references auth.users(id),   -- null for seed rows
  confirmed_by text                              -- approver's name, as the app shows it
);

create table public.needs (
  need_id       text primary key default ('N' || lpad(nextval('public.need_seq')::text, 3, '0')),
  school_id     text not null references public.schools(school_id),
  category      text not null check (category in ('paper_writing','books_learning','stem_tech')),
  description   text not null,
  quantity      integer not null check (quantity >= 1),
  min_condition text not null check (min_condition in ('new','good','usable','needs_repair')),
  needed_by     text not null default '',
  status        text not null default 'open' check (status in ('open','fulfilled'))
);

create table public.claims (
  claim_id         text primary key default ('C' || lpad(nextval('public.claim_seq')::text, 3, '0')),
  item_id          text not null references public.items(item_id),
  from_school_id   text not null references public.schools(school_id),
  to_school_id     text not null references public.schools(school_id),
  need_id          text references public.needs(need_id),
  quantity         integer not null check (quantity >= 1),
  status           text not null default 'pending'
                   check (status in ('pending','approved','declined','transferred')),
  created_at       timestamptz not null default now(),
  claimed_by       uuid references auth.users(id),
  from_verified_by text,
  to_verified_by   text,
  from_verified_id uuid references auth.users(id),
  to_verified_id   uuid references auth.users(id),
  transferred_at   timestamptz,
  check (from_school_id <> to_school_id)          -- rule 3, backstop
);

create table public.events (
  event_id    bigint generated always as identity primary key,
  at          timestamptz not null default now(),
  actor_id    uuid,
  actor_name  text,
  school_id   text,
  action      text not null,       -- e.g. item_listed, item_confirmed, claim_created ...
  entity_type text not null,       -- item | need | claim
  entity_id   text not null,
  details     jsonb not null default '{}'::jsonb
);

------------------------------------------------------------------
-- 1. Helpers: who is the signed-in user?
------------------------------------------------------------------
create function public.my_school() returns text
language sql stable security definer set search_path = public as
$$ select school_id from public.profiles where id = auth.uid() $$;

create function public.my_role() returns text
language sql stable security definer set search_path = public as
$$ select role from public.profiles where id = auth.uid() $$;

create function public.my_name() returns text
language sql stable security definer set search_path = public as
$$ select full_name from public.profiles where id = auth.uid() $$;

-- Internal switch: lets our own server functions change locked columns.
-- It is NOT a plain on/off setting. The guards only trust a secret token that lives in a private
-- table no API role can read, so a signed-in user cannot switch it on by setting 'rw.internal' themselves.
create schema if not exists private;
revoke all on schema private from public, anon, authenticated;
create table private.rw_secret (token text primary key);
insert into private.rw_secret values (gen_random_uuid()::text || gen_random_uuid()::text);
revoke all on private.rw_secret from public, anon, authenticated;

create function public.internal_on() returns boolean
language sql stable security definer set search_path = public, private as
$$ select coalesce(current_setting('rw.internal', true), '') = (select token from private.rw_secret) $$;
create function public.internal_begin() returns void
language sql security definer set search_path = public, private as
$$ select set_config('rw.internal', (select token from private.rw_secret), true) $$;
create function public.internal_end() returns void
language sql security definer set search_path = public, private as
$$ select set_config('rw.internal', '', true) $$;

------------------------------------------------------------------
-- 2. Event log (insert-only, written by the database itself)
------------------------------------------------------------------
create function public.log_event(p_action text, p_type text, p_id text, p_school text, p_details jsonb)
returns void language plpgsql security definer set search_path = public as $$
begin
  insert into public.events(actor_id, actor_name, school_id, action, entity_type, entity_id, details)
  values (auth.uid(), public.my_name(), coalesce(p_school, public.my_school()), p_action, p_type, p_id, coalesce(p_details,'{}'::jsonb));
end $$;

-- Nobody can change or remove an event, not even with the service key.
create function public.events_no_change() returns trigger language plpgsql as $$
begin
  raise exception 'events is insert-only: % is not allowed', tg_op;
end $$;
create trigger events_no_update_delete before update or delete on public.events
  for each row execute function public.events_no_change();
create trigger events_no_truncate before truncate on public.events
  for each statement execute function public.events_no_change();

------------------------------------------------------------------
-- 3. Items: rules 1 and 2
------------------------------------------------------------------
create function public.items_guard() returns trigger language plpgsql security definer set search_path = public as $$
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
    if coalesce(new.photo_file,'') = '' then raise exception 'Photo is missing'; end if;
    new.confirmed_by := public.my_name();
  end if;
  return new;
end $$;
create trigger items_guard before insert or update on public.items
  for each row execute function public.items_guard();

create function public.items_log() returns trigger language plpgsql security definer set search_path = public as $$
begin
  if tg_op = 'INSERT' then
    perform public.log_event('item_listed','item',new.item_id,new.school_id,
      jsonb_build_object('title',new.title,'quantity',new.quantity));
  elsif tg_op = 'UPDATE' and new.status is distinct from old.status then
    perform public.log_event('item_'||new.status,'item',new.item_id,new.school_id,
      jsonb_build_object('from',old.status,'to',new.status));
  elsif tg_op = 'DELETE' then
    perform public.log_event('item_removed','item',old.item_id,old.school_id,
      jsonb_build_object('title',old.title));
    return old;
  end if;
  return new;
end $$;
create trigger items_log after insert or update or delete on public.items
  for each row execute function public.items_log();

------------------------------------------------------------------
-- 4. Needs: rule 1
------------------------------------------------------------------
create function public.needs_guard() returns trigger language plpgsql security definer set search_path = public as $$
begin
  if public.internal_on() then return new; end if;
  if auth.uid() is null then raise exception 'sign in first'; end if;
  if tg_op = 'INSERT' then
    if new.school_id is distinct from public.my_school() then
      raise exception 'You can only post needs for your own school';
    end if;
    if public.my_role() is distinct from 'lister' then
      raise exception 'Only your school''s lister can post needs';
    end if;
    new.status := 'open';
  else
    if old.school_id is distinct from public.my_school() or new.school_id <> old.school_id then
      raise exception 'You can only change records for your own school';
    end if;
    if new.status is distinct from old.status then
      raise exception 'Need status is set automatically';
    end if;
  end if;
  return new;
end $$;
create trigger needs_guard before insert or update on public.needs
  for each row execute function public.needs_guard();

create function public.needs_log() returns trigger language plpgsql security definer set search_path = public as $$
begin
  if tg_op = 'INSERT' then
    perform public.log_event('need_posted','need',new.need_id,new.school_id,
      jsonb_build_object('description',new.description,'quantity',new.quantity));
  elsif tg_op = 'UPDATE' and new.status is distinct from old.status then
    perform public.log_event('need_'||new.status,'need',new.need_id,new.school_id,
      jsonb_build_object('from',old.status,'to',new.status));
  elsif tg_op = 'DELETE' then
    perform public.log_event('need_removed','need',old.need_id,old.school_id,'{}'::jsonb);
    return old;
  end if;
  return new;
end $$;
create trigger needs_log after insert or update or delete on public.needs
  for each row execute function public.needs_log();

------------------------------------------------------------------
-- 5. Claims: rules 3 and 4 (checked inside the database, race-safe)
------------------------------------------------------------------
create function public.claims_guard() returns trigger language plpgsql security definer set search_path = public as $$
declare
  it public.items%rowtype;
  held integer;
begin
  if public.internal_on() then return new; end if;
  if auth.uid() is null then raise exception 'sign in first'; end if;
  if tg_op <> 'INSERT' then
    raise exception 'Claims change only through approve_claim, decline_claim and verify_handoff';
  end if;

  select * into it from public.items where item_id = new.item_id for update;  -- lock: no double-claim race
  if not found then raise exception 'This listing no longer exists'; end if;

  new.to_school_id := public.my_school();                 -- rule 1: acts only for own school
  if public.my_role() is distinct from 'lister' then
    raise exception 'Only your school''s lister can claim';
  end if;
  new.from_school_id := it.school_id;
  if it.school_id = new.to_school_id then                 -- rule 3
    raise exception 'A school cannot claim its own listing';
  end if;
  if it.status not in ('available','confirmed') or it.quantity < 1 then
    raise exception 'This listing is not open to claim';
  end if;
  select coalesce(sum(quantity),0) into held from public.claims
   where item_id = new.item_id and status in ('pending','approved');
  if new.quantity > it.quantity - held then               -- rule 4
    raise exception 'Only % available. Lower the amount.', it.quantity - held;
  end if;
  if new.need_id is not null and not exists
     (select 1 from public.needs where need_id = new.need_id and school_id = new.to_school_id) then
    raise exception 'That need does not belong to your school';
  end if;
  new.status := 'pending';
  new.claimed_by := auth.uid();
  new.created_at := now();
  new.from_verified_by := null; new.to_verified_by := null;
  new.from_verified_id := null; new.to_verified_id := null; new.transferred_at := null;
  return new;
end $$;
create trigger claims_guard before insert or update on public.claims
  for each row execute function public.claims_guard();

-- keep a need's status in step with its claims
create function public.sync_need(p_need text) returns void language plpgsql security definer set search_path = public as $$
begin
  if p_need is null then return; end if;
  perform public.internal_begin();
  update public.needs n set status =
    case when coalesce((select sum(quantity) from public.claims c
                        where c.need_id = n.need_id and c.status <> 'declined'),0) >= n.quantity
         then 'fulfilled' else 'open' end
  where n.need_id = p_need;
  perform public.internal_end();
end $$;

create function public.claims_after() returns trigger language plpgsql security definer set search_path = public as $$
begin
  perform public.sync_need(new.need_id);
  if tg_op = 'INSERT' then
    perform public.log_event('claim_created','claim',new.claim_id,new.to_school_id,
      jsonb_build_object('item_id',new.item_id,'quantity',new.quantity,'from_school',new.from_school_id));
  end if;
  return new;
end $$;
create trigger claims_after after insert or update on public.claims
  for each row execute function public.claims_after();

-- Approve / decline: an approver at the GIVING school
create function public.approve_claim(p_claim text) returns void
language plpgsql security definer set search_path = public as $$
declare c public.claims%rowtype;
begin
  select * into c from public.claims where claim_id = p_claim for update;
  if not found then raise exception 'This claim no longer exists'; end if;
  if public.my_role() is distinct from 'approver' or public.my_school() is distinct from c.from_school_id then
    raise exception 'Only the giving school''s approver can approve a claim';
  end if;
  if c.status <> 'pending' then raise exception 'Only pending claims can be approved'; end if;
  perform public.internal_begin();
  update public.claims set status = 'approved' where claim_id = p_claim;
  perform public.internal_end();
  perform public.log_event('claim_approved','claim',p_claim,c.from_school_id,'{}'::jsonb);
end $$;

create function public.decline_claim(p_claim text) returns void
language plpgsql security definer set search_path = public as $$
declare c public.claims%rowtype;
begin
  select * into c from public.claims where claim_id = p_claim for update;
  if not found then raise exception 'This claim no longer exists'; end if;
  if public.my_role() is distinct from 'approver' or public.my_school() is distinct from c.from_school_id then
    raise exception 'Only the giving school''s approver can decline a claim';
  end if;
  if c.status <> 'pending' then raise exception 'Only pending claims can be declined'; end if;
  perform public.internal_begin();
  update public.claims set status = 'declined' where claim_id = p_claim;
  perform public.internal_end();
  perform public.sync_need(c.need_id);
  perform public.log_event('claim_declined','claim',p_claim,c.from_school_id,'{}'::jsonb);
end $$;

-- Rule 5: each side of a handoff is verified only by a user from that school.
create function public.verify_handoff(p_claim text) returns text
language plpgsql security definer set search_path = public as $$
declare
  c  public.claims%rowtype;
  it public.items%rowtype;
  me text := public.my_school();
  giving boolean; receiving boolean; remaining integer;
begin
  select * into c from public.claims where claim_id = p_claim for update;
  if not found then raise exception 'This handoff no longer exists'; end if;
  if public.my_role() is distinct from 'approver' then raise exception 'Only an approver can verify a handoff'; end if;
  giving := (c.from_school_id = me);  receiving := (c.to_school_id = me);
  if not giving and not receiving then
    raise exception 'Only the two schools in this handoff can verify it';
  end if;
  if c.status <> 'approved' then raise exception 'Only approved handoffs can be verified'; end if;

  perform public.internal_begin();
  if giving    then update public.claims set from_verified_by = public.my_name(), from_verified_id = auth.uid() where claim_id = p_claim; end if;
  if receiving then update public.claims set to_verified_by   = public.my_name(), to_verified_id   = auth.uid() where claim_id = p_claim; end if;
  select * into c from public.claims where claim_id = p_claim;
  perform public.log_event(case when giving then 'handoff_verified_giving' else 'handoff_verified_receiving' end,
                           'claim', p_claim, me, '{}'::jsonb);

  if c.from_verified_id is not null and c.to_verified_id is not null then
    select * into it from public.items where item_id = c.item_id for update;
    if c.quantity > it.quantity then
      perform public.internal_end();
      raise exception 'Only % left on the listing', it.quantity;
    end if;
    remaining := it.quantity - c.quantity;
    update public.items set quantity = remaining, status = case when remaining = 0 then 'transferred' else status end
     where item_id = it.item_id;
    update public.claims set status = 'transferred', transferred_at = now() where claim_id = p_claim;
    perform public.log_event('handoff_transferred','claim',p_claim,me,
      jsonb_build_object('item_id',c.item_id,'quantity',c.quantity));
    perform public.internal_end();
    return 'transferred';
  end if;
  perform public.internal_end();
  return 'waiting_for_other_school';
end $$;

------------------------------------------------------------------
-- 6. Row-level security
------------------------------------------------------------------
alter table public.schools  enable row level security;
alter table public.profiles enable row level security;
alter table public.items    enable row level security;
alter table public.needs    enable row level security;
alter table public.claims   enable row level security;
alter table public.events   enable row level security;

-- Reading: signed-in users see schools, staff names, items and needs (that is the exchange).
create policy schools_read  on public.schools  for select to authenticated using (true);
create policy profiles_read on public.profiles for select to authenticated using (true);
create policy items_read    on public.items    for select to authenticated using (true);
create policy needs_read    on public.needs    for select to authenticated using (true);
-- Claims are private to the two schools involved.
create policy claims_read on public.claims for select to authenticated
  using (from_school_id = public.my_school() or to_school_id = public.my_school());
-- Events: each school reads only its own history.
create policy events_read on public.events for select to authenticated
  using (school_id = public.my_school());

-- Writing items/needs: own school only (the triggers add role + status rules).
create policy items_insert on public.items for insert to authenticated with check (school_id = public.my_school());
create policy items_update on public.items for update to authenticated
  using (school_id = public.my_school()) with check (school_id = public.my_school());
create policy items_delete on public.items for delete to authenticated
  using (school_id = public.my_school() and public.my_role() = 'lister' and status in ('submitted','confirmed','available'));

create policy needs_insert on public.needs for insert to authenticated with check (school_id = public.my_school());
create policy needs_update on public.needs for update to authenticated
  using (school_id = public.my_school()) with check (school_id = public.my_school());
create policy needs_delete on public.needs for delete to authenticated
  using (school_id = public.my_school() and public.my_role() = 'lister');

-- Claims: insert only (to_school = your school). All changes go through the three functions above.
create policy claims_insert on public.claims for insert to authenticated with check (to_school_id = public.my_school());

-- Events: NO insert/update/delete policy for app users at all. The database writes them.
-- (Policy-less + revoked = the app cannot add, edit or delete events directly.)

------------------------------------------------------------------
-- 7. Privileges: take away everything the app does not need
------------------------------------------------------------------
revoke all on all tables in schema public from anon, authenticated;
revoke all on all functions in schema public from public, anon, authenticated;

grant select on public.schools, public.profiles, public.items, public.needs, public.claims, public.events to authenticated;
grant insert, update, delete on public.items, public.needs to authenticated;
grant insert on public.claims to authenticated;
grant usage on all sequences in schema public to authenticated;
-- events: SELECT only. No insert/update/delete from the app.

grant execute on function public.my_school(), public.my_role(), public.my_name() to authenticated;
-- internal_on / internal_begin / internal_end / log_event / sync_need are internal: no API role may call them.
grant execute on function public.approve_claim(text), public.decline_claim(text), public.verify_handoff(text) to authenticated;
-- triggers run as the table owner, so they need no grants. log_event / sync_need stay private.

------------------------------------------------------------------
-- 8. Helper for loading users (run AFTER you create the 20 sign-ins)
------------------------------------------------------------------
-- Step: Supabase > Authentication > Users > Add user (email + password), one per row of users.csv.
-- Then, for each person:
--   select public.link_profile('their@email', 'Maria Alvarez', 'S01', 'lister');
create function public.link_profile(p_email text, p_name text, p_school text, p_role text) returns void
language plpgsql security definer set search_path = public, auth as $$
declare uid uuid;
begin
  select id into uid from auth.users where lower(email) = lower(p_email);
  if uid is null then raise exception 'No sign-in found for %', p_email; end if;
  insert into public.profiles(id, school_id, full_name, role) values (uid, p_school, p_name, p_role)
  on conflict (id) do update set school_id = excluded.school_id, full_name = excluded.full_name, role = excluded.role;
end $$;
revoke all on function public.link_profile(text,text,text,text) from public, anon, authenticated;

------------------------------------------------------------------
-- 9. After you load the seed rows (schools, items, needs), run this ONCE so new
--    records get the next free id (I019, N031, ...) instead of colliding with seed ids.
------------------------------------------------------------------
create function public.reset_id_sequences() returns void language plpgsql as $$
begin
  perform setval('public.item_seq',  coalesce((select max(nullif(regexp_replace(item_id,  '\D','','g'),'')::int) from public.items),0)  + 1, false);
  perform setval('public.need_seq',  coalesce((select max(nullif(regexp_replace(need_id,  '\D','','g'),'')::int) from public.needs),0)  + 1, false);
  perform setval('public.claim_seq', coalesce((select max(nullif(regexp_replace(claim_id, '\D','','g'),'')::int) from public.claims),0) + 1, false);
end $$;
revoke all on function public.reset_id_sequences() from public, anon, authenticated;
-- then:  select public.reset_id_sequences();
