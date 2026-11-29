import { router, type Href } from 'expo-router';
import { useEffect, useState } from 'react';
import { ActivityIndicator, ScrollView, Text, TextInput, View } from 'react-native';

import { HeroBand } from '@/components/hero-band';
import { Icon } from '@/components/icon';
import { ListRow } from '@/components/list-row';
import { PillButton } from '@/components/pill-button';
import { ProductTile } from '@/components/product-tile';
import { ProgressRing } from '@/components/progress-ring';
import { Pressable } from '@/components/pressable';
import { ErrorBanner, SyncStatusBanner } from '@/components/status-banner';
import { Stepper } from '@/components/stepper';
import { Palette } from '@/constants/theme';
import { addDays, daysBetween, formatDay, formatShort, formatTime, relativeDay, todayKey } from '@/lib/dates';
import { formatUnits } from '@/lib/format';
import { useShopStore } from '@/store/shop-store';
import type { Product } from '@/types/models';
import type { StockDraftItem } from '@/types/store';
import { MAX_EXPIRY_DAYS, MAX_UNITS } from '@/utils/validation';

type Filter = 'all' | 'todo';

function daysLeftLabel(days: number): string {
  if (days <= 0) return 'Expires today';
  if (days === 1) return '1 day left';
  return `${days} days left`;
}

/** Red today, amber within 3 days, calm otherwise (the design's green/amber/red rule). */
function urgency(days: number): 'red' | 'amber' | 'ok' {
  if (days <= 0) return 'red';
  if (days <= 3) return 'amber';
  return 'ok';
}

function StockRow({
  product,
  item,
  today,
  open,
  onToggleDate,
  onChange,
}: {
  product: Product;
  item: StockDraftItem;
  today: string;
  open: boolean;
  onToggleDate: () => void;
  onChange: (patch: Partial<StockDraftItem>) => void;
}) {
  const days = daysBetween(today, item.expiryDate);
  const level = urgency(days);
  const box = level === 'amber' ? 'border-mango bg-mango-soft' : level === 'red' ? 'border-pepper bg-pepper-soft' : 'border-border bg-white';
  const dayText = level === 'red' ? 'text-pepper' : level === 'amber' ? 'text-mango-ink' : 'text-foreground';
  const choices = Array.from({ length: MAX_EXPIRY_DAYS + 1 }, (_, i) => addDays(today, i));

  return (
    <View className={`gap-3 rounded-2xl border px-3 py-3 ${box}`}>
      <View className="flex-row items-center gap-3">
        <ProductTile image={product.image} size="lg" />
        <View className="flex-1 gap-0.5">
          <View className="flex-row items-center gap-1.5">
            <Text className="shrink text-base font-bold text-foreground">
              {product.name}
            </Text>
            {item.touched ? <Icon sf="checkmark.circle.fill" ion="checkmark-circle" size={14} color={Palette.hero} /> : null}
          </View>
          <Text className="text-xs text-muted">{product.pack}</Text>
          <Text className={`text-md font-semibold ${dayText}`}>
            {level === 'ok' ? '' : '! '}
            {daysLeftLabel(days)}
          </Text>
          <View className="flex-row flex-wrap items-center gap-2">
            <Pressable onPress={onToggleDate} accessibilityLabel={`Change expiry date for ${product.name}`}>
              <View className="flex-row items-center gap-1 rounded-full bg-white/70 py-1 pr-2">
                <Icon sf="calendar" ion="calendar-outline" size={12} color={Palette.hero} />
                <Text className="shrink text-xs font-semibold text-accent">Exp: {formatDay(item.expiryDate)}</Text>
              </View>
            </Pressable>
          </View>
        </View>
        <Stepper value={item.units} onChange={(units) => onChange({ units })} caption={`${product.unitPlural} on shelf (max ${MAX_UNITS})`} compact />
      </View>

      {open ? (
        <View className="gap-2">
          <Text className="text-xs font-semibold text-muted">Nearest expiry date on the shelf</Text>
          <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerClassName="gap-2">
            {choices.map((d) => {
              const selected = d === item.expiryDate;
              return (
                <Pressable key={d} onPress={() => onChange({ expiryDate: d, labelReadBy: 'manual' })} accessibilityLabel={formatDay(d)}>
                  <View className={`min-h-12 items-center justify-center rounded-xl border px-3 ${selected ? 'border-accent bg-accent' : 'border-border bg-white'}`}>
                    <Text className={`text-2xs ${selected ? 'text-white' : 'text-muted'}`}>{relativeDay(d)}</Text>
                    <Text className={`text-md font-bold ${selected ? 'text-white' : 'text-foreground'}`}>{formatShort(d)}</Text>
                  </View>
                </Pressable>
              );
            })}
          </ScrollView>
        </View>
      ) : null}
    </View>
  );
}

