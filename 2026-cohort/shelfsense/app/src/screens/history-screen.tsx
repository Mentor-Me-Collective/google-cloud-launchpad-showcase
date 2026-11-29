import { useEffect, useState } from 'react';
import { ActivityIndicator, ScrollView, Text, View } from 'react-native';

import { HeroBand } from '@/components/hero-band';
import { Icon } from '@/components/icon';
import { ProductTile } from '@/components/product-tile';
import { Pressable } from '@/components/pressable';
import { ErrorBanner } from '@/components/status-banner';
import { Palette } from '@/constants/theme';
import { addDays, formatDay, formatShort, formatTime, relativeDay, todayKey } from '@/lib/dates';
import { formatKg, formatMoney, formatUnits, mealsFromKg } from '@/lib/format';
import { actionTitle } from '@/store/activity';
import { effectiveAction, latestStock, outcomeFor } from '@/store/selectors';
import { useShopStore } from '@/store/shop-store';
import type { Metrics, Outcome } from '@/types/models';

function chipFor(outcome: Outcome | undefined, rejected: boolean): { text: string; cls: string; ink: string } {
  if (rejected) return { text: 'Skipped', cls: 'bg-background', ink: 'text-muted' };
  if (!outcome) return { text: 'To rate', cls: 'bg-mango-soft', ink: 'text-mango-ink' };
  if (outcome.rating === 'right') return { text: 'Good call', cls: 'bg-mint', ink: 'text-accent' };
  if (outcome.rating === 'too_much') return { text: 'Too much', cls: 'bg-pepper-soft', ink: 'text-pepper' };
  if (outcome.rating === 'too_little') return { text: 'Ran short', cls: 'bg-mango-soft', ink: 'text-mango-ink' };
  if (outcome.rating === 'mixed') return { text: 'Mixed', cls: 'bg-pepper-soft', ink: 'text-pepper' };
  return { text: 'Unscored', cls: 'bg-background', ink: 'text-muted' };
}

/** One line against the shop's own "Before ShelfSense" baseline; hidden until the week has enough days. */
function VsUsual({ week }: { week: Metrics }) {
  const daysWithData = week.days.filter((d) => d.baselineUnitsWasted > 0).length;
  const base = week.totals.baselineUnitsWasted;
  if (daysWithData < 5 || base <= 0) return null;
  const pct = Math.round(((base - week.totals.unitsWasted) / base) * 100);
  if (pct === 0) return <Text className="text-xs text-muted">About the same waste as usual</Text>;
  return (
    <Text className="text-xs text-muted">
      <Text className={`font-bold ${pct > 0 ? 'text-accent' : 'text-pepper'}`}>{Math.abs(pct)}%</Text> {pct > 0 ? 'less' : 'more'} waste than usual (before ShelfSense)
    </Text>
  );
}

