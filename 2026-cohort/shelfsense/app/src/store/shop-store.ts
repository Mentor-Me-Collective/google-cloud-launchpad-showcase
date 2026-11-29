import * as Crypto from 'expo-crypto';
import * as Network from 'expo-network';
import { create } from 'zustand';
import { createJSONStorage, persist } from 'zustand/middleware';

import { addDays, daysBetween, todayKey } from '@/lib/dates';
import { clearAuthSession, readAuthSession, writeAuthSession } from '@/lib/auth-session';
import { zustandStorage } from '@/lib/storage';
import { API_MODE, ApiError, api, isMockMode, newID, setTokenProvider } from '@/services/api';
import type { Decision, Outcome, StockCheck } from '@/types/models';
import type { OutboxItem, ShopState, StockDraftItem } from '@/types/store';
import { validateExpiry, validateShopName, validateUnits } from '@/utils/validation';

function message(e: unknown): string {
  if (e instanceof ApiError) return e.message;
  return 'Something went wrong. Try again.';
}

async function hashPin(pin: string): Promise<string> {
  return Crypto.digestStringAsync(Crypto.CryptoDigestAlgorithm.SHA256, `shelfsense:${pin}`);
}

const EMPTY = { products: [], stockChecks: [], cards: [], decisions: [], outcomes: [] };

/** Adds retry metadata while accepting outbox rows persisted by earlier app versions. */
function normalizeOutbox(items: OutboxItem[]): OutboxItem[] {
  return items.map((item) => ({
    ...item,
    queuedAt: item.queuedAt ?? new Date().toISOString(),
    attempts: item.attempts ?? 0,
  }));
}

type QueueableOutboxItem =
  | Omit<Extract<OutboxItem, { kind: 'stock' }>, 'queuedAt' | 'attempts'>
  | Omit<Extract<OutboxItem, { kind: 'decision' }>, 'queuedAt' | 'attempts'>
  | Omit<Extract<OutboxItem, { kind: 'outcome' }>, 'queuedAt' | 'attempts'>;

function queueItem(items: OutboxItem[], item: QueueableOutboxItem, error?: string): OutboxItem[] {
  const requestId = item.input.requestId;
  // A tap or retry must never create two queued writes for the same mutation.
  if (items.some((queued) => queued.input.requestId === requestId)) return items;
  return [...items, { ...item, queuedAt: new Date().toISOString(), attempts: 0, ...(error ? { lastError: error } : {}) } as OutboxItem];
}

