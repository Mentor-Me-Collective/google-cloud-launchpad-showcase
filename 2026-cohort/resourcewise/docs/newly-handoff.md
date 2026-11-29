# ResourceWise: move the app to Supabase (handoff spec)

For: whoever builds this next (another code assistant or a teammate).
Base: the `dev` branch of `kotaramya-24/resourcewise` (Expo / React Native app + `website/`).
Work on a new branch `newly-app`, open a small PR into `cyberedot/resourcewise`. Do not push to `main`.

## Goal
Move all data off the device into Supabase so every school sees the same data. Add email + password sign-in. A signed-in user acts only for their own school. All five rules are enforced by the database (row-level security + triggers), not only by the app.

## Do not change
- Seed values (schools, items, needs) and the existing screens' look and behavior.
- Fictional data only. No photos with people.
- Never commit a key. The app uses only the Supabase project URL and the **anon** key, read from env vars (`EXPO_PUBLIC_SUPABASE_URL`, `EXPO_PUBLIC_SUPABASE_ANON_KEY`). The **service_role** key never goes in the app or the repo.

## Step 1: database (already written)
The `supabase/` folder in the repo holds three files, run in this order in Supabase > SQL Editor on an empty project:
1. `supabase/resourcewise_supabase.sql`: tables, rules, events log. It was tested on a local Postgres against every attack in the checklist below.
2. `supabase/seed_data.sql`: 10 schools, 60 items, 50 needs (same values and ids as `seed.ts`). It also runs `reset_id_sequences()`.
3. `supabase/link_profiles.sql`: links the 20 sign-ins to their school and role. Create the sign-ins first (Authentication > Users).

4. `supabase/002_harden_internal_flag.sql`: only for a project that was created from the FIRST version of `resourcewise_supabase.sql`. It replaces the plain `rw.internal` switch with a secret token that API users cannot read or set. A project created from the current `resourcewise_supabase.sql` already has it, so skip this file.

The first ResourceWise project was set up on 12 Nov 2026 from the first version, so it needs file 4. A fresh project does not.

Tables (names match `src/features/exchange/types/exchange.ts`): `schools`, `profiles` (one lister + one approver per school), `items`, `needs`, `claims`, `events`.

Details:
1. Load the seed rows into `schools`, `items`, `needs` (from `src/features/exchange/data/seed.ts`, same values and ids). Use the Table Editor CSV import or the SQL editor. Seed items keep their status (they count as confirmed, as the app does today).
2. Run `select public.reset_id_sequences();` once so new records get the next free id.
3. Create the 20 sign-ins in Authentication > Users (email + password from users.csv; share passwords privately, not in the repo). Then for each person run
   `select public.link_profile('email', 'Full Name', 'S01', 'lister');` (role is `lister` or `approver`; names must match `src/features/exchange/data/staff.ts`).

## Step 2: the five rules, and where each one lives
| # | Rule | Enforced by |
|---|------|-------------|
| 1 | A user creates or changes records only for their own school | RLS policies + `items_guard`, `needs_guard`, `claims_guard` (school is taken from the signed-in profile; a spoofed school is rejected or overwritten) |
| 2 | Only an approver can confirm an item, never one they listed | `items_guard` (role = approver, `listed_by` is not the caller) |
| 3 | A school can't claim its own listing | `claims_guard` + a `check (from_school_id <> to_school_id)` |
| 4 | A claim can't exceed the available quantity | `claims_guard` locks the item row and compares to quantity minus open claims (safe against two claims at once) |
| 5 | Each side of a handoff is verified only by a user from that school | `verify_handoff()`; the giving school's approver marks the giving side, the receiving school's approver the receiving side; stock moves only when both have verified |

Other behavior kept from the app: new items start as `submitted`; confirm needs a photo, quantity ≥ 1, and an allowed category; a claim only holds stock until both sides verify; need status flips to `fulfilled` when claims cover it.

## Step 3: events (insert-only audit log)
Every step is recorded by the database itself (who, which school, what, when): item listed/removed/confirmed, need posted/removed/fulfilled, claim created/approved/declined, each handoff verification, transfer completed. The app cannot write, edit or delete events (no privileges, and a trigger blocks update, delete and truncate even for admins). Each school can read only its own events. The app does not need to write events.

