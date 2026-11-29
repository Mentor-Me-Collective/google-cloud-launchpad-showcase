import { router } from 'expo-router';
import { useEffect, useRef, useState } from 'react';
import { ActivityIndicator, Platform, ScrollView, Text, View } from 'react-native';
import { Gesture, GestureDetector } from 'react-native-gesture-handler';
import Animated, { useAnimatedStyle, useSharedValue, withDelay, withTiming } from 'react-native-reanimated';
import { Presets } from 'react-native-pulsar';

import { ActionCardView } from '@/components/action-card-view';
import { Icon } from '@/components/icon';
import { ListRow } from '@/components/list-row';
import { DemoBadge } from '@/components/hero-band';
import { ProductTile } from '@/components/product-tile';
import { Pressable, pressHaptic } from '@/components/pressable';
import { Segmented } from '@/components/segmented';
import { ErrorBanner } from '@/components/status-banner';
import { Stepper } from '@/components/stepper';
import { Palette } from '@/constants/theme';
import { daysBetween, formatDay, todayKey } from '@/lib/dates';
import { formatMoney } from '@/lib/format';
import { durations, easings, fadeIn, timing } from '@/lib/motion';
import { actionTitle } from '@/store/activity';
import { cardsOn, decisionFor, effectiveAction, latestStock, pendingCards } from '@/store/selectors';
import { useShopStore } from '@/store/shop-store';
import type { ActionCard, CardAction, Product } from '@/types/models';
import type { CardEdit, ShopState } from '@/types/store';

const SWIPE_DISTANCE = 110;
const ACTIONS: CardAction[] = ['ORDER', 'HOLD', 'DISCOUNT', 'MOVE_TO_FRONT'];
const ACTION_LABELS = ['Order', 'Hold', 'Discount', 'To front'];

/** Money the shop keeps by acting on today's cards: units that would have been wasted × cost. */
function expectedSaved(s: ShopState, today: string): number {
  return cardsOn(s.cards, today).reduce((sum, c) => {
    const d = decisionFor(s.decisions, c.id);
    const p = s.products.find((x) => x.id === c.productId);
    if (!d || !p || d.decision === 'reject') return sum;
    return sum + c.expectedWasteIfNothing * p.unitCost;
  }, 0);
}

function EditPanel({ card, product, onCancel, onSave }: { card: ActionCard; product: Product; onCancel: () => void; onSave: (e: CardEdit) => void }) {
  const [action, setAction] = useState<CardAction>(card.action);
  const [quantity, setQuantity] = useState(card.quantity ?? Math.max(1, card.expectedWasteIfNothing));
  const [discount, setDiscount] = useState(card.discountPct ?? 20);

  return (
    <View className="gap-4 rounded-3xl border border-border bg-white px-4 py-4">
      <Text className="text-base font-bold text-foreground">Change this card</Text>
      <Segmented values={ACTIONS} labels={ACTION_LABELS} value={action} onChange={setAction} />
      {action === 'ORDER' ? (
        <View className="flex-row items-center justify-between">
          <Text className="text-md text-foreground">How many to order?</Text>
          <Stepper value={quantity} onChange={setQuantity} caption={product.unitPlural} />
        </View>
      ) : null}
      {action === 'DISCOUNT' ? (
        <View className="flex-row items-center justify-between">
          <Text className="text-md text-foreground">How much off?</Text>
          <Stepper value={discount} onChange={(v) => setDiscount(Math.max(5, v))} step={5} max={90} caption="% off" />
        </View>
      ) : null}
      <View className="flex-row gap-3">
        <Pressable onPress={onCancel} accessibilityLabel="Cancel change">
          <View className="h-12 items-center justify-center rounded-full bg-mint px-6">
            <Text className="text-md font-bold text-accent">Cancel</Text>
          </View>
        </Pressable>
        <View className="flex-1">
          <Pressable
            onPress={() => onSave({ action, quantity: action === 'ORDER' ? quantity : undefined, discountPct: action === 'DISCOUNT' ? discount : undefined })}
            accessibilityLabel="Save change">
            <View className="h-12 items-center justify-center rounded-full bg-accent">
              <Text className="text-md font-bold text-white">Save change</Text>
            </View>
          </Pressable>
        </View>
      </View>
    </View>
  );
}

