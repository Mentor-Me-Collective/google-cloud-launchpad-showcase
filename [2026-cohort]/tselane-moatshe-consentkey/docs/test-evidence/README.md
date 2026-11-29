# Test evidence (screenshots)

These screenshots show `npm test` run on 28 November 2026 by Tselane on a Windows computer, using the team's integration build (an earlier copy of ConsentKey, before the final showcase changes).

- Result in the screenshots: **138 tests, 138 passed, 0 failed**.
- The final showcase copy (Draft PR #9) contains more tests. Esther and Manoj each ran it and reported **165 passed, 0 failed**. The Firestore rules tests were not run because the emulator was not configured.
- The number in our README and written summary (165) is the one for the showcase copy. The screenshots are kept as evidence of the earlier run and of what the tests cover.

What the tests cover (see the test names in the screenshots): the hash-chained audit log, the three scenarios, role blocks, PIN and lockout, escalation that never approves, the 2-working-day rule with South African public holidays, the Medical restriction and view logging, and the NVIDIA draft helper with its manual fallback.

No PINs, keys or personal data appear in the screenshots.
