import { router } from 'expo-router';
import { useEffect, useState } from 'react';
import { ActivityIndicator, ScrollView, Text, View } from 'react-native';

import { BarChart, LineChart } from '@/components/charts';
import { HeroBand } from '@/components/hero-band';
import { Icon } from '@/components/icon';
import { Image } from '@/components/image';
import { PillButton } from '@/components/pill-button';
import { ProductTile } from '@/components/product-tile';
import { Pressable } from '@/components/pressable';
import { ErrorBanner } from '@/components/status-banner';
import { Palette } from '@/constants/theme';
import { addDays, formatShort, todayKey } from '@/lib/dates';
import { co2FromKg, formatKg, formatMoney, mealsFromKg } from '@/lib/format';
import { useShopStore } from '@/store/shop-store';
import type { DailyMetric, Metrics } from '@/types/models';

const PERIODS = [
  { days: 7, label: '7 days' },
  { days: 14, label: '14 days' },
  { days: 28, label: '28 days' },
  { days: 90, label: 'All' },
] as const;

const mealArt = require('@/assets/images/art/meal-bowl.jpg');

function axisLabels(days: DailyMetric[]): string[] {
  if (days.length === 0) return [];
  const count = Math.min(5, days.length);
  return Array.from({ length: count }, (_, i) => formatShort(days[Math.round((i * (days.length - 1)) / Math.max(1, count - 1))]?.date ?? ''));
}

/** Days with real data needed before we compare against the "Before ShelfSense" baseline. */
const MIN_DAYS_FOR_COMPARISON = 5;

/**
 * "29% less waste than usual": this period's waste against the shop's own
 * Before-ShelfSense baseline for the same days, never against a thin previous period.
 */
function VsUsual({ wasted, baseline, enoughData }: { wasted: number; baseline: number; enoughData: boolean }) {
  if (!enoughData || baseline <= 0) return <Text className="text-xs text-muted">Keep counting to see how you compare.</Text>;
  const pct = Math.round(((baseline - wasted) / baseline) * 100);
  if (pct === 0) return <Text className="text-xs text-muted">About the same waste as usual</Text>;
  return (
    <Text className="text-xs text-muted">
      <Text className={`font-semibold ${pct > 0 ? 'text-accent' : 'text-pepper'}`}>{Math.abs(pct)}%</Text> {pct > 0 ? 'less' : 'more'} waste than usual
    </Text>
  );
}

function MetricCard({
  tone,
  icon,
  title,
  value,
  badge,
  trend,
  chart,
}: {
  tone: 'mint' | 'mango' | 'white';
  icon: React.ReactNode;
  title: string;
  value: string;
  badge: { text: string; cls: string };
  trend: React.ReactNode;
  chart: React.ReactNode;
}) {
  const box = tone === 'mint' ? 'bg-mint border-mint-strong' : tone === 'mango' ? 'bg-mango-soft border-mango/40' : 'bg-white border-border';
  return (
    <View className={`flex-row gap-3 rounded-3xl border px-4 py-4 ${box}`}>
      <View className="flex-1 gap-1">
        <View className="flex-row items-center gap-2">
          {icon}
          <Text className="flex-1 text-base font-bold text-foreground">{title}</Text>
        </View>
        <Text className="text-3xl font-extrabold tabular-nums text-foreground" adjustsFontSizeToFit numberOfLines={1}>
          {value}
        </Text>
        {trend}
      </View>
      <View className="flex-1 gap-1.5">
        <View className={`max-w-full self-end rounded-lg px-2 py-1 ${badge.cls}`}>
          <Text className="text-right text-2xs font-bold text-white">{badge.text}</Text>
        </View>
        {chart}
      </View>
    </View>
  );
}

function IconDot({ cls, children }: { cls: string; children: React.ReactNode }) {
  return <View className={`size-8 items-center justify-center rounded-full ${cls}`}>{children}</View>;
}

