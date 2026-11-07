# Decisions Nov 3: Plan discussed and accepted
All changes to main go through a pull request reviewed by one teammate, and checks must pass.
Photos: our own photos only. Public domain or CC0 is allowed if we’re short, logged in photo_sources.csv.
eval_only: held out from prompts, tuning and the demo, and used only for scoring.
Audit hash: sha256 of prev_hash plus the sorted, compact JSON of the event. Anything hashed is saved in the row.
Open: a match takes the whole item. XS12 shows this can give more than was asked for. Decide after the hackathon.
