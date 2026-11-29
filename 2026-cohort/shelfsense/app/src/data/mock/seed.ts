import { addDays, todayKey } from '@/lib/dates';
import type { ActionCard, Decision, Outcome, Rating, ShopSnapshot, StockCheck } from '@/types/models';

import { baselineEngine } from './baseline-engine';
import { DEMAND_PROFILE, MOCK_PRODUCTS, weekdayFactor } from './products';

export const SEED_DAYS = 28;

/** Small deterministic PRNG so the demo data is the same on every reset. */
function mulberry32(seed: number) {
  let a = seed;
  return () => {
    a |= 0;
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function at(date: string, hour: number, minute: number): string {
  const [y, m, d] = date.split('-').map(Number);
  return new Date(y, m - 1, d, hour, minute).toISOString();
}

/**
 * Builds 28 days of history ending yesterday: a stock check, an action card, Funmi's
 * decision and the next-day outcome for each product each day. Waste starts near the
 * by-feel baseline and falls as the cards learn, with Saturday peaks and quiet Sundays.
 * Yesterday's cards are decided but not rated yet, so the first launch opens on the
 * next-day check.
 */
export function buildSeed(today = todayKey()): ShopSnapshot {
  const rand = mulberry32(1203);
  const snapshot: ShopSnapshot = {
    products: MOCK_PRODUCTS.map((p) => ({ ...p })),
    stockChecks: [],
    cards: [],
    decisions: [],
    outcomes: [],
  };

  for (let back = SEED_DAYS; back >= 1; back--) {
    const date = addDays(today, -back);
    const progress = (SEED_DAYS - back) / (SEED_DAYS - 1);
    const wd = new Date(`${date}T12:00:00`).getDay();

    for (const product of snapshot.products) {
      const profile = DEMAND_PROFILE[product.image];
      const typical = profile.base * weekdayFactor(product.image, wd);
      const demand = Math.max(1, Math.round(typical * (0.85 + rand() * 0.3)));
      const units = Math.max(0, Math.round(typical * (0.5 + rand() * 1.4)));
      const expiryIn = Math.floor(rand() * Math.min(product.shelfLifeDays, 5));

      const stock: StockCheck = {
        id: `sc-${date}-${product.id}`,
        productId: product.id,
        date,
        units,
        expiryDate: addDays(date, expiryIn),
        labelReadBy: rand() < 0.3 ? 'ai' : 'manual',
        checkedAt: at(date, 7, 2 + Math.floor(rand() * 12)),
      };
      snapshot.stockChecks.push(stock);

      const card: ActionCard = baselineEngine.generateCard(product, stock, baselineEngine.salesHistory(snapshot, product.id), date);
      snapshot.cards.push(card);

      const roll = rand();
      const decision: Decision = {
        id: `d-${card.id}`,
        cardId: card.id,
        decision: roll < 0.78 ? 'approve' : roll < 0.9 ? 'edit' : 'reject',
        decidedAt: at(date, 7, 15 + Math.floor(rand() * 20)),
      };
      if (decision.decision === 'edit' && card.action === 'ORDER' && card.quantity) {
        decision.editedQuantity = Math.max(1, card.quantity + (rand() < 0.5 ? -2 : 2));
      }
      if (decision.decision === 'edit' && card.action !== 'ORDER') {
        decision.editedAction = card.action === 'DISCOUNT' ? 'MOVE_TO_FRONT' : 'HOLD';
      }
      snapshot.decisions.push(decision);

      // Yesterday stays unrated: that is this morning's next-day check.
      if (back === 1) continue;

      const baselineWaste = typical * profile.baselineWasteRate;
      const rejectPenalty = decision.decision === 'reject' ? 1.5 : 1;
      let wasted = Math.round(baselineWaste * (1 - 0.6 * progress) * (0.6 + rand() * 0.8) * rejectPenalty);
      let sold = Math.min(demand, units + (card.quantity ?? 0));
      let rating: Rating = 'right';
      if (rand() > 0.7 + 0.22 * progress) {
        rating = wasted > baselineWaste * 0.7 ? 'too_much' : 'too_little';
      }
      if (rating === 'too_little') {
        wasted = 0;
        sold = Math.round(demand * 0.85);
      }
      const outcome: Outcome = {
        id: `o-${card.id}`,
        cardId: card.id,
        soldOut: rating === 'too_little',
        rating,
        unitsSold: sold,
        unitsWasted: wasted,
        recordedAt: at(addDays(date, 1), 6, 50 + Math.floor(rand() * 9)),
      };
      snapshot.outcomes.push(outcome);
    }
  }
  return snapshot;
}
