import { addDays, daysBetween, weekday } from '@/lib/dates';
import type { DailyMetric, Metrics, ShopSnapshot } from '@/types/models';

import { DEMAND_PROFILE, weekdayFactor } from './products';

/**
 * Computes the impact numbers the live GET /metrics endpoint returns.
 * Baseline = what a by-feel order typically wastes for that product on that weekday.
 * Saved = baseline minus actual waste (never below zero), in units, kg and money.
 * A stockout is an outcome rated "Too little".
 */
export function computeMetrics(snapshot: ShopSnapshot, from: string, to: string): Metrics {
  const products = new Map(snapshot.products.map((p) => [p.id, p]));
  const cards = new Map(snapshot.cards.map((c) => [c.id, c]));
  const span = Math.max(0, daysBetween(from, to));
  const days: DailyMetric[] = [];
  const byDay = new Map<string, DailyMetric & { rated: number; right: number }>();
  for (let i = 0; i <= span; i++) {
    const date = addDays(from, i);
    const day = { date, unitsWasted: 0, baselineUnitsWasted: 0, kgSaved: 0, moneySaved: 0, stockouts: 0, accuracyPct: null, rated: 0, right: 0 };
    byDay.set(date, day);
  }
  const byProduct = new Map<string, { kgSaved: number; unitsSaved: number }>();

  for (const o of snapshot.outcomes) {
    const card = cards.get(o.cardId);
    if (!card) continue;
    const day = byDay.get(card.date);
    const product = products.get(card.productId);
    if (!day || !product) continue;
    const profile = DEMAND_PROFILE[product.image];
    const baseline = profile.base * weekdayFactor(product.image, weekday(card.date)) * profile.baselineWasteRate;
    const savedUnits = Math.max(0, baseline - o.unitsWasted);
    day.unitsWasted += o.unitsWasted;
    day.baselineUnitsWasted += baseline;
    day.kgSaved += savedUnits * product.unitWeightKg;
    day.moneySaved += savedUnits * product.unitCost;
    day.rated += 1;
    if (o.rating === 'right') day.right += 1;
    if (o.soldOut) day.stockouts += 1;
    const agg = byProduct.get(product.id) ?? { kgSaved: 0, unitsSaved: 0 };
    agg.kgSaved += savedUnits * product.unitWeightKg;
    agg.unitsSaved += savedUnits;
    byProduct.set(product.id, agg);
  }

  let rated = 0;
  let right = 0;
  for (const d of byDay.values()) {
    rated += d.rated;
    right += d.right;
    days.push({
      date: d.date,
      unitsWasted: d.unitsWasted,
      baselineUnitsWasted: Math.round(d.baselineUnitsWasted * 10) / 10,
      kgSaved: Math.round(d.kgSaved * 10) / 10,
      moneySaved: Math.round(d.moneySaved),
      stockouts: d.stockouts,
      accuracyPct: d.rated > 0 ? Math.round((d.right / d.rated) * 100) : null,
    });
  }

  const sum = (k: 'unitsWasted' | 'baselineUnitsWasted' | 'stockouts' | 'moneySaved' | 'kgSaved') =>
    days.reduce((a, d) => a + d[k], 0);

  return {
    from,
    to,
    days,
    totals: {
      unitsWasted: sum('unitsWasted'),
      baselineUnitsWasted: Math.round(sum('baselineUnitsWasted')),
      stockouts: sum('stockouts'),
      moneySaved: Math.round(sum('moneySaved')),
      kgSaved: Math.round(sum('kgSaved') * 10) / 10,
      accuracyPct: rated > 0 ? Math.round((right / rated) * 100) : null,
    },
    byProduct: [...byProduct.entries()]
      .map(([productId, v]) => ({ productId, kgSaved: Math.round(v.kgSaved * 10) / 10, unitsSaved: Math.round(v.unitsSaved) }))
      .sort((a, b) => b.kgSaved - a.kgSaved),
  };
}
