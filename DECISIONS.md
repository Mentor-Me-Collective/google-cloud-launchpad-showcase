# ResourceWise Decisions

Every decision the team has made, newest first. Add new ones the same day, with the reason. The Team Hub's Decisions tab mirrors this file.

## Open

| Question | Options | Recommendation | Decide by |
| :--- | :--- | :--- | :--- |
| Which NVIDIA key does the deployed app use? | A shared team key, or one person's key | One key made only for the app. DD adds it straight into Secret Manager, so it never travels by DM or chat. Everyone keeps their own key for local testing | Nov 19 check-in |
| Who builds the photo upload endpoint? | DD builds it as a PR for Xoli to review, or Xoli builds it and DD adds the security checks | DD builds it as a PR, since Xoli owns the app screens | Nov 19 check-in |
| Add Ramya's 15 new items (I101 to I118)? | Add now, or after the deadline | After the deadline, unless the demo needs them. New items change the answer key | Nov 19 check-in |

## Made

### Nov 18: Least-privilege Google Cloud access
- **Decision:** The app runs as its own service account, `resourcewise-run`, created by the project Owner. DD (deployer) has only: Cloud Run Source Developer, Service Usage Consumer, Secret Manager Admin, Storage Admin, and Service Account User on `resourcewise-run` only.
- **Removed:** Cloud Run Admin, project-wide Service Account User, and IAM Admin.
- **Why:** Project-wide Service Account User or IAM Admin would let a user act as Google's built-in service accounts, which have broad access. Scoping to one app identity keeps the blast radius small.

### Nov 17: Person check handles thinking-model answers
- **Decision:** `detect_person` strips one leading `<think>…</think>` block, then still requires exactly YES or NO. Anything else (unfinished thinking, two answers, an answer buried in a sentence, an empty reply) is held for review. 12 tests pass (PR #20).
- **Follow-up:** `NVIDIA_MAX_TOKENS` defaults to 5, which cuts a reasoning model off mid-thought. Raise it (around 1024) before deploying.
- **Why:** The reasoning model writes its thinking first. Without this, every photo would be held for review.

### Nov 17: Team Hub is the source of truth
- **Decision:** Decisions, tasks, blockers, access info and how-tos live in the ResourceWise Team Hub, not only in Slack.
- **Why:** Program guidance: comms get buried in Slack, so the team needs one living doc to work from asynchronously.

### Nov 15: NVIDIA model
- **Decision:** `nvidia/nemotron-3-nano-omni-30b-a3b-reasoning` via build.nvidia.com (free endpoint, takes a photo plus text). Used for category suggestion, and for person detection.
- **Result:** 94.4% (17 of 18) on the held-out set, scored once with a frozen prompt, vs 44.4% for the keyword baseline. paper_writing 6/6, books_learning 5/6, stem_tech 6/6. Dev set 95.2%.
- **Known weak spot:** math manipulatives (pattern blocks, base-ten blocks, fraction tiles) get labeled stem_tech instead of books_learning.
- **Limits:** 18 items is a small sample (one item = 5.6 points). Only 2 of the 18 had photos, so this is mostly text-based. Rerun with photos after the photo swap.

### Nov 15: Final deadline
- **Decision:** Final submission is due Nov 28, 2026. Confirm the exact time in the BUILD guide.

### Nov 14: Supabase in a team-owned organization
- **Decision:** Supabase lives in the team org **ResourceWise**, project **appbuild**. Owners: E.L. and Ramya. Developers: DD and Xoli. Ramya's personal project is retired once the app works against appbuild.
- **Why:** No single person's account should hold the project, and two Owners avoid a lockout.

### Nov 14: MFA required
- **Decision:** Every Supabase member turns on MFA for their own account, by team rule.
- **Why:** The Supabase Free plan can't enforce MFA at the organization level.

### Nov 13: Database is Supabase
- **Decision:** Supabase for data, sign-in, school rules and the events log. Not Cloud SQL.
- **Why:** Already built and tested by Ramya, free, and the rules are enforced in the database itself (row-level security and triggers), not just in the app.

### Nov 13: No admin account
- **Decision:** Only listers and approvers. User U21 (admin) is left out.
- **Why:** No rule needs an admin, and an all-powerful account is the easiest thing to abuse.

### Nov 13: App screens
- **Decision:** Xoli builds the app screens from `docs/newly-handoff.md` using a free code assistant (Firebase Studio, Gemini Code Assist or GitHub Copilot Free).

### Nov 13: Nobody shares API keys
- **Decision:** Keys live in your own environment variable for testing, or in Google Secret Manager for the deployed app. Never in files, chat, DMs or the repo.

### Nov 11: Move off Newly
- **Decision:** Build with free tools (Supabase, Google Cloud Run, free code assistants) instead of Newly.
- **Why:** Newly credits can't be shared across the team. The program confirmed any platform is fine as long as the core code is in GitHub.

### Nov 10: ResourceWise build kept, SchoolSupplyHub dropped
- **Why:** SchoolSupplyHub included out-of-scope items (furniture, a laptop, chemicals) and didn't use our seed data.

### Nov 7: Photos
- **Decision:** Our own photos first, then CC0 or public domain. Unsplash allowed if logged in `photo_sources.csv` with its link and "Unsplash License." No people, name tags, student work or school logos.
- **Why:** Licensing and student privacy.

### Nov 7: Accuracy targets
- **Decision:** Category accuracy 90%+, top-1 match 80%+, top-3 match 95%+, false matches on no-match needs under 5%. Reported per category.
- **Why:** With 25 no-match needs, one miss is 4%, so the targets are measurable.

### Nov 5: Audit hash rule
- **Decision:** `hash = sha256(prev_hash + json.dumps({transfer_id, event_type, user_id, school_id, data}, sort_keys=True, separators=(",", ":")))`. The first event's prev_hash is "". Anything that goes into the hash, including the timestamp, is saved in the row.
- **Why:** So anyone can recheck the chain later. Verified on a real S10 to S09 transfer; a one-field edit is caught.

### Nov 4: eval_only meaning
- **Decision:** eval_only items are held out from prompts, tuning, thresholds, the demo and examples shown to the AI. Used only for scoring.
- **Why:** Keeps the accuracy score honest.

### Nov 3: Categories and scope
- **Decision:** Three categories: `paper_writing`, `books_learning`, `stem_tech`. Out of scope: chemicals, food, furniture, and any device that could hold student data.
- **Why:** Keeps the MVP focused and safe.

### Nov 3: Team structure
- **Decision:** Plan A, lanes. E.L.: lead, authorization tests, audit proof, UX. DD: security. Ramya: data quality. Xoli: builder.