function Celebration({ saved, currency, count }: { saved: number; currency: string; count: number }) {
  const scale = useSharedValue(0.6);
  const opacity = useSharedValue(0);
  useEffect(() => {
    Presets.System.notificationSuccess();
    opacity.set(withTiming(1, timing.enter));
    scale.set(withTiming(1, { duration: durations.gentle, easing: easings.enter }));
  }, [opacity, scale]);
  const style = useAnimatedStyle(() => ({ opacity: opacity.get(), transform: [{ scale: scale.get() }] }));

  return (
    <Animated.View style={style} className="items-center gap-4 rounded-3xl bg-hero px-6 py-8">
      <View className="size-20 items-center justify-center rounded-full bg-leaf">
        <Icon sf="checkmark" ion="checkmark" size={40} color={Palette.hero} />
      </View>
      <Text className="text-center text-3xl font-extrabold text-white">All done for today</Text>
      <Text className="text-center text-md text-white/90">
        {saved > 0
          ? `You decided ${count} cards. Acting on them can keep about ${formatMoney(saved, currency)} of food out of the bin.`
          : `You decided ${count} cards. Your shelves are set for today, with no waste expected.`}
      </Text>
      <Text className="text-center text-xs text-leaf">See you tomorrow for a quick check of how they went.</Text>
    </Animated.View>
  );
}

