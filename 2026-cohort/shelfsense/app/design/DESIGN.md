# ShelfSense — design plan

**Subject:** perishable stock in a small Nigerian grocery shop (bread, tomatoes, milk, yoghurt, eggs).
**Who:** Funmi, shop owner, mid-range Android, weak signal, not technical.
**Core action:** approve the morning action card for each product.
**Moment of use:** 7 a.m., standing at the shelf before the bread van arrives, one hand on the phone.

## Directions considered
1. Market-stall picture book — forest-green header band, the illustrated shopkeeper, flat produce tiles, mint pills. **Picked (the user chose it).**
2. Ledger — cream paper, ink-black serif numerals, a shopkeeper's notebook. Lost: too quiet for a glanceable morning check.
3. Traffic-light board — black page with huge red/amber/green blocks. Lost: harsh, and the user picked a friendly look.

## Palette (tokens in src/global.css)
| Name | Hex | Token |
|---|---|---|
| Shop green | #0A6C45 | accent, hero band |
| Shelf white | #FAFBF6 | background |
| Ink teal | #10293A | foreground |
| Mint | #E6F5EC | mint (pills, banners) |
| Mango | #F5B638 / soft #FFF4E2 | warning, amber card |
| Pepper red | #E0453A | danger (expiring today) |
| Sky blue | #3B6FE0 | accuracy chart |

Green = good, amber = act soon, red = expiring today. Light-only: the picture is a light app.

## Type
SF Pro / Roboto. Hero numerals 56 bold, hero titles 28 bold, section headings 20 bold, row titles 15 semibold,
secondary 12–13 muted. Numbers tabular.

## Imagery
The illustrated shopkeeper cut from each picked screen (a different pose per tab) sits right in the green band.
Products are flat illustrated tiles on coloured rounded squares, cut from the pictures; bread and yoghurt drawn to match.

## Shell
```
┌───────────────────────────────┐
│ ███ green band: title + art ██│  ← scrolls with content
│ page content (cards, lists)   │
│                               │
│ [Home][Stock][Impact][History]│  ← native floating tab bar
└───────────────────────────────┘
```
Action Cards, Next-Day Check, Settings are pushed full screens with their own back chevron.

## Screens
Home: band (Today's Stock 82%) → ring + Daily Progress → Today's Tasks rows (urgent amber) → Saved this week → Recent activity.
Alternative considered: deck of cards straight on Home — rejected; the picture opens on freshness and tasks.
Stock Check: band → search → ring card → product rows with big steppers and manual expiry dates → recently checked → Save.
Impact: band → period pills → 4 chart cards → meals banner → top items → environment tiles.
History: band → week impact card → day-grouped activity log.

## Signature moment
**The approval stamp.** Approving an action card (button or swipe right) presses a green "APPROVED" seal onto the card
(scale 1.3→1, fade in, slight rotation), success haptic, then the card slides off and the next lifts into place.
Clearing the whole deck fires one celebration: "All done for today" with the ₦ the decisions are expected to save.
Motion dial: standard (timing tokens only).

## Unmistakable
A Lagos corner shop's morning, told by its shopkeeper: green band, Funmi beside her shelf, and a stamp on every decision.
