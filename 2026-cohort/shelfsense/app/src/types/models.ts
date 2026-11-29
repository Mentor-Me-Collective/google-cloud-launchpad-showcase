/** Core data model shared by the app, the mock server and the live REST API. */

export type ProductKey = 'bread' | 'tomatoes' | 'milk' | 'yoghurt' | 'eggs';

export interface Product {
  id: string;
  name: string;
  /** Singular shelf unit, e.g. "loaf", "kg", "carton". */
  unit: string;
  /** Plural of unit for display. */
  unitPlural: string;
  /** Pack description shown under the name, e.g. "1 L carton". */
  pack: string;
  /** Cost to the shop per unit, in the shop currency. */
  unitCost: number;
  shelfLifeDays: number;
  /** Weight of one unit in kg, used for "kg of food saved". */
  unitWeightKg: number;
  /** Which illustrated tile to show. */
  image: ProductKey;
}

export type LabelReadBy = 'manual' | 'ai';

export interface StockCheck {
  id: string;
  productId: string;
  /** Local date, YYYY-MM-DD. */
  date: string;
  units: number;
  /** Local date, YYYY-MM-DD. */
  expiryDate: string;
  labelReadBy: LabelReadBy;
  checkedAt: string;
}

export type CardAction = 'ORDER' | 'HOLD' | 'DISCOUNT' | 'MOVE_TO_FRONT';
export type Confidence = 'High' | 'Medium' | 'Low';

export interface ActionCard {
  id: string;
  productId: string;
  date: string;
  action: CardAction;
  quantity?: number;
  discountPct?: number;
  reason: string;
  reasonSource?: 'nvidia' | 'template';
  confidence: Confidence;
  expectedWasteIfNothing: number;
  forecast: number;
  unitsOnHand: number;
  daysToExpiry: number;
}

export type DecisionKind = 'approve' | 'edit' | 'reject';

export interface Decision {
  id: string;
  cardId: string;
  decision: DecisionKind;
  editedQuantity?: number;
  editedAction?: CardAction;
  revision?: number;
  originalCard?: Record<string, unknown>;
  finalCard?: Record<string, unknown>;
  decidedAt: string;
}

export type Rating = 'right' | 'too_much' | 'too_little' | 'mixed' | 'unscored';

export interface Outcome {
  id: string;
  cardId: string;
  soldOut: boolean;
  rating: Rating;
  unitsSold: number;
  unitsWasted: number;
  recordedAt: string;
}

export interface DailyMetric {
  date: string;
  unitsWasted: number;
  baselineUnitsWasted: number;
  kgSaved: number;
  moneySaved: number;
  stockouts: number;
  /** Share of rated cards marked "Right" that day, 0–100, or null when none were rated. */
  accuracyPct: number | null;
}

export interface Metrics {
  from: string;
  to: string;
  days: DailyMetric[];
  totals: {
    unitsWasted: number;
    baselineUnitsWasted: number;
    stockouts: number;
    moneySaved: number;
    kgSaved: number;
    accuracyPct: number | null;
  };
  /** kg saved per product over the range. */
  byProduct: { productId: string; kgSaved: number; unitsSaved: number }[];
}

/** Everything the app keeps on the device. In mock mode the mock server also returns it. */
export interface ShopSnapshot {
  products: Product[];
  stockChecks: StockCheck[];
  cards: ActionCard[];
  decisions: Decision[];
  outcomes: Outcome[];
}
