import { daysBetween, todayKey } from '@/lib/dates';
import { storage } from '@/lib/storage';
import type {
  ActionCard,
  Decision,
  Metrics,
  Outcome,
  Product,
  ShopSnapshot,
  StockCheck,
} from '@/types/models';

import { baselineEngine } from './baseline-engine';
import { computeMetrics } from './metrics';
import { buildSeed } from './seed';
import { scoreOutcome } from '@/utils/outcomes';

/**
 * An in-app stand-in for the Cloud Run backend. It answers the same requests as the live
 * API, keeps its own database in MMKV (separate from the app's cache) and adds a short
 * delay so loading states are visible.
 */
const DB_KEY = 'shelfsense.mock-db.v1';
const LATENCY_MS = 220;

function wait(): Promise<void> {
  return new Promise((r) => setTimeout(r, LATENCY_MS));
}

function load(): ShopSnapshot {
  const raw = storage.getString(DB_KEY);
  if (raw) return JSON.parse(raw) as ShopSnapshot;
  const seeded = buildSeed();
  save(seeded);
  return seeded;
}

function save(db: ShopSnapshot): void {
  storage.set(DB_KEY, JSON.stringify(db));
}

function uid(prefix: string): string {
  return `${prefix}-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 7)}`;
}

export const mockServer = {
  async getProducts(): Promise<Product[]> {
    await wait();
    return load().products;
  },

  async updateProduct(product: Product): Promise<Product> {
    await wait();
    const db = load();
    db.products = db.products.map((p) => (p.id === product.id ? product : p));
    save(db);
    return product;
  },

  async postStockCheck(input: Omit<StockCheck, 'id' | 'checkedAt'> & { requestId?: string; id?: string }): Promise<StockCheck> {
    await wait();
    const db = load();
    const check: StockCheck = { ...input, id: input.id ?? input.requestId ?? uid('sc'), checkedAt: new Date().toISOString() };
    if (db.stockChecks.some((s) => s.id === check.id)) {
      return db.stockChecks.find((s) => s.id === check.id)!;
    }
    db.stockChecks.push(check);
    save(db);
    return check;
  },

  async generateCards(date: string): Promise<ActionCard[]> {
    await wait();
    const db = load();
    const cards: ActionCard[] = [];
    for (const product of db.products) {
      const stock = db.stockChecks.find((s) => s.productId === product.id && s.date === date);
      if (!stock) continue;
      const history = baselineEngine.salesHistory(db, product.id).filter((s) => daysBetween(s.date, date) <= 28);
      cards.push(baselineEngine.generateCard(product, stock, history, date));
    }
    const ids = new Set(cards.map((c) => c.id));
    db.cards = [...db.cards.filter((c) => !ids.has(c.id)), ...cards];
    save(db);
    return cards;
  },

  async postDecision(decision: Decision): Promise<Decision> {
    await wait();
    const db = load();
    if (!db.decisions.some((d) => d.id === decision.id)) db.decisions.push(decision);
    save(db);
    return decision;
  },

  async postOutcome(outcome: Outcome): Promise<Outcome> {
    await wait();
    const db = load();
    const existing = db.outcomes.find((o) => o.id === outcome.id);
    if (existing) return existing;
    const card = db.cards.find((c) => c.id === outcome.cardId);
    const scored = {
      ...outcome,
      rating: scoreOutcome(outcome.soldOut, outcome.unitsWasted, card?.expectedWasteIfNothing ?? null),
    };
    db.outcomes.push(scored);
    save(db);
    return scored;
  },

  async getMetrics(from: string, to: string): Promise<Metrics> {
    await wait();
    return computeMetrics(load(), from, to);
  },

  async getSnapshot(): Promise<ShopSnapshot> {
    await wait();
    return load();
  },

  reset(): void {
    storage.remove(DB_KEY);
  },
};