## Step 4: app changes (what the code assistant does)
- **Sign-in screen**: Supabase Auth email + password. Store the session with `expo-secure-store` (already a dependency). On sign-in, load the user's row from `profiles` to get `school_id`, `role`, `full_name`.
- **Remove the school switcher**: delete `src/app/switch-school.tsx` and the "Which school are you?" entry; remove `setActiveSchool`. `activeSchoolID` now comes from the profile. Replace `SCHOOL_STAFF` (`data/staff.ts`) with data from `profiles`.
- **Replace the persisted store** (`store/exchange-store.ts`, currently zustand + local storage) with Supabase reads and writes, keeping the same function names and return shapes (`ClaimResult`, `ConfirmResult`, `VerifyResult`) so screens don't change:
  - `addItem`, `addNeed`, `removeItem`, `removeNeed`: insert/delete on `items` / `needs`. Do not send `status`, `listed_by` or `confirmed_by`; the database sets them.
  - `confirmItem`: `update items set status='confirmed' where item_id = ?` (the database fills `confirmed_by`).
  - `claimItem`: insert into `claims` with `item_id`, `quantity`, `need_id`. Show the database's error text for rules 3 and 4.
  - `approveClaim` / `declineClaim`: `supabase.rpc('approve_claim', { p_claim })` / `'decline_claim'`.
  - `verifyHandoff`: `supabase.rpc('verify_handoff', { p_claim })` returns `'transferred'` or `'waiting_for_other_school'`.
  - Remove `resetDemo` and the local-storage migration, or limit it to a dev-only reset that does not touch production.
- Keep the matching logic (`utils/match.ts`, `review.ts`, `transfer.ts`) as is. It only reads the lists.
- Show friendly messages for database errors (they are plain English).
- **Photos**: keep the current approach for now. Moving photo files to Supabase Storage is a separate step and out of scope here.
- **Privacy page** (`website/app/privacy/page.tsx`): replace "no accounts, no server of its own… stays on your device" with the text below, and update the date.

### Privacy page text
> **The short version.** ResourceWise uses accounts so schools can share supply information with each other. Your school's listings, needs, claims and handoffs are stored in a Supabase database, not only on your device.
>
> **What is stored.** Staff name, work email and school for each sign-in; schools; supply listings; needs; claims and handoff records; and a permanent activity log that records who did what, for which school, and when. The log can be added to but never edited or deleted.
>
> **Who can see it.** Signed-in staff can see schools, listings and needs. A claim and the activity log are visible only to the schools involved. A user can create or change records only for their own school. Passwords are handled by Supabase Auth and are never visible to us.
>
> **Photos.** (Keep the current wording about photos until photo storage moves.)
>
> **Usage analytics.** (Keep the current Newly analytics section.)

## Step 5: acceptance tests (every attack must fail)
Use two schools (A and B) with their lister and approver.
1. A's lister tries to list an item or need for school B → rejected.
2. A's lister tries to confirm an item → rejected. B's approver tries to confirm A's item → rejected. An approver tries to confirm an item they listed → rejected. A different approver of the same school confirms → works.
3. A's lister claims A's own item → rejected.
4. B claims more than available (including two claims that together exceed it) → rejected.
5. A's approver verifies the receiving side, or a lister verifies, or a third school verifies → rejected. Giving approver + receiving approver both verify → transfer completes and stock drops once.
6. Signed-in app user tries to insert, update or delete in `events` → rejected. Same for an admin: update/delete/truncate fail.
7. Signed-out user reads anything → rejected. A signed-in user with no profile does anything → rejected.
8. Search the repo and git history for keys: no `service_role`, no passwords, no `.env`.

## Gotchas
- Seed rows have no `listed_by`, and their log entries have no actor name. That is expected.
- Never set `rw.internal` yourself. The guards trust it only when it equals a secret token in `private.rw_secret`, which only `internal_begin()` can set and no API role can call. Internal helpers (`log_event`, `sync_need`, `internal_*`) must stay unexecutable by `anon` and `authenticated`.
- If a new table is added, enable RLS on it before adding data.