export function ImpactScreen() {
  const products = useShopStore((s) => s.products);
  const metrics = useShopStore((s) => s.metrics);
  const currency = useShopStore((s) => s.currency);
  const error = useShopStore((s) => s.error);
  const loadMetrics = useShopStore((s) => s.loadMetrics);
  const [period, setPeriod] = useState<number>(28);
  const today = todayKey();
  const from = addDays(today, -(period - 1));
  const current: Metrics | undefined = metrics[`${from}_${today}`];

  useEffect(() => {
    void loadMetrics(from, today);
  }, [from, today, loadMetrics]);

  // "All" only covers days that have data, so the charts don't start with a long empty run.
  const days = (current?.days ?? []).filter((d) => period !== 90 || d.baselineUnitsWasted > 0);
  const labels = axisLabels(days);
  const t = current?.totals;
  const enoughData = days.length >= MIN_DAYS_FOR_COMPARISON;
  const vsUsual = <VsUsual wasted={t?.unitsWasted ?? 0} baseline={t?.baselineUnitsWasted ?? 0} enoughData={enoughData} />;
  const kg = t?.kgSaved ?? 0;
  const meals = mealsFromKg(kg);
  const co2 = co2FromKg(kg);
  const top = [...(current?.byProduct ?? [])].sort((a, b) => b.kgSaved - a.kgSaved);

  return (
    <ScrollView className="flex-1 bg-background" contentContainerClassName="pb-safe-offset-22 gap-4 lg:items-center lg:pb-10">
      <HeroBand art="impact" showSettings>
        <Text className="pt-1 text-title font-bold leading-tight text-white">Your Impact is Growing</Text>
        <Text className="text-md font-semibold text-leaf">Less waste. More good.</Text>
      </HeroBand>

      <View className="w-full gap-4 px-5 lg:max-w-7xl lg:px-10 lg:py-4">
        <View className="flex-row rounded-full bg-mint p-1">
          {PERIODS.map((p) => {
            const on = p.days === period;
            return (
              <View key={p.days} className="flex-1">
                <Pressable onPress={() => setPeriod(p.days)} accessibilityLabel={`Show ${p.label}`}>
                  <View className={`h-10 items-center justify-center rounded-full ${on ? 'bg-accent' : ''}`}>
                    <Text className={`text-md font-semibold ${on ? 'text-white' : 'text-accent'}`}>{p.label}</Text>
                  </View>
                </Pressable>
              </View>
            );
          })}
        </View>

        {error && !current ? <ErrorBanner message={error} onRetry={() => void loadMetrics(from, today)} /> : null}

        {!current || !t ? (
          <View className="items-center py-12">
            <ActivityIndicator color={Palette.hero} />
          </View>
        ) : days.length === 0 ? (
          <View className="items-center gap-2 rounded-3xl bg-mint px-5 py-8">
            <Text className="text-lg font-bold text-foreground">No results yet</Text>
            <Text className="text-center text-md text-muted">Do your first stock check and rate the cards the next day. Your impact shows up here.</Text>
          </View>
        ) : (
          <>
            <MetricCard
              tone="mint"
              icon={<IconDot cls="bg-mint-strong"><Icon sf="leaf.fill" ion="leaf" size={15} color={Palette.hero} /></IconDot>}
              title="Food Waste Reduced"
              value={formatKg(kg)}
              badge={{ text: `${formatKg(kg)} saved`, cls: 'bg-accent' }}
              trend={vsUsual}
              chart={<BarChart values={days.map((d) => d.kgSaved)} color={Palette.hero} labels={labels.filter((_, i) => i % 2 === 0)} />}
            />
            <MetricCard
              tone="mango"
              icon={<IconDot cls="bg-mango"><Icon sf="banknote.fill" ion="cash" size={14} color={Palette.white} /></IconDot>}
              title="Money Saved"
              value={formatMoney(t.moneySaved, currency)}
              badge={{ text: formatMoney(t.moneySaved, currency), cls: 'bg-mango' }}
              trend={<Text className="text-xs text-muted">Food you would have thrown away before ShelfSense</Text>}
              chart={<BarChart values={days.map((d) => d.moneySaved)} color={Palette.mango} labels={labels.filter((_, i) => i % 2 === 0)} />}
            />
            <MetricCard
              tone="white"
              icon={<IconDot cls="bg-sky-soft"><Icon sf="scope" ion="locate" size={15} color={Palette.sky} /></IconDot>}
              title="Card Accuracy"
              value={t.accuracyPct === null ? '—' : `${t.accuracyPct}%`}
              badge={{ text: 'Cards you rated Right', cls: 'bg-sky' }}
              trend={<Text className="text-xs text-muted">{t.accuracyPct === null ? 'Rate cards the next day to see this.' : 'of the cards you rated were Right'}</Text>}
              chart={<LineChart values={days.map((d) => d.accuracyPct)} color={Palette.sky} labels={labels.filter((_, i) => i % 2 === 0)} />}
            />

            <View className="gap-3 rounded-3xl border border-border bg-white px-4 py-4">
              <View className="flex-row items-center justify-between">
                <Text className="text-base font-bold text-foreground">Units wasted per day</Text>
                <View className="rounded-lg bg-pepper-soft px-2 py-1">
                  <Text className="text-2xs font-bold text-pepper">{t.stockouts} stockouts</Text>
                </View>
              </View>
              <BarChart values={days.map((d) => d.unitsWasted)} baseline={days.map((d) => d.baselineUnitsWasted)} color={Palette.pepper} height={90} labels={labels} />
              <View className="flex-row flex-wrap items-center gap-x-4 gap-y-1">
                <View className="flex-row items-center gap-1.5">
                  <View className="size-2.5 rounded-sm bg-pepper" />
                  <Text className="shrink text-2xs text-muted">Thrown away ({t.unitsWasted})</Text>
                </View>
                <View className="flex-row items-center gap-1.5">
                  <View className="h-0.5 w-4 bg-ink" />
                  <Text className="shrink text-2xs text-muted">Before ShelfSense (no AI) ({Math.round(t.baselineUnitsWasted)})</Text>
                </View>
              </View>
            </View>

            <View className="flex-row items-center gap-2 overflow-hidden rounded-3xl bg-mint py-4 pl-4">
              <View className="flex-1 gap-1.5">
                <Text className="text-title font-bold leading-tight text-foreground">That’s {meals} meals saved!</Text>
                <Text className="text-xs text-muted">Good food feeds people, not the bin.</Text>
                <View className="self-start pt-1">
                  <PillButton label="See your history" tone="soft" arrow onPress={() => router.push('/history')} />
                </View>
              </View>
              <Image source={mealArt} className="h-24 w-28" contentFit="contain" />
            </View>

            <View className="gap-3 rounded-3xl border border-border bg-white px-4 py-4">
              <View className="flex-row items-center gap-2">
                <Icon sf="chart.bar.fill" ion="bar-chart" size={16} color={Palette.sky} />
                <Text className="text-base font-bold text-foreground">Top Items Saved</Text>
              </View>
              <View className="flex-row justify-between">
                {top.map((b) => {
                  const p = products.find((x) => x.id === b.productId);
                  if (!p) return null;
                  return (
                    <View key={b.productId} className="items-center gap-1">
                      <ProductTile image={p.image} size="md" />
                      <Text className="text-center text-2xs text-foreground">
                        {p.name.split(' ').pop()?.replace(/^./, (c) => c.toUpperCase())}
                      </Text>
                      <Text className="text-xs font-bold text-foreground">{formatKg(b.kgSaved)}</Text>
                    </View>
                  );
                })}
              </View>
            </View>

            <Text className="text-lg font-bold text-foreground">Your Environmental Impact</Text>
            <View className="flex-row gap-2">
              <View className="flex-1 gap-1 rounded-2xl bg-mint px-3 py-3">
                <Icon sf="tree.fill" ion="leaf" size={18} color={Palette.hero} />
                <Text className="text-base font-bold text-foreground">{Math.round(co2)} kg</Text>
                <Text className="text-2xs text-muted">CO₂e avoided</Text>
              </View>
              <View className="flex-1 gap-1 rounded-2xl bg-mango-soft px-3 py-3">
                <Icon sf="fork.knife" ion="restaurant" size={18} color={Palette.mangoInk} />
                <Text className="text-base font-bold text-foreground">{meals}</Text>
                <Text className="text-2xs text-muted">meals saved</Text>
              </View>
            </View>
            <Text className="text-2xs text-muted">Sources: 1 kg of avoided food waste ≈ 2.4 meals (UK WRAP, 2024) and ≈ 2.5 kg CO₂e (FAO, 2013). “Before ShelfSense (no AI)” is your usual waste for that weekday.</Text>
          </>
        )}
      </View>
    </ScrollView>
  );
}
