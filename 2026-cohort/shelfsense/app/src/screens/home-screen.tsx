import { router } from 'expo-router';
import { useEffect } from 'react';
import { ActivityIndicator, ScrollView, Text, View } from 'react-native';

import { HeroBand } from '@/components/hero-band';
import { Icon } from '@/components/icon';
import { PillButton } from '@/components/pill-button';
import { ProductTile } from '@/components/product-tile';
import { ProgressRing } from '@/components/progress-ring';
import { ListRow } from '@/components/list-row';
import { Pressable } from '@/components/pressable';
import { ErrorBanner } from '@/components/status-banner';
import { TaskCard, type TaskTone } from '@/components/task-card';
import { Palette } from '@/constants/theme';
import { addDays, daysBetween, formatDay, formatTime, relativeDay, todayKey } from '@/lib/dates';
import { formatKg, formatMoney, formatUnits, mealsFromKg } from '@/lib/format';
import { actionTitle, buildActivity } from '@/store/activity';
import { cardsOn, cardsToRate, decisionFor, effectiveAction, freshness, latestStock, loopStep, pendingCards, weekFreshness } from '@/store/selectors';
import { useShopStore } from '@/store/shop-store';
import type { ShopState } from '@/types/store';

interface Task {
  id: string;
  image: ShopState['products'][number]['image'];
  title: string;
  detail: string;
  status: string;
  tone: TaskTone;
  actionLabel: string;
  href: '/cards' | '/stock-check' | '/history';
}

const TONE_ORDER: Record<TaskTone, number> = { urgent: 0, soon: 1, good: 2, done: 3 };

function daysLeftText(days: number): string {
  if (days <= 0) return 'expires today';
  if (days === 1) return '1 day left';
  return `${days} days left`;
}

/** Turns today's stock and cards into the per-product task list shown on Home. */
function buildTasks(s: ShopState, today: string): Task[] {
  const todaysCards = cardsOn(s.cards, today);
  const tasks = s.products.map<Task>((p) => {
    const stock = latestStock(s.stockChecks, p.id, today);
    const card = todaysCards.find((c) => c.productId === p.id);
    const decision = card ? decisionFor(s.decisions, card.id) : undefined;
    const days = stock ? daysBetween(today, stock.expiryDate) : null;
    const detail = stock && days !== null ? `${formatUnits(stock.units, p)} in stock • ${daysLeftText(days)}` : 'Not counted yet';
    const base = { id: p.id, image: p.image, detail };

    if (!stock || stock.date !== today) {
      const tone: TaskTone = days !== null && days <= 0 ? 'urgent' : 'good';
      return { ...base, title: `Count ${p.name.toLowerCase()}`, status: tone === 'urgent' ? 'Expiring today — count it first' : 'Not counted today', tone, actionLabel: 'Count', href: '/stock-check' };
    }
    if (card && !decision) {
      const title = actionTitle(card.action, p, card.quantity, card.discountPct);
      const urgent = card.action === 'DISCOUNT' || (days !== null && days <= 1);
      const tone: TaskTone = urgent ? 'urgent' : card.action === 'HOLD' ? 'good' : 'soon';
      const status = card.expectedWasteIfNothing > 0 ? `${formatUnits(card.expectedWasteIfNothing, p)} at risk if you wait` : 'Looks good';
      return { ...base, title, status, tone, actionLabel: urgent ? 'Take action' : 'View', href: '/cards' };
    }
    if (card && decision) {
      const eff = effectiveAction(card, decision);
      const word = decision.decision === 'reject' ? 'Skipped' : 'Done';
      return { ...base, title: actionTitle(eff.action, p, eff.quantity, eff.discountPct), status: `${word} — saved`, tone: 'done', actionLabel: 'View', href: '/history' };
    }
    return { ...base, title: `Check ${p.name.toLowerCase()}`, status: 'All good', tone: 'good', actionLabel: 'View', href: '/stock-check' };
  });
  return tasks.sort((a, b) => TONE_ORDER[a.tone] - TONE_ORDER[b.tone]);
}

const STEP_COPY = {
  rate: { text: "First, tell us how yesterday's cards went.", label: "Rate yesterday", href: '/next-day' },
  count: { text: 'Count what is on your shelf to get today’s cards.', label: 'Start stock check', href: '/stock-check' },
  decide: { text: 'Your cards are ready. Approve, change or skip each one.', label: 'See cards', href: '/cards' },
  done: { text: "Keep it up! You're reducing waste and saving money.", label: '', href: '/history' },
} as const;