export const useShopStore = create<ShopState>()(
  persist(
    (set, get) => ({
      ...EMPTY,
      account: null,
      token: null,
      authExpiresAt: null,
      authReady: false,
      currency: '₦',
      stockDraft: null,
      outbox: [],
      metrics: {},
      lastSyncedAt: null,
      isOnline: true,
      celebratedDates: [],
      loading: false,
      busy: false,
      error: null,

      async createAccount(shopName, pin) {
        const pinHash = await hashPin(pin);
        set({ account: { shopName: shopName.trim(), pinHash }, token: Crypto.randomUUID(), authReady: true });
      },

      async signIn(pin) {
        const account = get().account;
        if (!account) return false;
        const ok = (await hashPin(pin)) === account.pinHash;
        if (ok) set({ token: Crypto.randomUUID(), authReady: true });
        return ok;
      },

      async signInGoogle(idToken) {
        try {
          const result = await api.loginGoogle(idToken);
          const session = {
            token: result.token,
            expiresAt: result.expiresAt,
            user: result.user,
          };
          await writeAuthSession(session);
          set({
            account: { email: result.user.email, shopId: result.user.shopId, shopName: result.user.shopName },
            token: result.token,
            authExpiresAt: result.expiresAt,
            authReady: true,
            error: null,
          });
          return true;
        } catch (e) {
          set({ error: message(e), authReady: true });
          return false;
        }
      },

      async signInLocal(email) {
        try {
          const result = await api.loginLocal(email);
          await writeAuthSession({ token: result.token, expiresAt: result.expiresAt, user: result.user });
          set({ account: { email: result.user.email, shopId: result.user.shopId, shopName: result.user.shopName }, token: result.token, authExpiresAt: result.expiresAt, authReady: true, error: null });
          return true;
        } catch (e) {
          set({ error: message(e), authReady: true });
          return false;
        }
      },

      async registerLocal(email, shopName) {
        try {
          const result = await api.registerLocal(email, shopName);
          await writeAuthSession({ token: result.token, expiresAt: result.expiresAt, user: result.user });
          set({ account: { email: result.user.email, shopId: result.user.shopId, shopName: result.user.shopName }, token: result.token, authExpiresAt: result.expiresAt, authReady: true, error: null });
          return true;
        } catch (e) {
          set({ error: message(e), authReady: true });
          return false;
        }
      },

      async signInDemo() {
        try {
          if (isMockMode()) {
            const pinHash = await hashPin('1234');
            set({
              account: { shopName: 'ShelfSense Demo Shop', pinHash },
              token: Crypto.randomUUID(),
              authReady: true,
              error: null,
            });
            return true;
          }
          const result = await api.loginDemo();
          await writeAuthSession({ token: result.token, expiresAt: result.expiresAt, user: result.user });
          set({
            account: { email: result.user.email, shopId: result.user.shopId, shopName: result.user.shopName },
            token: result.token,
            authExpiresAt: result.expiresAt,
            authReady: true,
            error: null,
          });
          return true;
        } catch (e) {
          set({ error: message(e), authReady: true });
          return false;
        }
      },

      async restoreSession() {
        if (isMockMode()) {
          set({ authReady: true });
          return;
        }
        try {
          const session = await readAuthSession();
          if (!session || !Number.isFinite(Date.parse(session.expiresAt)) || Date.parse(session.expiresAt) <= Date.now()) {
            await clearAuthSession();
            set({ account: null, token: null, authExpiresAt: null, authReady: true });
            return;
          }
          set({
            account: {
              email: session.user.email,
              shopId: session.user.shopId,
              shopName: session.user.shopName,
            },
            token: session.token,
            authExpiresAt: session.expiresAt,
            authReady: true,
          });
        } catch (e) {
          set({ authReady: true, error: message(e) });
        }
      },

      async signOut() {
        const sessionToken = get().token;
        // Clear the authenticated shell first. A slow or unavailable backend
        // must never leave the user looking signed in on this device.
        try {
          await clearAuthSession();
        } catch {
          // Continue with the in-memory logout below.
        }
        set({
          ...EMPTY,
          token: null,
          authExpiresAt: null,
          account: null,
          stockDraft: null,
          outbox: [],
          metrics: {},
          lastSyncedAt: null,
          celebratedDates: [],
        });
        try {
          if (!isMockMode() && sessionToken) await api.logout(sessionToken);
        } catch (e) {
          // Local logout is complete even if server revocation cannot be reached.
          if (!(e instanceof ApiError) || !e.status) return;
        }
      },

      clearError() {
        set({ error: null });
      },

      setOnline(isOnline) {
        set({ isOnline });
      },

      async retrySync() {
        await get().bootstrap();
      },

      async bootstrap() {
        if (get().loading) return;
        set({ loading: true, error: null });
        try {
          const network = await Network.getNetworkStateAsync();
          const online = network.isConnected !== false && network.isInternetReachable !== false;
          set({ isOnline: online });
          if (!online) {
            set({
              loading: false,
              error: get().outbox.length ? `${get().outbox.length} saved changes are waiting for a connection.` : null,
            });
            return;
          }
          // Send anything saved while offline before reading fresh data.
          const pending = normalizeOutbox([...get().outbox]);
          const failed: typeof pending = [];
          for (const item of pending) {
            try {
              if (item.kind === 'stock') {
                const saved = await api.postStockCheck(item.input);
                set((s) => ({
                  stockChecks: [...s.stockChecks.filter((check) =>
                    !(check.productId === item.input.productId && check.date === item.input.date),
                  ), saved],
                }));
              }
              if (item.kind === 'decision') {
                const saved = await api.postDecision(item.input, item.local);
                set((s) => ({
                  decisions: s.decisions.map((decision) =>
                    decision.id === item.local.id ? saved : decision,
                  ),
                }));
              }
              if (item.kind === 'outcome') {
                const saved = await api.postOutcome(item.input, item.local);
                set((s) => ({
                  outcomes: s.outcomes.map((outcome) => (outcome.id === item.local.id ? saved : outcome)),
                }));
              }
            } catch (e) {
              if (e instanceof ApiError && e.status === 401) {
                await clearAuthSession();
                set({ token: null, authExpiresAt: null, account: null, outbox: pending, loading: false, error: message(e) });
                return;
              }
              failed.push({ ...item, attempts: item.attempts + 1, lastError: message(e) });
            }
          }
          set({ outbox: failed, isOnline: true });

          const products = await api.getProducts();
          let snapshot = await api.getSnapshot();
          const today = todayKey();
          const currentStocks = snapshot?.stockChecks ?? get().stockChecks;
          const currentCards = snapshot?.cards ?? get().cards;
          if (currentStocks.some((check) => check.date === today) && !currentCards.some((card) => card.date === today)) {
            await api.generateCards(today);
            snapshot = await api.getSnapshot();
          }
          const current = get();
          const mergeById = <T extends { id: string }>(remote: T[] | undefined, local: T[]): T[] => {
            const rows = remote ?? [];
            const ids = new Set(rows.map((item) => item.id));
            return [...rows, ...local.filter((item) => !ids.has(item.id))];
          };
          set({
            products,
            ...(snapshot
              ? {
                  stockChecks: mergeById(snapshot.stockChecks, current.stockChecks),
                  cards: mergeById(snapshot.cards, current.cards),
                  decisions: mergeById(snapshot.decisions, current.decisions),
                  outcomes: mergeById(snapshot.outcomes, current.outcomes),
                }
              : {}),
            lastSyncedAt: new Date().toISOString(),
            loading: false,
            error: failed.length > 0 ? `${failed.length} saved changes are still waiting to send.` : null,
          });
        } catch (e) {
          if (e instanceof ApiError && e.status === 401) {
            await clearAuthSession();
            set({ token: null, authExpiresAt: null, account: null, loading: false, error: message(e) });
          } else {
            set({ loading: false, error: message(e) });
          }
        }
      },

      ensureDraft() {
        const today = todayKey();
        const { stockDraft, products, stockChecks } = get();
        if (stockDraft?.date === today && products.every((p) => stockDraft.items[p.id])) return;
        const items: Record<string, StockDraftItem> = { ...(stockDraft?.date === today ? stockDraft.items : {}) };
        for (const p of products) {
          if (items[p.id]) continue;
          const todays = stockChecks.find((s) => s.productId === p.id && s.date === today);
          const latest = todays ?? [...stockChecks].filter((s) => s.productId === p.id).sort((a, b) => (a.date < b.date ? 1 : -1))[0];
          const expiry = latest && daysBetween(today, latest.expiryDate) >= 0 ? latest.expiryDate : addDays(today, Math.max(1, p.shelfLifeDays - 1));
          items[p.id] = {
            units: latest?.units ?? 0,
            expiryDate: expiry,
            touched: Boolean(todays),
            labelReadBy: 'manual',
          };
        }
        set({ stockDraft: { date: today, items } });
      },

      updateDraft(productId, patch) {
        const draft = get().stockDraft;
        if (!draft) return;
        const current = draft.items[productId];
        if (!current) return;
        set({ stockDraft: { ...draft, items: { ...draft.items, [productId]: { ...current, ...patch, touched: true } } } });
      },

      async submitStockCheck() {
        const { stockDraft, products } = get();
        if (!stockDraft) return false;
        const today = todayKey();
        for (const p of products) {
          const item = stockDraft.items[p.id];
          if (!item) continue;
          const problem = validateUnits(item.units) ?? validateExpiry(item.expiryDate, today);
          if (problem) {
            set({ error: `${p.name}: ${problem}` });
            return false;
          }
        }
        set({ busy: true, error: null });
        try {
          const network = await Network.getNetworkStateAsync();
          const offline = network.isConnected === false || network.isInternetReachable === false;
          set({ isOnline: !offline });
          const saved: StockCheck[] = [];
          for (const p of products) {
            const item = stockDraft.items[p.id];
            if (!item) continue;
            const input = {
              requestId: newID('stock'),
              productId: p.id,
              units: item.units,
              expiryDate: item.expiryDate,
              date: today,
              labelReadBy: item.labelReadBy,
            };
            const local: StockCheck = {
              id: input.requestId,
              checkedAt: new Date().toISOString(),
              ...input,
            };
            if (offline) {
              saved.push(local);
              set((s) => ({ outbox: queueItem(s.outbox, { kind: 'stock', input }) }));
              continue;
            }
            try {
              saved.push(await api.postStockCheck(input));
            } catch (e) {
              if (e instanceof ApiError && e.status && e.status !== 401) throw e;
              if (e instanceof ApiError && e.status === 401) {
                await clearAuthSession();
                set({ account: null, token: null, authExpiresAt: null });
              }
              saved.push(local);
              set((s) => ({ outbox: queueItem(s.outbox, { kind: 'stock', input }, message(e)) }));
            }
          }
          set((s) => {
            const keys = new Set(saved.map((check) => `${check.productId}|${check.date}`));
            return {
              stockChecks: [...s.stockChecks.filter((check) => !keys.has(`${check.productId}|${check.date}`)), ...saved],
            };
          });
          const pending = get().outbox.some((item) => item.kind === 'stock' && item.input.date === today);
          if (pending) {
            set({ busy: false, error: 'Stock check saved on this device. Recommendations will be available after it syncs.' });
            return false;
          }
          const cards = await api.generateCards(today);
          const cardIDs = new Set(cards.map((c) => c.id));
          set((s) => ({
            cards: [...s.cards.filter((c) => !cardIDs.has(c.id)), ...cards],
            // A fresh stock check replaces today's undecided cards, so drop decisions on replaced ones.
            decisions: s.decisions.filter((d) => !cardIDs.has(d.cardId)),
            busy: false,
            lastSyncedAt: new Date().toISOString(),
          }));
          return true;
        } catch (e) {
          if (e instanceof ApiError && e.status === 401) {
            await clearAuthSession();
            set({ account: null, token: null, authExpiresAt: null });
          }
          set({ busy: false, error: message(e) });
          return false;
        }
      },

      async regenerateCards() {
        set({ busy: true, error: null });
        try {
          const cards = await api.generateCards(todayKey());
          const cardIDs = new Set(cards.map((c) => c.id));
          set((s) => ({ cards: [...s.cards.filter((c) => !cardIDs.has(c.id)), ...cards], busy: false }));
        } catch (e) {
          set({ busy: false, error: message(e) });
        }
      },

      async decide(card, kind, edit) {
        const local: Decision = { id: newID('d'), cardId: card.id, decision: kind, decidedAt: new Date().toISOString() };
        if (kind === 'edit' && edit) {
          local.editedAction = edit.action;
          // For a discount the edited number is the % off; for an order it is units.
          local.editedQuantity = edit.action === 'DISCOUNT' ? edit.discountPct : edit.quantity;
        }
        const input = {
          requestId: local.id,
          cardId: card.id,
          decision: kind,
          editedQuantity: local.editedQuantity,
          editedAction: local.editedAction,
        };
        // Saved on the phone first, so a weak signal never loses a decision.
        set((s) => ({ decisions: [...s.decisions, local] }));
        try {
          const saved = await api.postDecision(input, local);
          set((s) => ({ decisions: s.decisions.map((d) => (d.id === local.id ? saved : d)) }));
        } catch (e) {
          if (e instanceof ApiError && e.status) {
            if (e.status === 401) {
              await clearAuthSession();
              set((s) => ({
                account: null,
                token: null,
                authExpiresAt: null,
                outbox: queueItem(s.outbox, { kind: 'decision', input, local }, message(e)),
                error: 'Your session expired. This decision is saved locally and will sync after you sign in again.',
              }));
              return;
            }
            set((s) => ({ decisions: s.decisions.filter((decision) => decision.id !== local.id), error: message(e) }));
            return;
          }
          set((s) => ({
            outbox: queueItem(s.outbox, { kind: 'decision', input, local }, message(e)),
            error: 'Decision saved on this device. Waiting to sync.',
          }));
        }
      },

      async rate(cardId, soldOut, unitsSold, unitsWasted) {
        const local: Outcome = { id: newID('o'), cardId, soldOut, rating: 'unscored', unitsSold, unitsWasted, recordedAt: new Date().toISOString() };
        const input = { requestId: local.id, cardId, soldOut, unitsSold, unitsWasted };
        set((s) => ({ outcomes: [...s.outcomes, local], metrics: {} }));
        try {
          const saved = await api.postOutcome(input, local);
          set((s) => ({ outcomes: s.outcomes.map((o) => (o.id === local.id ? saved : o)) }));
        } catch (e) {
          if (e instanceof ApiError && e.status) {
            if (e.status === 401) {
              await clearAuthSession();
              set((s) => ({
                account: null,
                token: null,
                authExpiresAt: null,
                outbox: queueItem(s.outbox, { kind: 'outcome', input, local }, message(e)),
                error: 'Your session expired. This outcome is saved locally and will sync after you sign in again.',
              }));
              return;
            }
            set((s) => ({ outcomes: s.outcomes.filter((outcome) => outcome.id !== local.id), error: message(e) }));
            return;
          }
          set((s) => ({
            outbox: queueItem(s.outbox, { kind: 'outcome', input, local }, message(e)),
            error: 'Outcome saved on this device. Waiting to sync.',
          }));
        }
      },

      markCelebrated(date) {
        set((s) => ({ celebratedDates: [...s.celebratedDates, date] }));
      },

      async loadMetrics(from, to) {
        try {
          const m = await api.getMetrics(from, to);
          set((s) => ({ metrics: { ...s.metrics, [`${from}_${to}`]: m }, error: null }));
        } catch (e) {
          set({ error: message(e) });
        }
      },

      setShopName(name) {
        const account = get().account;
        if (!account || validateShopName(name)) return;
        set({ account: { ...account, shopName: name.trim() } });
      },

      setCurrency(currency) {
        set({ currency, metrics: {} });
      },

      async updateProduct(product) {
        set((s) => ({ products: s.products.map((p) => (p.id === product.id ? product : p)), metrics: {} }));
        try {
          await api.updateProduct(product);
        } catch (e) {
          set({ error: message(e) });
        }
      },

      async resetDemo() {
        api.resetDemoData();
        set({ ...EMPTY, stockDraft: null, outbox: [], metrics: {}, celebratedDates: [] });
        await get().bootstrap();
      },
    }),
    {
      name: `shelfsense-shop-${API_MODE}`,
      storage: createJSONStorage(() => zustandStorage),
      partialize: (state) => ({
        ...state,
        token: isMockMode() ? state.token : null,
        authExpiresAt: null,
        authReady: false,
        loading: false,
        busy: false,
        error: null,
      }),
    },
  ),
);

setTokenProvider(() => useShopStore.getState().token);
