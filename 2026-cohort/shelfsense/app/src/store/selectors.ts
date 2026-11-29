import { addDays, daysBetween, todayKey } from '@/lib/dates';
import type { ActionCard, CardAction, Decision, Outcome, Product, ShopSnapshot, StockCheck } from '@/types/models';

export type LoopStep = 'rate' | 'count' | 'decide' | 'done';

export function decisionFor(decisions: Decision[], cardId: string): Decision | undefined {
  return decisions
    .filter((d) => d.cardId === cardId)
    .reduce<Decision | undefined>((latest, decision) => {
      if (!latest) return decision;
      if (decision.revision !== undefined && latest.revision !== undefined) {
        return decision.revision > latest.revision ? decision : latest;
      }
      return decision.decidedAt >= latest.decidedAt ? decision : latest;
    }, undefined);
}

export function outcomeFor(outcomes: Outcome[], cardId: string): Outcome | undefined {
  return outcomes
    .filter((o) => o.cardId === cardId)
    .reduce<Outcome | undefined>((latest, outcome) => (!latest || outcome.recordedAt >= latest.recordedAt ? outcome : latest), undefined);
}

export function cardsOn(cards: ActionCard[], date: string): ActionCard[] {
  return cards.filter((c) => c.date === date);
}

/** Cards from the most recent earlier day that still need a next-day rating. */
export function cardsToRate(s: ShopSnapshot, today = todayKey()): ActionCard[] {
  const earlier = s.cards.filter((c) => c.date < today);
  if (earlier.length === 0) return [];
  const last = earlier.reduce((a, c) => (c.date > a ? c.date : a), earlier[0].date);
  // Only ask about the last 3 days; older unrated cards are let go.
  if (daysBetween(last, today) > 3) return [];
  return earlier.filter((c) => c.date === last && !outcomeFor(s.outcomes, c.id));
}

export function stockCheckedToday(stockChecks: StockCheck[], today = todayKey()): boolean {
  return stockChecks.some((s) => s.date === today);
}

export function pendingCards(s: ShopSnapshot, today = todayKey()): ActionCard[] {
  return cardsOn(s.cards, today).filter((c) => !decisionFor(s.decisions, c.id));
}

export function loopStep(s: ShopSnapshot, today = todayKey()): LoopStep {
  if (cardsToRate(s, today).length > 0) return 'rate';
  if (!stockCheckedToday(s.stockChecks, today)) return 'count';
  if (pendingCards(s, today).length > 0) return 'decide';
  return 'done';
}

/** Latest stock check per product on or before a date. */
export function latestStock(stockChecks: StockCheck[], productId: string, onOrBefore: string): StockCheck | undefined {
  let best: StockCheck | undefined;
  for (const s of stockChecks) {
    if (s.productId !== productId || s.date > onOrBefore) continue;
    if (!best || s.date > best.date) best = s;
  }
  return best;
}

/**
 * Freshness = average across products of how much shelf life is left (days left ÷ shelf life),
 * as a percentage. Counts the stock as of the latest check on or before the date.
 */
export function freshness(products: Product[], stockChecks: StockCheck[], date: string): number | null {
  const parts: number[] = [];
  for (const p of products) {
    const s = latestStock(stockChecks, p.id, date);
    if (!s) continue;
    const left = Math.max(0, daysBetween(date, s.expiryDate));
    parts.push(Math.min(1, (left + 1) / p.shelfLifeDays));
  }
  if (parts.length === 0) return null;
  return Math.round((parts.reduce((a, v) => a + v, 0) / parts.length) * 100);
}

/** Average freshness over the 7 days ending on `date`, to compare weeks. */
export function weekFreshness(products: Product[], stockChecks: StockCheck[], date: string): number | null {
  const vals: number[] = [];
  for (let i = 0; i < 7; i++) {
    const f = freshness(products, stockChecks, addDays(date, -i));
    if (f !== null) vals.push(f);
  }
  if (vals.length === 0) return null;
  return Math.round(vals.reduce((a, v) => a + v, 0) / vals.length);
}

/** What the card asks for once Funmi's edit is applied. */
export function effectiveAction(card: ActionCard, decision?: Decision): { action: CardAction; quantity?: number; discountPct?: number } {
  if (decision?.decision !== 'edit') return { action: card.action, quantity: card.quantity, discountPct: card.discountPct };
  const action = decision.editedAction ?? card.action;
  if (action === 'DISCOUNT') return { action, discountPct: decision.editedQuantity ?? card.discountPct };
  if (action === 'ORDER') return { action, quantity: decision.editedQuantity ?? card.quantity };
  return { action };
}
