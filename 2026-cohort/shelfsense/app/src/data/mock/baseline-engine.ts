/**
 * baselineEngine: the rule-based baseline that writes action cards in MOCK MODE only.
 * It is plain arithmetic on past sales (same-weekday averages, shelf life, stock on hand),
 * with no AI and no network. In live mode the app never calls this: cards come only
 * from POST /cards/generate on the ShelfSense server (see services/api.ts).
 */
import { daysBetween, weekday } from '@/lib/dates';
import type { ActionCard, Confidence, Product, ShopSnapshot, StockCheck } from '@/types/models';

import { DEMAND_PROFILE, weekdayFactor } from './products';

const COVER_DAYS: Record<Product['image'], number> = {
  bread: 1,
  tomatoes: 2,
  milk: 2,
  yoghurt: 5,
  eggs: 7,
};
const PACK_SIZE: Record<Product['image'], number> = {
  bread: 6,
  tomatoes: 1,
  milk: 10,
  yoghurt: 6,
  eggs: 1,
};
const DEMAND_BUFFER = 0.2;

interface SaleSample {
  date: string;
  sold: number;
}

/** Past units sold for one product, read from rated outcomes joined to their cards. */
function salesHistory(snapshot: ShopSnapshot, productId: string): SaleSample[] {
  const cardsById = new Map(snapshot.cards.map((c) => [c.id, c]));
  const samples: SaleSample[] = [];
  for (const o of snapshot.outcomes) {
    const card = cardsById.get(o.cardId);
    if (!card || card.productId !== productId) continue;
    samples.push({ date: card.date, sold: o.unitsSold });
  }
  return samples;
}

/**
 * Expected demand on a given day. Uses the average for the same weekday when there are
 * at least two samples, otherwise the overall average scaled by the weekday pattern,
 * otherwise the product's typical demand.
 */
function expectedDemand(product: Product, samples: SaleSample[], date: string): number {
  const wd = weekday(date);
  const same = samples.filter((s) => weekday(s.date) === wd);
  const factor = weekdayFactor(product.image, wd);
  const profile = DEMAND_PROFILE[product.image].base * factor;
  if (same.length >= 2) {
    const observed = same.reduce((a, s) => a + s.sold, 0) / same.length;
    return observed > 0 ? observed : profile;
  }
  if (samples.length > 0) {
    const avg = samples.reduce((a, s) => a + s.sold / weekdayFactor(product.image, weekday(s.date)), 0) / samples.length;
    const observed = avg * factor;
    return observed > 0 ? observed : profile;
  }
  return profile;
}

/** Confidence from how steady sales are (coefficient of variation) and how much history there is. */
function confidenceFor(product: Product, samples: SaleSample[]): Confidence {
  if (samples.length < 7) return 'Low';
  const normalised = samples.map((s) => s.sold / weekdayFactor(product.image, weekday(s.date)));
  const mean = normalised.reduce((a, v) => a + v, 0) / normalised.length;
  if (mean <= 0) return 'Low';
  const variance = normalised.reduce((a, v) => a + (v - mean) ** 2, 0) / normalised.length;
  const cv = Math.sqrt(variance) / mean;
  if (cv < 0.12) return 'High';
  if (cv < 0.22) return 'Medium';
  return 'Low';
}

/**
 * The recommendation rules (what the live backend will replace with its model):
 * 1. Estimate waste using only days before expiry when the stock can still sell.
 * 2. Recommend a 20% discount for near-expiry waste, otherwise move waste-prone stock front.
 * 3. Include a whole-unit order recommendation through the next delivery on every card.
 */
function generateCard(product: Product, stock: StockCheck, samples: SaleSample[], date: string): ActionCard {
  const units = stock.units;
  const daysLeft = Math.max(0, daysBetween(date, stock.expiryDate));
  const demandToday = expectedDemand(product, samples, date);

  const sellableDays = Math.min(product.shelfLifeDays, Math.max(1, daysLeft));
  const waste = Math.max(0, Math.round(units - demandToday * sellableDays));
  const coverDays = COVER_DAYS[product.image] ?? 5;
  const demandUntilDelivery = demandToday * coverDays;
  const rawOrderQuantity = demandUntilDelivery * (1 + DEMAND_BUFFER);
  const packSize = PACK_SIZE[product.image] ?? 1;
  const orderQuantity = Math.min(500, Math.max(packSize, Math.ceil(rawOrderQuantity / packSize) * packSize));
  const confidence = confidenceFor(product, samples);
  const unitWord = (n: number) => (n === 1 ? product.unit : product.unitPlural);
  const base = {
    id: `${date}-${product.id}`,
    productId: product.id,
    date,
    confidence,
    forecast: demandToday,
    unitsOnHand: units,
    daysToExpiry: daysLeft,
    quantity: orderQuantity,
  };
  if (waste > 0 && daysLeft <= 1) {
    return {
      ...base,
      action: 'DISCOUNT',
      discountPct: 20,
      reason: `About ${waste} ${unitWord(waste)} won't sell in the ${sellableDays} days before expiry. Discount by 20% to move them.`,
      expectedWasteIfNothing: waste,
    };
  }
  if (waste > 0) {
    return {
      ...base,
      action: 'MOVE_TO_FRONT',
      reason: `You have more than you'll sell in ${daysLeft} days. Put the oldest at the front so it goes first.`,
      expectedWasteIfNothing: waste,
    };
  }

  if (units < demandUntilDelivery) {
    return {
      ...base,
      action: 'ORDER',
      reason: `Forecast demand is ${Math.round(demandUntilDelivery)} units until the next delivery. Order ${orderQuantity} with a 20% buffer.`,
      expectedWasteIfNothing: 0,
    };
  }

  return {
    ...base,
    action: 'HOLD',
    reason: `${units} ${unitWord(units)} will cover forecast demand until the next delivery.`,
    expectedWasteIfNothing: 0,
  };
}

export const baselineEngine = { salesHistory, expectedDemand, generateCard };