export function HomeScreen() {
  const s = useShopStore();
  const today = todayKey();
  const weekFrom = addDays(today, -6);
  const lastWeekTo = addDays(today, -7);
  const weekKey = `${weekFrom}_${today}`;
  const week = s.metrics[weekKey];

  useEffect(() => {
    if (useShopStore.getState().products.length === 0) void useShopStore.getState().bootstrap();
  }, []);

  useEffect(() => {
    if (s.products.length > 0 && !week) void s.loadMetrics(weekFrom, today);
  }, [s.products.length, week, weekFrom, today, s.loadMetrics]);

  if (s.products.length === 0) {
    return (
      <View className="flex-1 items-center justify-center gap-4 bg-background px-5 pt-safe-offset-2">
        {s.error ? <ErrorBanner message={s.error} onRetry={() => void s.bootstrap()} /> : <ActivityIndicator color={Palette.hero} size="large" />}
        {s.error ? null : <Text className="text-md text-muted">Opening your shop…</Text>}
      </View>
    );
  }

  const step = loopStep(s, today);
  const copy = STEP_COPY[step];
  const fresh = freshness(s.products, s.stockChecks, today);
  const thisWeek = weekFreshness(s.products, s.stockChecks, today);
  const lastWeek = weekFreshness(s.products, s.stockChecks, lastWeekTo);
  const trend = thisWeek !== null && lastWeek !== null && lastWeek > 0 ? Math.round(((thisWeek - lastWeek) / lastWeek) * 100) : null;
  const todays = cardsOn(s.cards, today);
  const waiting = pendingCards(s, today).length;
  const toRate = cardsToRate(s, today).length;
  const done = todays.length - waiting;
  const total = s.products.length;
  const tasks = buildTasks(s, today);
  const activity = buildActivity(s, 3);
  const kg = week?.totals.kgSaved ?? 0;

  return (
    <ScrollView className="flex-1 bg-background" contentContainerClassName="pb-safe-offset-22 gap-5 lg:items-center lg:pb-10">
      <HeroBand art="home" showSettings>
        <Text className="pt-1 text-title font-bold text-white">Today’s Stock</Text>
        <Text className="text-6xl font-extrabold tabular-nums text-white">{fresh === null ? '—' : `${fresh}%`}</Text>
        <Text className="text-md text-white">Freshness across all items</Text>
        {trend === null ? null : (
          <Text className="text-md font-semibold text-leaf">
            {trend >= 0 ? '↑' : '↓'} {Math.abs(trend)}% vs. last week
          </Text>
        )}
      </HeroBand>

      <View className="w-full gap-5 px-5 lg:max-w-7xl lg:px-10 lg:py-4">
        {s.error ? <ErrorBanner message={s.error} onRetry={() => void s.bootstrap()} /> : null}

        <View className="flex-row items-center gap-5 border-b border-border pb-5">
          <ProgressRing value={total === 0 ? 0 : done / total} size={92}>
            <Text className="text-2xl font-bold tabular-nums text-accent">
              {done}/{total}
            </Text>
            <Text className="text-2xs text-foreground">tasks today</Text>
          </ProgressRing>
          <View className="flex-1 gap-1.5">
            <Text className="text-title font-bold text-foreground">Daily Progress</Text>
            <Text className="text-md text-foreground">{copy.text}</Text>
            {step === 'done' ? null : (
              <View className="flex-row flex-wrap items-center gap-2 pt-1">
                <PillButton label={copy.label} tone="solid" onPress={() => router.push(copy.href)} />
                {step === 'decide' ? <Text className="text-xs font-semibold text-mango-ink">{waiting} cards waiting</Text> : null}
                {step === 'rate' ? <Text className="text-xs font-semibold text-mango-ink">{toRate} to rate</Text> : null}
              </View>
            )}
          </View>
        </View>

        <View className="gap-3">
          <View className="flex-row flex-wrap items-center justify-between gap-2">
            <Text className="shrink text-title font-bold text-foreground">Today’s Tasks</Text>
            <View className="flex-row items-center gap-1.5 rounded-full bg-mint px-3 py-1.5">
              <Icon sf="calendar" ion="calendar-outline" size={14} color={Palette.hero} />
              <Text className="text-md font-semibold text-accent">{formatDay(today)}</Text>
            </View>
          </View>
          {tasks.map((t) => (
            <TaskCard key={t.id} image={t.image} title={t.title} detail={t.detail} status={t.status} tone={t.tone} actionLabel={t.actionLabel} onPress={() => router.push(t.href)} />
          ))}
        </View>

        <Pressable onPress={() => router.push('/impact')} accessibilityLabel="Saved this week, open Impact">
          <View className="flex-row items-center gap-3 rounded-2xl bg-mint px-4 py-4">
            <Icon sf="leaf.fill" ion="leaf" size={24} color={Palette.hero} />
            <View className="flex-1 gap-1">
              <Text className="text-base font-bold text-foreground">Saved this week</Text>
              <View className="flex-row items-center gap-3">
                <View className="flex-1">
                  <Text className="text-xl font-bold tabular-nums text-foreground" numberOfLines={1} adjustsFontSizeToFit>
                    {week ? formatMoney(week.totals.moneySaved, s.currency) : '…'}
                  </Text>
                  <Text className="text-xs text-muted">money saved</Text>
                </View>
                <View className="h-9 w-px bg-mint-strong" />
                <View className="flex-1">
                  <Text className="text-xl font-bold tabular-nums text-foreground">{week ? formatKg(kg) : '…'}</Text>
                  <Text className="text-xs text-muted">waste avoided</Text>
                </View>
              </View>
            </View>
            <View className="w-24 flex-row items-center gap-1.5 rounded-xl bg-white/60 px-2 py-2">
              <Icon sf="leaf" ion="leaf-outline" size={14} color={Palette.hero} />
              <Text className="flex-1 text-2xs font-semibold text-accent">That’s {mealsFromKg(kg)} meals!</Text>
            </View>
          </View>
        </Pressable>

        <View className="gap-1">
          <View className="flex-row items-center justify-between">
            <Text className="text-lg font-bold text-foreground">Recent Activity</Text>
            <Pressable onPress={() => router.push('/history')} accessibilityLabel="See all activity">
              <Text className="py-1 text-md font-semibold text-accent">See all ›</Text>
            </Pressable>
          </View>
          {activity.length === 0 ? (
            <Text className="py-3 text-md text-muted">Nothing yet. Your first stock check will show up here.</Text>
          ) : (
            activity.map((a) => (
              <ListRow
                key={a.id}
                title={a.title}
                subtitle={`${relativeDay(a.date)}, ${formatTime(a.at)}`}
                left={<ProductTile image={a.product.image} size="sm" />}
                right={a.amount ? <Text className="text-md font-semibold text-foreground">{a.amount}</Text> : null}
                onPress={() => router.push('/history')}
              />
            ))
          )}
        </View>
      </View>
    </ScrollView>
  );
}
