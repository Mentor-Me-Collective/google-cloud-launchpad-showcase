# ShelfSense — Shop-owner interview feedback log

**Source:** ShelfSense Interview Responses (Google Form), 5 interviews, 13–15 Nov 2026 · **Interviewers:** Seuna (2), Moses (3) · **Compiled:** 21 Nov 2026 by Moses

All owners agreed to take part and know their answers are anonymous. No names, phone numbers or addresses are recorded. Quotes are paraphrased.

## The five interviews

| # | Interviewer | Location | Shop | Products | How they decide orders | Orders perishables | Most wasted | Waste per week | Biggest problem (paraphrased) | Test the app? |
|---|---|---|---|---|---|---|---|---|---|---|
| 1 | Seuna | Buea, Cameroon | Small grocery | 50–200 | Written records (notebook) | A few times a week | Bread, tomatoes, milk | ~6 loaves, 3 kg tomatoes, 4 sachets of milk | Losing money on what gets thrown away | Yes |
| 2 | Seuna | Buea, Cameroon | Small grocery | Under 50 | Written records (notebook) | Weekly | Tomatoes, green spices | Nothing to half a basket of tomatoes; up to 5 eggs returned | Thrown-away stock means lost money | Maybe |
| 3 | Moses | Lagos, Nigeria | Market stall | Under 50 | Written records (notebook) | Weekly | Tomatoes, vegetables, fruit | 3–6 kg tomatoes, 2–4 kg vegetables | Knowing the right quantity to buy so less is wasted | Yes |
| 4 | Moses | Lagos, Nigeria | Small grocery | Under 50 | Written records (notebook) | When stock runs low | Bread, milk, sausage rolls, juice | ~3 loaves, 3–8 tins of milk, 1 pack of drinks | Stops ordering items that go to waste, then customers ask for them and they're out | Yes |
| 5 | Moses | Besançon, France | Small grocery | 50–200 | Software (Orisha Commerce) | A few times a month | Milk, yoghurt, eggs | A few loaves, 3–5 kg tomatoes | Current tools don't track expiry dates or predict demand | Maybe |

## Findings

Severity: **High** = changes what we build or claim before 28 Nov · **Medium** = changes defaults, wording or the pitch · **Low** = future idea.

| # | Finding | Evidence | Severity | What we do | Owner | Status |
|---|---|---|---|---|---|---|
| 1 | The problem is real and is about money | All 5 name waste or getting quantities wrong as their biggest problem; 1 and 2 talk about lost money directly | High | Lead the pitch, README and deck with money lost to waste (₦ saved on the Impact page) | Moses | To do (deck) |
| 2 | Owners want control over the advice | 3 of 5 would follow "order 12 loaves" only if they can change it; 2 would follow it as is | High | Keep Edit on every card (F7). Say in the deck that the owner always decides | Kiaron (built), Moses (deck) | Built ✓ |
| 3 | Cutting orders to avoid waste causes stockouts | Interview 4: stopped ordering items that wasted, then customers asked for them; all 5 run out of items at least sometimes (score 2–4 of 5) | High | Supports the v1.2 rule: order to last until the next delivery, and show the order on every card. Use this quote in the pitch: ShelfSense balances waste *and* stockouts | Kiaron (v1.2 code), Moses (pitch) | v1.2 change sent to Kiaron |
| 4 | Owners will record yesterday's waste | 5 of 5 are willing: 3 "easily", 2 "if it is very quick" | High | Keep the next-day check to the three short questions in F8. Answers PRD open question 1 | Kiaron (built) | Built ✓ |
| 5 | Shelf lives are shorter than the app's defaults | Bread 3–5 days (app 4), milk ~5 days (app 7), tomatoes 2–4 days in Buea but 7–12 in Lagos, eggs 1–2 weeks to a month (app 21) | Medium | Keep shelf life editable per shop (PRD says defaults are editable). Consider lowering milk to 5 days; re-run the backtest if defaults change | Moses (backtest), Kiaron (setting) | Open |
| 6 | Owners order weekly or a few times a week, not daily | Interviews 1–5: a few times a week, weekly, weekly, when low, a few times a month | Medium | Supports the per-product "delivery every" setting in v1.2. Partly answers PRD open question 9; pack sizes were not asked | Kiaron (v1.2 code) | v1.2 change sent to Kiaron |
| 7 | Most owners keep a notebook; one already uses software | 4 of 5 use a notebook (like it because it's fast, needs no internet; dislike that it gets lost or entries are forgotten); 1 uses Orisha Commerce | Medium | Position ShelfSense as a phone replacement for the notebook that also remembers expiry dates. Future idea: work alongside existing shop software | Moses (pitch) | To do (deck) |
| 8 | Internet is only fair in some shops | Reliability 3 of 5 in both Buea shops, 4 in Lagos, 5 in France | Medium | Keep offline mode with sync (built). Mention it in the demo | Kiaron (built) | Built ✓ |
| 9 | Owners have little time and small teams | Interview 5: interested if it doesn't add work, very small team; 2 owners would record waste only "if it is very quick" | Medium | Keep the < 2-minute target for the morning loop; time it in usability tests | Moses (usability test) | To do |
| 10 | All 5 prefer WhatsApp to an app | 5 of 5 chose WhatsApp | Low (for this release) | Out of MVP scope. Top item in the README "Future Ideas": the morning cards sent on WhatsApp. Answers PRD open question 6 | Moses (README) | To do |
| 11 | English works for most | 4 of 5 English, 1 French (France). Nobody asked for Pidgin or Yoruba | Low | Keep English. Future idea: French. Answers PRD open question 8 | — | Answered |
| 12 | Owners already discount, move to front, give away or return to supplier | Discount (4), move to front (3), give away (2), return to supplier (2) | Low | Discount and move-to-front match our cards. Future idea: "return to supplier" and "donate" actions | Moses (README) | Future idea |
| 13 | Owners are open to testing | 3 yes, 2 maybe | Medium | Ask the 3 "yes" owners to try the live demo link this week for usability and SUS scores, with the tester notice | Moses, Seuna | To do |

## PRD open questions answered

| PRD question | Answer from interviews |
|---|---|
| 1 — Do owners record yesterday's waste reliably? | Yes, if it's quick: 5 of 5 willing (3 easily, 2 if very quick) |
| 6 — Should cards be on WhatsApp? | All 5 prefer WhatsApp. Out of MVP; top Future Idea |
| 8 — Pidgin or Yoruba? | Not requested: 4 English, 1 French |
| 9 — Pack sizes and delivery days? | Partly: owners order weekly to a few times a week, supporting the delivery setting; pack sizes not asked |

## Limits of this evidence

- 5 interviews across 3 countries is a small, convenience sample; treat findings as signals, not proof.
- One interview is in France, outside the Lagos persona; it is kept because it adds the "existing software" view.
- Kiaron and Djenabou have not added interviews yet. Any added before 25 Nov will be included here.
- Waste amounts are owners' estimates, in mixed units, so they are not used for the Impact baseline (which stays synthetic and labelled so).