export function HistoryScreen() {
  const s = useShopStore();
  const [weeksBack, setWeeksBack] = useState(0);
  const today = todayKey();
  const to = addDays(today, -7 * weeksBack);
  const from = addDays(to, -6);
  const week: Metrics | undefined = s.metrics[`${from}_${to}`];
  const loadMetrics = s.loadMetrics;

  useEffect(() => {
    void loadMetrics(from, to);
  }, [from, to, loadMetrics]);

  const products = new Map(s.products.map((p) => [p.id, p]));
  const dayKeys = Array.from({ length: 7 }, (_, i) => addDays(to, -i));
  const groups = dayKeys
    .map((day) => {
      const entries = s.decisions
        .map((d) => ({ d, c: s.cards.find((c) => c.id === d.cardId) }))
        .filter((x) => x.c?.date === day)
        .sort((a, b) => (a.d.decidedAt < b.d.decidedAt ? 1 : -1));
      return { day, entries, metric: week?.days.find((m) => m.date === day) };
    })
    .filter((g) => g.entries.length > 0);
  const kg = week?.totals.kgSaved ?? 0;

  return (
    <ScrollView className="flex-1 bg-background" contentContainerClassName="pb-safe-offset-22 gap-4 lg:items-center lg:pb-10">
      <HeroBand art="history" showSettings>
        <Text className="pt-1 text-title font-bold text-white">History</Text>
        <Text className="text-md text-white/90">A record of your decisions and their impact.</Text>
      </HeroBand>

      <View className="w-full gap-4 px-5 lg:max-w-7xl lg:px-10 lg:py-4">
        {s.error && !week ? <ErrorBanner message={s.error} onRetry={() => void loadMetrics(from, to)} /> : null}

        <View className="gap-3 rounded-3xl border border-mint-strong bg-mint px-4 py-4">
          <Text className="text-base font-bold text-foreground">{weeksBack === 0 ? 'This week’s impact' : 'That week’s impact'}</Text>
          {week ? (
            <View className="flex-row">
              {[
                { icon: <Icon sf="leaf.fill" ion="leaf" size={14} color={Palette.hero} />, value: formatMoney(week.totals.moneySaved, s.currency), label: 'money saved' },
                { icon: <Icon sf="trash.fill" ion="trash" size={14} color={Palette.hero} />, value: formatKg(kg), label: 'waste avoided' },
                { icon: <Icon sf="fork.knife" ion="restaurant" size={14} color={Palette.hero} />, value: `${mealsFromKg(kg)} meals`, label: 'provided' },
              ].map((stat, i) => (
                <View key={stat.label} className={`flex-1 gap-1 px-2 ${i > 0 ? 'border-l border-mint-strong' : ''}`}>
                  <View className="size-7 items-center justify-center rounded-full bg-mint-strong">{stat.icon}</View>
                  <Text className="text-lg font-bold tabular-nums text-foreground" adjustsFontSizeToFit numberOfLines={1}>
                    {stat.value}
                  </Text>
                  <Text className="text-2xs text-muted">
                    {stat.label}
                  </Text>
                </View>
              ))}
            </View>
          ) : (
            <ActivityIndicator color={Palette.hero} />
          )}
          {week ? <VsUsual week={week} /> : null}
        </View>

        <View className="flex-row flex-wrap items-center justify-between gap-2">
          <Text className="shrink text-title font-bold text-foreground">Activity Log</Text>
          <View className="flex-row items-center gap-1 rounded-full bg-mint px-1 py-1">
            <Pressable onPress={() => setWeeksBack(Math.min(3, weeksBack + 1))} isDisabled={weeksBack >= 3} accessibilityLabel="Earlier week">
              <View className={`size-8 items-center justify-center rounded-full ${weeksBack >= 3 ? 'opacity-30' : ''}`}>
                <Icon sf="chevron.left" ion="arrow-back" size={14} color={Palette.hero} />
              </View>
            </Pressable>
            <Text className="text-xs font-semibold text-accent">
              {formatShort(from)} – {formatShort(to)}
            </Text>
            <Pressable onPress={() => setWeeksBack(Math.max(0, weeksBack - 1))} isDisabled={weeksBack === 0} accessibilityLabel="Later week">
              <View className={`size-8 items-center justify-center rounded-full ${weeksBack === 0 ? 'opacity-30' : ''}`}>
                <Icon sf="arrow.right" ion="arrow-forward" size={14} color={Palette.hero} />
              </View>
            </Pressable>
          </View>
        </View>

        {groups.length === 0 ? (
          <View className="items-center gap-2 rounded-3xl border border-border bg-white px-5 py-8">
            <Icon sf="clock" ion="time-outline" size={32} color={Palette.muted} />
            <Text className="text-base font-bold text-foreground">Nothing this week yet</Text>
            <Text className="text-center text-md text-muted">Approve or change today’s cards and they’ll be listed here.</Text>
          </View>
        ) : null}

        {groups.map((g) => (
          <View key={g.day} className="gap-2">
            <View className="flex-row flex-wrap items-center justify-between gap-1">
              <Text className="text-md font-bold text-foreground">
                {relativeDay(g.day) === formatDay(g.day) ? formatDay(g.day) : `${relativeDay(g.day)} • ${formatDay(g.day)}`}
              </Text>
              {g.metric ? (
                <Text className="text-xs text-foreground">
                  {formatMoney(g.metric.moneySaved, s.currency)} saved | {formatKg(g.metric.kgSaved)} avoided
                </Text>
              ) : null}
            </View>
            {g.entries.map(({ d, c }) => {
              const p = c ? products.get(c.productId) : undefined;
              if (!c || !p) return null;
              const eff = effectiveAction(c, d);
              const o = outcomeFor(s.outcomes, c.id);
              const chip = chipFor(o, d.decision === 'reject');
              const stock = latestStock(s.stockChecks, p.id, c.date);
              const savedUnits = o && d.decision !== 'reject' ? Math.max(0, c.expectedWasteIfNothing - o.unitsWasted) : 0;
              const detail = o ? `${formatUnits(o.unitsSold, p)} sold • ${o.unitsWasted} thrown away` : stock ? `${formatUnits(stock.units, p)} on shelf` : c.reason;
              return (
                <View key={d.id} className="flex-row items-center gap-3 rounded-2xl border border-border bg-white px-3 py-3">
                  <ProductTile image={p.image} size="md" />
                  <View className="flex-1 gap-0.5">
                    <Text className="text-2xs text-muted">{formatTime(d.decidedAt)}</Text>
                    <Text className="text-md font-bold text-foreground">
                      {actionTitle(eff.action, p, eff.quantity, eff.discountPct)}
                    </Text>
                    <Text className="text-xs text-muted">
                      {detail}
                    </Text>
                  </View>
                  <View className="shrink-0 items-end gap-1">
                    <View className={`flex-row items-center gap-1 rounded-full px-2 py-1 ${chip.cls}`}>
                      <Icon sf="leaf.fill" ion="leaf" size={10} color={Palette.hero} />
                      <Text className={`text-2xs font-bold ${chip.ink}`}>{chip.text}</Text>
                    </View>
                    {savedUnits > 0 ? (
                      <Text className="text-2xs text-foreground">{formatMoney(savedUnits * p.unitCost, s.currency)} saved</Text>
                    ) : (
                      <Text className="text-2xs text-muted">{d.decision === 'edit' ? 'You changed it' : d.decision === 'reject' ? 'Not done' : 'Approved'}</Text>
                    )}
                  </View>
                </View>
              );
            })}
          </View>
        ))}
      </View>
    </ScrollView>
  );
}
