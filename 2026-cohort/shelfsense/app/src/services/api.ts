/**
 * ALL data access for ShelfSense goes through this file.
 *
 * Switch modes with API_MODE below:
 *   'mock' (default) — answers from the in-app mock server with 28 days of seeded data.
 *   'live'           — calls the FastAPI backend at EXPO_PUBLIC_API_BASE_URL.
 *
 * No API keys or secrets live in the app. Every live request carries the signed-in
 * session token as `Authorization: Bearer <token>`.
 */
import Constants from 'expo-constants';
import * as Device from 'expo-device';
import { Platform } from 'react-native';

import { mockServer } from '@/data/mock/mock-server';
import type {
  ActionCard,
  CardAction,
  Decision,
  DecisionKind,
  Metrics,
  Outcome,
  Product,
  ShopSnapshot,
  StockCheck,
} from '@/types/models';

export type ApiMode = 'mock' | 'live';

/** The one switch between demo data and the real backend. */
export const API_MODE: ApiMode = process.env.EXPO_PUBLIC_API_MODE === 'live' ? 'live' : 'mock';

function resolveApiBaseUrl(): string {
  const rawUrl = (process.env.EXPO_PUBLIC_API_BASE_URL ?? '').replace(/\/+$/, '');
  if (!rawUrl) return '';

  const isLocal = rawUrl.includes('localhost') || rawUrl.includes('127.0.0.1');
  if (!isLocal) return rawUrl;

  // Android emulator cannot reach the host via localhost; it must use 10.0.2.2
  if (Platform.OS === 'android' && !Device.isDevice) {
    return rawUrl.replace('localhost', '10.0.2.2').replace('127.0.0.1', '10.0.2.2');
  }

  // Physical devices cannot reach localhost; infer computer's LAN IP from Expo packager hostUri
  if (Device.isDevice && Constants.expoConfig?.hostUri) {
    const hostIp = Constants.expoConfig.hostUri.split(':')[0];
    if (hostIp && hostIp !== 'localhost' && hostIp !== '127.0.0.1') {
      return rawUrl.replace('localhost', hostIp).replace('127.0.0.1', hostIp);
    }
  }

  return rawUrl;
}

export const API_BASE_URL = resolveApiBaseUrl();

const TIMEOUT_MS = 12_000;

export class ApiError extends Error {
  constructor(
    message: string,
    readonly status?: number,
  ) {
    super(message);
    this.name = 'ApiError';
  }
}

let getToken: () => string | null = () => null;

/** The session store registers how to read the current token. */
export function setTokenProvider(provider: () => string | null): void {
  getToken = provider;
}

export function isMockMode(): boolean {
  return API_MODE === 'mock';
}

async function request<T>(method: 'GET' | 'POST' | 'PUT', path: string, body?: unknown): Promise<T> {
  if (!API_BASE_URL) throw new ApiError('No server address set. Add EXPO_PUBLIC_API_BASE_URL.');
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), TIMEOUT_MS);
  const token = getToken();
  try {
    const res = await fetch(`${API_BASE_URL}${path}`, {
      method,
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: body === undefined ? undefined : JSON.stringify(body),
      signal: controller.signal,
    });
    if (res.status === 401) throw new ApiError('Your session ended. Sign in again.', 401);
    if (!res.ok) throw new ApiError(`The server said no (${res.status}). Try again in a moment.`, res.status);
    if (res.status === 204) return undefined as T;
    return (await res.json()) as T;
  } catch (e) {
    if (e instanceof ApiError) throw e;
    throw new ApiError("Can't reach the server. Check your internet and try again.");
  } finally {
    clearTimeout(timer);
  }
}

export interface StockCheckInput {
  requestId: string;
  productId: string;
  units: number;
  expiryDate: string;
  date: string;
  labelReadBy: StockCheck['labelReadBy'];
}

export interface DecisionInput {
  requestId: string;
  cardId: string;
  decision: DecisionKind;
  editedQuantity?: number;
  editedAction?: CardAction;
}

export interface OutcomeInput {
  requestId: string;
  cardId: string;
  soldOut: boolean;
  unitsSold: number;
  unitsWasted: number;
}

