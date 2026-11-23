ResourceWise Decisions

Every decision the team has made, newest first. Add new ones the same day, with the reason. The Team Hub's Decisions tab mirrors this file.

Open
Question	Options	Recommendation	Decide by
Add Ramya's 15 new items (I101 to I118)?	Add now, or after the deadline	After the deadline, unless the demo needs them. New items change the answer key	Nov 24
Limited database role for the photo service	Keep the postgres connection, or create a role that can only touch what the service needs	Create the limited role after the deadline, and note the tradeoff in the README	After Nov 28
Made
Nov 22: Demo accounts confirmed; public sign-up off
Decision: The 20 demo accounts in appbuild were marked confirmed by SQL (email_confirmed_at set for @example.org users only). Public sign-up is turned off, so only the 20 demo accounts can exist.
Why: The accounts use fictional emails, so they could never receive Supabase's confirmation link, and every sign-in failed with "Email not confirmed." Leaving sign-up open would let anyone on the internet create an account.
Evidence: A direct sign-in test for lister.s09@example.org returned HTTP 200 after the fix.
Nov 22: App-only NVIDIA key
Decision: The deployed app uses one NVIDIA key made only for the app, stored in Google Secret Manager as nvidia-api-key. Only the resourcewise-run service account can read it (Secret Manager Secret Accessor on this secret only). Everyone keeps their own key for local testing.
Why: No personal key in production, and no key ever sent by DM or chat.
Nov 22: Photo upload flow
Decision: Xoli builds the upload endpoint (POST /items/{item_id}/photo). DD's photo_security.process_upload does the checks (PR #23), in order: size, real image, file type, pixel bomb, strip location data, NVIDIA person check, fingerprint, store. Accepted photos are saved and their photo_ref and photo_hash recorded. Held photos are saved privately in held/ for a person to review. Rejected photos are never saved. Every decision is logged to Cloud Logging. The app's storage access is create and read only, with no delete.
Follow-up: Held photos may contain a person if the AI was unavailable. A team member reviews and deletes the held/ folder by hand.
Why: Each person keeps their own lane, and photos of people never reach normal storage.
Nov 22: Database connection for the photo service
Decision: The photo service reads the Supabase Session pooler connection string from Secret Manager as database-url, readable only by resourcewise-run. The project Owner adds it directly; it is never sent by DM.
Known tradeoff: For the deadline, the connection uses the main postgres database account, which bypasses row-level security. After the deadline, switch to a limited role that can only touch what the service needs (see Open).
Nov 21: Photo columns
Decision: items gets two columns, photo_ref and photo_hash, added with ADD COLUMN IF NOT EXISTS and saved in the repo as supabase/003_photo_columns.sql.
Follow-up: Add both columns to the columns items_guard locks, so only server functions can set them and a lister can't change an item's photo fingerprint.
Why: The photo endpoint and the /confirm photo check need them, and a rebuild must include them.
Nov 21: Photo swap
Decision: All 60 item photos are in the repo (PR #24), resized to 1024px with location data stripped, each logged in photo_sources.csv with source, photographer, license and held-out flag. Licenses: Unsplash, Pexels and team photos. I035 is a 3D render and is labeled as such. Printed words that are part of an item (posters, word cards) are allowed; names, logos, handwriting and student work are not.
Follow-up: Test I034 (a poster with a cartoon child) against the person check, or swap it.
Nov 18: Least-privilege Google Cloud access
Decision: The app runs as its own service account, resourcewise-run, created by the project Owner. DD (deployer) has only: Cloud Run Source Developer, Service Usage Consumer, Secret Manager Admin, Storage Admin, and Service Account User on resourcewise-run only.
Removed: Cloud Run Admin, project-wide Service Account User, and IAM Admin.
Why: Project-wide Service Account User or IAM Admin would let a user act as Google's built-in service accounts, which have broad access. Scoping to one app identity keeps the blast radius small.
Nov 17: Person check handles thinking-model answers
Decision: detect_person strips one leading <think>…</think> block, then still requires exactly YES or NO. Anything else (unfinished thinking, two answers, an answer buried in a sentence, an empty reply) is held for review. 12 tests pass (PR #20).
Follow-up (resolved in PR #23): NVIDIA_MAX_TOKENS defaulted to 5, which would cut a reasoning model off mid-thought. PR #23 adds NVIDIA_ENABLE_THINKING=false, which turns the model's thinking off for the person check.
Why: The reasoning model writes its thinking first. Without this, every photo would be held for review.
Nov 17: Team Hub is the source of truth
Decision: Decisions, tasks, blockers, access info and how-tos live in the ResourceWise Team Hub, not only in Slack.
Why: Program guidance: comms get buried in Slack, so the team needs one living doc to work from asynchronously.
Nov 15: NVIDIA model
Decision: nvidia/nemotron-3-nano-omni-30b-a3b-reasoning via build.nvidia.com (free endpoint, takes a photo plus text). Used for category suggestion, and for person detection.
Result: 94.4% (17 of 18) on the held-out set, scored once with a frozen prompt, vs 44.4% for the keyword baseline. paper_writing 6/6, books_learning 5/6, stem_tech 6/6. Dev set 95.2%.
Known weak spot: math manipulatives (pattern blocks, base-ten blocks, fraction tiles) get labeled stem_tech instead of books_learning.
Limits: 18 items is a small sample (one item = 5.6 points). Only 2 of the 18 had photos, so this is mostly text-based. Rerun with photos after the photo swap.
Nov 15: Final deadline
Decision: Final submission is due Nov 28, 2026. Confirm the exact time in the BUILD guide.
Nov 14: Supabase in a team-owned organization
Decision: Supabase lives in the team org ResourceWise, project appbuild. Owners: E.L. and Ramya. Developers: DD and Xoli. Ramya's personal project is retired once the app works against appbuild.
Why: No single person's account should hold the project, and two Owners avoid a lockout.
Nov 14: MFA required
Decision: Every Supabase member turns on MFA for their own account, by team rule.
Why: The Supabase Free plan can't enforce MFA at the organization level.
Nov 13: Database is Supabase
Decision: Supabase for data, sign-in, school rules and the events log. Not Cloud SQL.
Why: Already built and tested by Ramya, free, and the rules are enforced in the database itself (row-level security and triggers), not just in the app.
Nov 13: No admin account
Decision: Only listers and approvers. User U21 (admin) is left out.
Why: No rule needs an admin, and an all-powerful account is the easiest thing to abuse.
Nov 13: App screens
Decision: Xoli builds the app screens from docs/newly-handoff.md using a free code assistant (Firebase Studio, Gemini Code Assist or GitHub Copilot Free).
Nov 13: Nobody shares API keys
Decision: Keys live in your own environment variable for testing, or in Google Secret Manager for the deployed app. Never in files, chat, DMs or the repo.
Nov 11: Move off Newly
Decision: Build with free tools (Supabase, Google Cloud Run, free code assistants) instead of Newly.
Why: Newly credits can't be shared across the team. The program confirmed any platform is fine as long as the core code is in GitHub.
Nov 10: ResourceWise build kept, SchoolSupplyHub dropped
Why: SchoolSupplyHub included out-of-scope items (furniture, a laptop, chemicals) and didn't use our seed data.
Nov 7: Photos
Decision: Our own photos first, then CC0 or public domain. Unsplash allowed if logged in photo_sources.csv with its link and "Unsplash License." No people, name tags, student work or school logos.
Why: Licensing and student privacy.
Nov 7: Accuracy targets
Decision: Category accuracy 90%+, top-1 match 80%+, top-3 match 95%+, false matches on no-match needs under 5%. Reported per category.
Why: With 25 no-match needs, one miss is 4%, so the targets are measurable.
Nov 5: Audit hash rule
Decision: hash = sha256(prev_hash + json.dumps({transfer_id, event_type, user_id, school_id, data}, sort_keys=True, separators=(",", ":"))). The first event's prev_hash is "". Anything that goes into the hash, including the timestamp, is saved in the row.
Why: So anyone can recheck the chain later. Verified on a real S10 to S09 transfer; a one-field edit is caught.
Nov 4: eval_only meaning
Decision: eval_only items are held out from prompts, tuning, thresholds, the demo and examples shown to the AI. Used only for scoring.
Why: Keeps the accuracy score honest.
Nov 3: Categories and scope
Decision: Three categories: paper_writing, books_learning, stem_tech. Out of scope: chemicals, food, furniture, and any device that could hold student data.
Why: Keeps the MVP focused and safe.
Nov 3: Team structure
Decision: Plan A, lanes. E.L.: lead, authorization tests, audit proof, UX. DD: security. Ramya: data quality. Xoli: builder.