export function ActionCardsScreen() {
  const s = useShopStore();
  const today = todayKey();
  const [editing, setEditing] = useState(false);
  const [stampLabel, setStampLabel] = useState('APPROVED');
  const [celebrating, setCelebrating] = useState(false);
  const leaving = useRef(false);

  const x = useSharedValue(0);
  const stampOpacity = useSharedValue(0);
  const stampScale = useSharedValue(1.3);

  const pending = pendingCards(s, today);
  const todays = cardsOn(s.cards, today);
  const card = pending[0];
  const product = card ? s.products.find((p) => p.id === card.productId) : undefined;
  const next = pending[1];
  const nextProduct = next ? s.products.find((p) => p.id === next.productId) : undefined;

  const cardStyle = useAnimatedStyle(() => ({
    transform: [{ translateX: x.get() }, { rotate: `${x.get() / 22}deg` }],
  }));

  function reset() {
    x.set(0);
    stampOpacity.set(0);
    stampScale.set(1.3);
    leaving.current = false;
  }

  async function commit(target: ActionCard, kind: 'approve' | 'edit' | 'reject', edit?: CardEdit) {
    const wasLast = pending.length === 1;
    await s.decide(target, kind, edit);
    reset();
    setEditing(false);
    if (wasLast) {
      setCelebrating(true);
      s.markCelebrated(today);
    }
  }

  // The signature moment: a green seal presses onto the card, a success haptic, then it slides away.
  function approve(kind: 'approve' | 'edit' = 'approve', edit?: CardEdit) {
    if (!card || leaving.current) return;
    leaving.current = true;
    setStampLabel(kind === 'edit' ? 'CHANGED' : 'APPROVED');
    Presets.System.notificationSuccess();
    stampOpacity.set(withTiming(1, { duration: durations.fast, easing: easings.enter }));
    stampScale.set(withTiming(1, { duration: durations.base, easing: easings.enter }));
    x.set(withDelay(420, withTiming(520, { duration: durations.gentle, easing: easings.exit })));
    const target = card;
    setTimeout(() => void commit(target, kind, edit), 420 + durations.gentle);
  }

  function reject() {
    if (!card || leaving.current) return;
    leaving.current = true;
    pressHaptic();
    x.set(withTiming(-520, { duration: durations.gentle, easing: easings.exit }));
    const target = card;
    setTimeout(() => void commit(target, 'reject'), durations.gentle);
  }

  const pan = Gesture.Pan()
    .runOnJS(true)
    .enabled(!editing)
    .activeOffsetX([-12, 12])
    .onUpdate((e) => {
      if (!leaving.current) x.set(e.translationX);
    })
    .onEnd((e) => {
      if (e.translationX > SWIPE_DISTANCE) {
        x.set(withTiming(40, timing.move));
        approve();
        return;
      }
      if (e.translationX < -SWIPE_DISTANCE) {
        reject();
        return;
      }
      x.set(withTiming(0, timing.enter));
    });

  const decidedToday = todays.filter((c) => decisionFor(s.decisions, c.id));
  const header = (
    <View className="gap-3">
      <View className="flex-row items-center justify-between">
        <Pressable onPress={() => router.back()} accessibilityLabel="Back">
          <View className="size-11 items-center justify-center rounded-full bg-mint">
            <Icon sf="chevron.left" ion="arrow-back" size={18} color={Palette.hero} />
          </View>
        </Pressable>
        <DemoBadge onLight />
      </View>
      <View className="gap-1">
        <Text className="text-3xl font-bold text-foreground">Today’s cards</Text>
        <Text className="text-md text-muted">
          {formatDay(today)} • {todays.length === 0 ? 'none yet' : `${decidedToday.length} of ${todays.length} decided`}
        </Text>
      </View>
      {todays.length > 0 ? (
        <View className="flex-row gap-1.5">
          {todays.map((c) => (
            <View key={c.id} className={`h-1.5 flex-1 rounded-full ${decisionFor(s.decisions, c.id) ? 'bg-accent' : 'bg-mint-strong'}`} />
          ))}
        </View>
      ) : null}
    </View>
  );

  if (s.busy && todays.length === 0) {
    return (
      <View className="flex-1 items-center justify-center gap-3 bg-background">
        <ActivityIndicator color={Palette.hero} size="large" />
        <Text className="text-md text-muted">Making your cards…</Text>
      </View>
    );
  }

  if (todays.length === 0) {
    return (
      <View className="flex-1 gap-6 bg-background px-5 pt-safe-offset-2 pb-safe-offset-4">
        {header}
        {s.error ? <ErrorBanner message={s.error} onRetry={() => void s.regenerateCards()} /> : null}
        <View className="flex-1 items-center justify-center gap-3">
          <Icon sf="rectangle.stack" ion="albums-outline" size={44} color={Palette.muted} />
          <Text className="text-xl font-bold text-foreground">No cards yet today</Text>
          <Text className="text-center text-md text-muted">Count your shelf first. Your cards appear right after.</Text>
          <Pressable onPress={() => router.replace('/stock-check')} accessibilityLabel="Start stock check">
            <View className="h-12 items-center justify-center rounded-full bg-accent px-6">
              <Text className="text-md font-bold text-white">Start stock check</Text>
            </View>
          </Pressable>
        </View>
      </View>
    );
  }

  if (!card || !product) {
    return (
      <ScrollView className="flex-1 bg-background" contentContainerClassName="w-full self-center px-5 pt-safe-offset-2 pb-safe-offset-4 gap-6 lg:max-w-5xl lg:px-10 lg:py-8">
        {header}
        {celebrating ? (
          <Celebration saved={expectedSaved(s, today)} currency={s.currency} count={todays.length} />
        ) : (
          <View className="items-center gap-1 rounded-3xl bg-mint px-5 py-5">
            <Text className="text-xl font-bold text-foreground">All cards decided</Text>
            <Text className="text-center text-md text-muted">Come back tomorrow to say how they went.</Text>
          </View>
        )}
        <View className="gap-1">
          <Text className="text-lg font-bold text-foreground">Your decisions</Text>
          {todays.map((c) => {
            const p = s.products.find((x2) => x2.id === c.productId);
            const d = decisionFor(s.decisions, c.id);
            if (!p || !d) return null;
            const eff = effectiveAction(c, d);
            const word = d.decision === 'approve' ? 'Approved' : d.decision === 'edit' ? 'Changed' : 'Skipped';
            return (
              <ListRow
                key={c.id}
                title={actionTitle(eff.action, p, eff.quantity, eff.discountPct)}
                subtitle={word}
                left={<ProductTile image={p.image} size="sm" />}
              />
            );
          })}
        </View>
        <Pressable onPress={() => router.replace('/')} accessibilityLabel="Back to home">
          <View className="h-14 items-center justify-center rounded-full bg-accent">
            <Text className="text-base font-bold text-white">Back to home</Text>
          </View>
        </Pressable>
      </ScrollView>
    );
  }

  const stock = latestStock(s.stockChecks, product.id, today);
  const expiresToday = stock ? daysBetween(today, stock.expiryDate) <= 0 : false;
  const nextStock = nextProduct ? latestStock(s.stockChecks, nextProduct.id, today) : undefined;

  return (
    <ScrollView className="flex-1 bg-background" contentContainerClassName="w-full self-center px-5 pt-safe-offset-2 pb-safe-offset-4 gap-5 lg:max-w-5xl lg:px-10 lg:py-8">
      {header}
      {s.error ? <ErrorBanner message={s.error} onRetry={() => s.clearError()} /> : null}

      <View>
        {next && nextProduct ? (
          <View className="absolute inset-x-3 top-0 -bottom-3 overflow-hidden rounded-3xl opacity-60" pointerEvents="none">
            <ActionCardView
              card={next}
              product={nextProduct}
              expiresToday={nextStock ? daysBetween(today, nextStock.expiryDate) <= 0 : false}
            />
          </View>
        ) : null}
        {Platform.OS === 'web' ? (
          <Animated.View key={card.id} entering={fadeIn} style={cardStyle}>
            <ActionCardView card={card} product={product} expiresToday={expiresToday} stampLabel={stampLabel} stampOpacity={stampOpacity} stampScale={stampScale} />
          </Animated.View>
        ) : (
          <GestureDetector gesture={pan}>
            <Animated.View key={card.id} entering={fadeIn} style={cardStyle}>
              <ActionCardView card={card} product={product} expiresToday={expiresToday} stampLabel={stampLabel} stampOpacity={stampOpacity} stampScale={stampScale} />
            </Animated.View>
          </GestureDetector>
        )}
      </View>

      <Text className="text-center text-xs text-muted">{Platform.OS === 'web' ? 'Use Approve, Edit or Reject below' : 'Swipe right to approve, left to skip'}</Text>

      {editing ? (
        <EditPanel card={card} product={product} onCancel={() => setEditing(false)} onSave={(e) => approve('edit', e)} />
      ) : (
        <View className="flex-row items-center gap-3">
          <Pressable onPress={reject} accessibilityLabel="Reject">
            <View className="size-16 items-center justify-center rounded-full bg-pepper-soft">
              <Icon sf="xmark" ion="close" size={24} color={Palette.pepper} />
            </View>
          </Pressable>
          <Pressable onPress={() => setEditing(true)} accessibilityLabel="Edit">
            <View className="h-16 items-center justify-center rounded-full border border-border bg-white px-5">
              <Text className="text-base font-bold text-foreground">Edit</Text>
            </View>
          </Pressable>
          <View className="flex-1">
            <Pressable onPress={() => approve()} accessibilityLabel="Approve">
              <View className="h-16 flex-row items-center justify-center gap-2 rounded-full bg-accent">
                <Icon sf="checkmark" ion="checkmark" size={20} color={Palette.white} />
                <Text className="text-lg font-bold text-white">Approve</Text>
              </View>
            </Pressable>
          </View>
        </View>
      )}
    </ScrollView>
  );
}
