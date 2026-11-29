import { formatUnits } from '@/lib/format';
import type { ActionCard, CardAction, Decision, Outcome, Product, ShopSnapshot } from '@/types/models';

import { effectiveAction, outcomeFor } from './selectors';

export interface ActivityEvent {
  id: string;
  at: string;
  date: string;
  product: Product;
  title: string;
  detail: string;
  amount: string;
}

export function actionTitle(action: CardAction, product: Product, quantity?: number, discountPct?: number): string {
  if (action === 'ORDER') return `Order ${formatUnits(quantity ?? 0, product)}`;
  if (action === 'DISCOUNT') return `${discountPct ?? 0}% off ${product.name.toLowerCase()}`;
  if (action === 'MOVE_TO_FRONT') return `Move ${product.name.toLowerCase()} to front`;
  return `Hold ${product.name.toLowerCase()}`;
}

function decisionWord(d: Decision): string {
  if (d.decision === 'approve') return 'approved';
  if (d.decision === 'edit') return 'changed';
  return 'skipped';
}

/** Recent things that happened in the shop, newest first. */
export function buildActivity(s: ShopSnapshot, limit = 40): ActivityEvent[] {
  const products = new Map(s.products.map((p) => [p.id, p]));
  const cards = new Map<string, ActionCard>(s.cards.map((c) => [c.id, c]));
  const events: ActivityEvent[] = [];

  for (const d of s.decisions) {
    const card = cards.get(d.cardId);
    const product = card ? products.get(card.productId) : undefined;
    if (!card || !product) continue;
    const eff = effectiveAction(card, d);
    events.push({
      id: d.id,
      at: d.decidedAt,
      date: card.date,
      product,
      title: `${actionTitle(eff.action, product, eff.quantity, eff.discountPct)} ${decisionWord(d)}`,
      detail: card.reason,
      amount: eff.action === 'ORDER' && eff.quantity ? formatUnits(eff.quantity, product) : eff.action === 'DISCOUNT' ? `${eff.discountPct}%` : '',
    });
  }
  for (const o of s.outcomes) {
    const card = cards.get(o.cardId);
    const product = card ? products.get(card.productId) : undefined;
    if (!card || !product) continue;
    events.push({
      id: o.id,
      at: o.recordedAt,
      date: o.recordedAt.slice(0, 10),
      product,
      title: `${product.name} rated "${ratingLabel(o)}"`,
      detail: `${formatUnits(o.unitsSold, product)} sold, ${o.unitsWasted} thrown away`,
      amount: `${o.unitsWasted} wasted`,
    });
  }
  for (const c of s.stockChecks) {
    const product = products.get(c.productId);
    if (!product) continue;
    events.push({
      id: c.id,
      at: c.checkedAt,
      date: c.date,
      product,
      title: `${product.name} counted`,
      detail: c.labelReadBy === 'ai' ? 'Expiry date recorded' : 'Counted by hand',
      amount: formatUnits(c.units, product),
    });
  }
  return events.sort((a, b) => (a.at < b.at ? 1 : -1)).slice(0, limit);
}

export function ratingLabel(o: Outcome): string {
  if (o.rating === 'right') return 'Right';
  if (o.rating === 'too_much') return 'Too much';
  if (o.rating === 'too_little') return 'Too little';
  if (o.rating === 'mixed') return 'Mixed';
  return 'Unscored';
}

export { outcomeFor };