export function StockCheckScreen() {
  const products = useShopStore((s) => s.products);
  const stockChecks = useShopStore((s) => s.stockChecks);
  const draft = useShopStore((s) => s.stockDraft);
  const busy = useShopStore((s) => s.busy);
  const error = useShopStore((s) => s.error);
  const isOnline = useShopStore((s) => s.isOnline);
  const pendingCount = useShopStore((s) => s.outbox.length);
  const ensureDraft = useShopStore((s) => s.ensureDraft);
  const updateDraft = useShopStore((s) => s.updateDraft);
  const submit = useShopStore((s) => s.submitStockCheck);
  const bootstrap = useShopStore((s) => s.bootstrap);
  const [query, setQuery] = useState('');
  const [filter, setFilter] = useState<Filter>('all');
  const [openDate, setOpenDate] = useState<string | null>(null);
  const today = todayKey();

  useEffect(() => {
    if (products.length > 0) ensureDraft();
  }, [products.length, ensureDraft]);

  async function save() {
    const ok = await submit();
    if (ok) router.push('/cards');
  }

  if (products.length === 0 || !draft) {
    return (
      <View className="flex-1 items-center justify-center gap-4 bg-background px-5 pt-safe-offset-2">
        {error ? <ErrorBanner message={error} onRetry={() => void bootstrap()} /> : <ActivityIndicator color={Palette.hero} size="large" />}
      </View>
    );
  }

  const checked = products.filter((p) => draft.items[p.id]?.touched).length;
  const toGo = products.length - checked;
  const q = query.trim().toLowerCase();
  const shown = products.filter((p) => {
    const item = draft.items[p.id];
    if (!item) return false;
    if (q && !p.name.toLowerCase().includes(q)) return false;
    return filter === 'all' || !item.touched;
  });
  const recent = [...stockChecks].sort((a, b) => (a.checkedAt < b.checkedAt ? 1 : -1)).slice(0, 3);
  const names = new Map(products.map((p) => [p.id, p]));

  return (
    <ScrollView className="flex-1 bg-background" contentContainerClassName="pb-safe-offset-22 gap-4 lg:items-center lg:pb-10" keyboardShouldPersistTaps="handled">
      <HeroBand art="stock" showSettings>
        <Text className="pt-1 text-title font-bold text-white">Stock Check</Text>
        <Text className="text-md text-white/90">Count your shelf and check expiry dates. About 2 minutes.</Text>
      </HeroBand>

      <View className="w-full gap-4 px-5 lg:max-w-7xl lg:px-10 lg:py-4">
        <SyncStatusBanner
          isOnline={isOnline}
          pendingCount={pendingCount}
          onRetry={() => void bootstrap()}
          onDetails={() => router.push('/sync' as Href)}
        />
        {error ? <ErrorBanner message={error} onRetry={() => void save()} /> : null}

        <View className="h-12 flex-row items-center gap-2 rounded-2xl bg-mint px-3">
            <Icon sf="magnifyingglass" ion="search" size={16} color={Palette.hero} />
            <TextInput
              value={query}
              onChangeText={setQuery}
              maxLength={30}
              placeholder="Search a product…"
              placeholderTextColor={Palette.muted}
              className="flex-1 text-md leading-none text-foreground"
            />
        </View>

        <View className="flex-row items-center gap-3 rounded-2xl border border-border bg-white px-3 py-3">
          <ProgressRing value={checked / products.length} size={76} stroke={8}>
            <Text className="text-lg font-bold tabular-nums text-accent">
              {checked}/{products.length}
            </Text>
            <Text className="text-2xs text-muted">checked</Text>
          </ProgressRing>
          <View className="flex-1 gap-0.5">
            <Text className="text-base font-bold text-foreground">Today’s Stock Check</Text>
            <Text className="text-xs text-muted">Make sure core items are counted and in date.</Text>
          </View>
          <View className="shrink-0 rounded-full bg-mint px-3 py-1.5">
            <Text className="text-md font-semibold text-accent">{toGo === 0 ? 'All done' : `${toGo} to go`}</Text>
          </View>
        </View>

        <View className="flex-row items-center justify-between">
          <Text className="text-title font-bold text-foreground">Core Products</Text>
          <Pressable onPress={() => setFilter(filter === 'all' ? 'todo' : 'all')} accessibilityLabel="Change filter">
            <Text className="py-1 text-md font-semibold text-accent">Show: {filter === 'all' ? 'All' : 'Not counted'} ⌄</Text>
          </Pressable>
        </View>

        {shown.length === 0 ? (
          <Text className="py-4 text-center text-md text-muted">{q ? `No product called “${query}”.` : 'Everything is counted. Nice work!'}</Text>
        ) : (
          shown.map((p) => {
            const item = draft.items[p.id];
            if (!item) return null;
            return (
              <StockRow
                key={p.id}
                product={p}
                item={item}
                today={today}
                open={openDate === p.id}
                onToggleDate={() => setOpenDate(openDate === p.id ? null : p.id)}
                onChange={(patch) => updateDraft(p.id, patch)}
              />
            );
          })
        )}

        <Pressable onPress={() => void save()} isDisabled={busy} accessibilityRole="button" accessibilityLabel="Save check and get cards">
          <View className="h-14 flex-row items-center justify-center gap-2 rounded-full bg-accent">
            {busy ? <ActivityIndicator color={Palette.white} /> : <Icon sf="checkmark" ion="checkmark" size={18} color={Palette.white} />}
            <Text className="text-base font-bold text-white">{busy ? 'Making your cards…' : 'Save check & get cards'}</Text>
          </View>
        </Pressable>

        <View className="gap-1">
          <View className="flex-row items-center justify-between">
            <Text className="text-lg font-bold text-foreground">Recently Checked</Text>
            <PillButton label="See all" tone="ghost" onPress={() => router.push('/history')} />
          </View>
          {recent.length === 0 ? <Text className="py-2 text-md text-muted">No checks yet.</Text> : null}
          {recent.map((c) => {
            const p = names.get(c.productId);
            if (!p) return null;
            return (
              <ListRow
                key={c.id}
                title={p.name}
                subtitle={`${relativeDay(c.date)}, ${formatTime(c.checkedAt)}`}
                left={<ProductTile image={p.image} size="sm" />}
                right={<Text className="text-md font-semibold text-foreground">{formatUnits(c.units, p)}</Text>}
                onPress={() => router.push('/history')}
              />
            );
          })}
        </View>
      </View>
    </ScrollView>
  );
}
