-- ResourceWise: migration 002 - harden the internal 'rw.internal' switch.
-- For a project that already ran the ORIGINAL resourcewise_supabase.sql. A fresh project does not need this:
-- the updated resourcewise_supabase.sql already includes it. Run once in the SQL Editor, whole file.
-- No data is touched. Safe to run twice.

begin;
-- Internal switch: lets our own server functions change locked columns.
-- It is NOT a plain on/off setting. The guards only trust a secret token that lives in a private
-- table no API role can read, so a signed-in user cannot switch it on by setting 'rw.internal' themselves.
create schema if not exists private;
revoke all on schema private from public, anon, authenticated;
create table if not exists private.rw_secret (token text primary key);
insert into private.rw_secret select gen_random_uuid()::text || gen_random_uuid()::text where not exists (select 1 from private.rw_secret);
revoke all on private.rw_secret from public, anon, authenticated;

create or replace function public.internal_on() returns boolean
language sql stable security definer set search_path = public, private as
$$ select coalesce(current_setting('rw.internal', true), '') = (select token from private.rw_secret) $$;
create or replace function public.internal_begin() returns void
language sql security definer set search_path = public, private as
$$ select set_config('rw.internal', (select token from private.rw_secret), true) $$;
create or replace function public.internal_end() returns void
language sql security definer set search_path = public, private as
$$ select set_config('rw.internal', '', true) $$;

create or replace function public.sync_need(p_need text) returns void language plpgsql security definer set search_path = public as $$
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

create or replace function public.approve_claim(p_claim text) returns void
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

create or replace function public.decline_claim(p_claim text) returns void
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

create or replace function public.verify_handoff(p_claim text) returns text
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

-- No API role may call the internal helpers (new functions get default grants on Supabase, so revoke explicitly).
revoke all on function public.internal_on(), public.internal_begin(), public.internal_end() from public, anon, authenticated;
revoke all on function public.log_event(text,text,text,text,jsonb), public.sync_need(text) from public, anon, authenticated;
-- the three functions the app may call keep their grants (create or replace does not remove them):
grant execute on function public.approve_claim(text), public.decline_claim(text), public.verify_handoff(text) to authenticated;
commit;

-- check (should show 'false' for both columns on every internal function):
select p.proname, has_function_privilege('anon',p.oid,'execute') as anon, has_function_privilege('authenticated',p.oid,'execute') as authenticated
from pg_proc p join pg_namespace n on n.oid=p.pronamespace where n.nspname='public' order by 3 desc, 1;