function newID(prefix: string): string {
  return `${prefix}-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 7)}`;
}

export const api = {
  loginGoogle(idToken: string): Promise<{ token: string; expiresAt: string; user: { email: string; shopId: string; shopName: string } }> {
    return request('POST', '/auth/google', { idToken });
  },

  loginLocal(email: string): Promise<{ token: string; expiresAt: string; user: { email: string; shopId: string; shopName: string } }> {
    return request('POST', '/auth/local', { email });
  },

  registerLocal(email: string, shopName: string): Promise<{ token: string; expiresAt: string; user: { email: string; shopId: string; shopName: string } }> {
    return request('POST', '/auth/local/register', { email, shopName });
  },

  loginDemo(): Promise<{ token: string; expiresAt: string; user: { email: string; shopId: string; shopName: string } }> {
    if (isMockMode()) {
      return Promise.resolve({
        token: 'demo-session-token',
        expiresAt: new Date(Date.now() + 30 * 86400 * 1000).toISOString(),
        user: {
          email: 'demo@shelfsense.app',
          shopId: 'shop-demo',
          shopName: 'ShelfSense Demo Shop',
        },
      });
    }
    return request('POST', '/auth/demo');
  },

  logout(tokenOverride?: string): Promise<void> {
    if (isMockMode()) return Promise.resolve();
    if (tokenOverride) {
      const previous = getToken;
      getToken = () => tokenOverride;
      return request<void>('POST', '/auth/logout').finally(() => {
        getToken = previous;
      });
    }
    return request<void>('POST', '/auth/logout');
  },

  getProducts(): Promise<Product[]> {
    if (isMockMode()) return mockServer.getProducts();
    return request<Product[]>('GET', '/products');
  },

  /** Settings → price per unit. Live backend: PUT /products/:id (not in the core contract; optional). */
  updateProduct(product: Product): Promise<Product> {
    if (isMockMode()) return mockServer.updateProduct(product);
    return request<Product>('PUT', `/products/${product.id}`, product);
  },

  async postStockCheck(input: StockCheckInput): Promise<StockCheck> {
    if (isMockMode()) return mockServer.postStockCheck(input);
    const saved = await request<Partial<StockCheck> | undefined>('POST', '/stock-checks', {
      requestId: input.requestId,
      productId: input.productId,
      units: input.units,
      expiryDate: input.expiryDate,
      date: input.date,
    });
    return { id: newID('sc'), checkedAt: new Date().toISOString(), ...input, ...saved };
  },

  generateCards(date: string): Promise<ActionCard[]> {
    // Mock mode: the on-device rule-based baselineEngine. Live mode: only the server writes cards.
    if (isMockMode()) return mockServer.generateCards(date);
    return request<ActionCard[]>('POST', '/cards/generate', { date });
  },

  async postDecision(input: DecisionInput, local: Decision): Promise<Decision> {
    if (isMockMode()) return mockServer.postDecision(local);
    const saved = await request<Partial<Decision> | undefined>('POST', '/decisions', input);
    return { ...local, ...saved };
  },

  async postOutcome(input: OutcomeInput, local: Outcome): Promise<Outcome> {
    if (isMockMode()) return mockServer.postOutcome(local);
    const saved = await request<Partial<Outcome> | undefined>('POST', '/outcomes', input);
    return { ...local, ...saved };
  },

  getMetrics(from: string, to: string): Promise<Metrics> {
    if (isMockMode()) return mockServer.getMetrics(from, to);
    return request<Metrics>('GET', `/metrics?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`);
  },

  /**
   * Full history for the History screen. The live contract has no history endpoint, so in
   * live mode the app's own saved copy of what it sent and received is the history.
   */
  async getSnapshot(): Promise<ShopSnapshot | null> {
    if (isMockMode()) return mockServer.getSnapshot();
    return request<ShopSnapshot>('GET', '/snapshot');
  },

  /** Demo only: throw away the mock database and re-seed it. */
  resetDemoData(): void {
    if (isMockMode()) mockServer.reset();
  },
};

export { newID };
