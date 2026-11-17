# Supabase `appbuild` security checks — 2026-11-16

Project: `appbuild` (ResourceWise org, team-owned). Run by Ramya Kota in the Supabase SQL Editor after the rebuild from `supabase/resourcewise_supabase.sql` (hardened version, includes the internal-flag fix; `002_harden_internal_flag.sql` was not needed).

## Rebuild results
| Check | Result |
|---|---|
| schools / items / needs seeded | 10 / 60 / 50 |
| auth users created | 20 (lister + approver for S01–S10) |
| `select count(*) from public.profiles` | 20 |

## Check 1: who can run each function in `public`
Query:
```sql
select p.proname as function_name,
       has_function_privilege('anon', p.oid, 'execute') as anon_can_run,
       has_function_privilege('authenticated', p.oid, 'execute') as signed_in_can_run
from pg_proc p join pg_namespace n on n.oid = p.pronamespace
where n.nspname = 'public' order by p.proname;
```
Result (20 functions): `anon_can_run` is **false for all 20**. `signed_in_can_run` is **true only for** the six app functions below; every other function (including `log_event`, `link_profile`, `reset_id_sequences`, `internal_begin`, `internal_end`, `internal_on` and all trigger functions) is false.

| function | anon | signed-in |
|---|---|---|
| approve_claim | false | true |
| decline_claim | false | true |
| verify_handoff | false | true |
| my_name | false | true |
| my_role | false | true |
| my_school | false | true |
| claims_after, claims_guard, events_no_change, internal_begin, internal_end, internal_on, items_guard, items_log, link_profile, log_event, needs_guard, needs_log, reset_id_sequences, sync_need | false | false |

## Check 2: row-level security on `public` tables
Query:
```sql
select tablename, rowsecurity as rls_on from pg_tables
where schemaname = 'public' order by tablename;
```
Result: `claims`, `events`, `items`, `needs`, `profiles`, `schools` — **rls_on = true for all 6**.

## Answers to review questions (PR #19)
- Can signed-in users call `log_event` through the API? No (false for both roles above).
- Is RLS on for all six tables? Yes.
