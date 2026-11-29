import type { DecisionInput, OutcomeInput, StockCheckInput } from '@/services/api';
import type { ActionCard, CardAction, Decision, LabelReadBy, Metrics, Outcome, Product, ShopSnapshot } from '@/types/models';

export interface Account {
  shopName: string;
  email?: string;
  shopId?: string;
  pinHash?: string;
}

export interface StockDraftItem {
  units: number;
  expiryDate: string;
  touched: boolean;
  labelReadBy: LabelReadBy;
}

export interface StockDraft {
  date: string;
  items: Record<string, StockDraftItem>;
}

/** Writes that could not reach the server yet; sent again on the next retry. */
/**
 * A durable client mutation. The request id is also used by the API as the
 * idempotency key, so replaying an item after a network interruption is safe.
 */
export type OutboxMeta = {
  queuedAt: string;
  attempts: number;
  lastError?: string;
};

export type OutboxItem =
  | ({ kind: 'stock'; input: StockCheckInput } & OutboxMeta)
  | ({ kind: 'decision'; input: DecisionInput; local: Decision } & OutboxMeta)
  | ({ kind: 'outcome'; input: OutcomeInput; local: Outcome } & OutboxMeta);

export interface CardEdit {
  action: CardAction;
  quantity?: number;
  discountPct?: number;
}

export interface ShopState extends ShopSnapshot {
  account: Account | null;
  token: string | null;
  authExpiresAt: string | null;
  authReady: boolean;
  currency: string;
  stockDraft: StockDraft | null;
  outbox: OutboxItem[];
  metrics: Record<string, Metrics>;
  lastSyncedAt: string | null;
  /** Device connectivity is informative only; server writes are still retried safely. */
  isOnline: boolean;
  /** Ids of cards whose deck celebration already played. */
  celebratedDates: string[];

  loading: boolean;
  busy: boolean;
  error: string | null;

  createAccount: (shopName: string, pin: string) => Promise<void>;
  signIn: (pin: string) => Promise<boolean>;
  signInGoogle: (idToken: string) => Promise<boolean>;
  signInLocal: (email: string) => Promise<boolean>;
  registerLocal: (email: string, shopName: string) => Promise<boolean>;
  signInDemo: () => Promise<boolean>;
  restoreSession: () => Promise<void>;
  signOut: () => Promise<void>;
  bootstrap: () => Promise<void>;
  setOnline: (isOnline: boolean) => void;
  retrySync: () => Promise<void>;
  clearError: () => void;

  ensureDraft: () => void;
  updateDraft: (productId: string, patch: Partial<StockDraftItem>) => void;
  submitStockCheck: () => Promise<boolean>;
  regenerateCards: () => Promise<void>;

  decide: (card: ActionCard, kind: Decision['decision'], edit?: CardEdit) => Promise<void>;
  rate: (cardId: string, soldOut: boolean, unitsSold: number, unitsWasted: number) => Promise<void>;
  markCelebrated: (date: string) => void;

  loadMetrics: (from: string, to: string) => Promise<void>;

  setShopName: (name: string) => void;
  setCurrency: (currency: string) => void;
  updateProduct: (product: Product) => Promise<void>;
  resetDemo: () => Promise<void>;
}
