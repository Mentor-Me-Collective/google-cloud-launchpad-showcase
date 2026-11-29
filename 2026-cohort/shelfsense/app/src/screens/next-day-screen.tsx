import { router } from 'expo-router';
import { useState } from 'react';
import { ActivityIndicator, ScrollView, Text, View } from 'react-native';
import { Presets } from 'react-native-pulsar';

import { DemoBadge } from '@/components/hero-band';
import { Icon } from '@/components/icon';
import { ProductTile } from '@/components/product-tile';
import { Pressable } from '@/components/pressable';
import { ErrorBanner } from '@/components/status-banner';
import { Stepper } from '@/components/stepper';
import { Palette } from '@/constants/theme';
import { formatDay, todayKey } from '@/lib/dates';
import { actionTitle } from '@/store/activity';
import { cardsToRate, decisionFor, effectiveAction } from '@/store/selectors';
import { useShopStore } from '@/store/shop-store';

interface Answer {
  soldOut: boolean | null;
  sold: number;
  wasted: number;
}

export function NextDayScreen() {
  const s = useShopStore();
  const today = todayKey();
  const cards = cardsToRate(s, today);
  const [answers, setAnswers] = useState<Record<string, Answer>>({});
  const [saving, setSaving] = useState(false);
  const [missing, setMissing] = useState(false);
  const [savedCount, setSavedCount] = useState(0);

  function answerFor(cardId: string): Answer {
    const existing = answers[cardId];
    if (existing) return existing;
    return { soldOut: null, sold: 0, wasted: 0 };
  }

  function update(cardId: string, base: Answer, patch: Partial<Answer>) {
    setAnswers((a) => ({ ...a, [cardId]: { ...base, ...patch } }));
  }

  async function save() {
    const rated = cards.filter((c) => answers[c.id]?.soldOut !== undefined && answers[c.id]?.soldOut !== null);
    if (rated.length === 0) {
      setMissing(true);
      return;
    }
    setSaving(true);
    setMissing(false);
    for (const c of rated) {
      const a = answers[c.id];
      if (a?.soldOut !== null && a?.soldOut !== undefined) await s.rate(c.id, a.soldOut, a.sold, a.wasted);
    }
    setSaving(false);
    Presets.System.notificationSuccess();
    if (rated.length === cards.length) {
      router.replace('/stock-check');
      return;
    }
    setSavedCount((n) => n + rated.length);
  }

  const day = cards[0]?.date;

  return (
    <ScrollView className="flex-1 bg-background" contentContainerClassName="w-full self-center px-5 pt-safe-offset-2 pb-safe-offset-4 gap-5 lg:max-w-5xl lg:px-10 lg:py-8">
      <View className="flex-row items-center justify-between">
        <Pressable onPress={() => router.back()} accessibilityLabel="Back">
          <View className="size-11 items-center justify-center rounded-full bg-mint">
            <Icon sf="chevron.left" ion="arrow-back" size={18} color={Palette.hero} />
          </View>
        </Pressable>
        <DemoBadge onLight />
      </View>
      <View className="gap-1">
        <Text className="text-3xl font-bold text-foreground">How did it go?</Text>
        <Text className="text-md text-muted">{day ? `Cards from ${formatDay(day)}. Record what actually happened.` : 'Nothing to check right now.'}</Text>
      </View>

      {s.error ? <ErrorBanner message={s.error} onRetry={() => void save()} /> : null}

      {cards.length === 0 ? (
        <View className="items-center gap-3 rounded-3xl bg-mint px-5 py-8">
          <Icon sf="checkmark.circle.fill" ion="checkmark-circle" size={40} color={Palette.hero} />
          <Text className="text-xl font-bold text-foreground">All rated</Text>
          <Text className="text-center text-md text-muted">Thanks! Your observations help improve future cards.</Text>
          <Pressable onPress={() => router.replace('/stock-check')} accessibilityLabel="Go to stock check">
            <View className="h-12 items-center justify-center rounded-full bg-accent px-6">
              <Text className="text-md font-bold text-white">Go to stock check</Text>
            </View>
          </Pressable>
        </View>
      ) : (
        cards.map((c) => {
          const p = s.products.find((x) => x.id === c.productId);
          if (!p) return null;
          const eff = effectiveAction(c, decisionFor(s.decisions, c.id));
          const a = answerFor(c.id);
          return (
            <View key={c.id} className="gap-4 rounded-3xl border border-border bg-white px-4 py-4">
              <View className="flex-row items-center gap-3">
                <ProductTile image={p.image} size="md" />
                <View className="flex-1 gap-0.5">
                  <Text className="text-base font-bold text-foreground">{p.name}</Text>
                  <Text className="text-xs text-muted">Card said: {actionTitle(eff.action, p, eff.quantity, eff.discountPct)}</Text>
                </View>
              </View>
              <View className="gap-2">
                <Text className="text-xs font-semibold text-muted">Did you sell out?</Text>
                <View className="flex-row gap-2">
                  {[true, false].map((soldOut) => {
                    const selected = a.soldOut === soldOut;
                    const label = soldOut ? 'Yes, sold out' : 'No';
                    return (
                      <View key={label} className="flex-1">
                        <Pressable onPress={() => update(c.id, a, { soldOut })} accessibilityLabel={`${p.name}: ${label}`}>
                          <View className={`h-12 items-center justify-center rounded-2xl border ${selected ? 'border-accent bg-accent' : 'border-border bg-background'}`}>
                            <Text className={`text-md font-bold ${selected ? 'text-white' : 'text-foreground'}`}>{label}</Text>
                          </View>
                        </Pressable>
                      </View>
                    );
                  })}
                </View>
              </View>
              <View className="flex-row justify-around">
                <Stepper value={a.sold} onChange={(v) => update(c.id, a, { sold: v })} caption={`${p.unitPlural} sold`} compact />
                <Stepper value={a.wasted} onChange={(v) => update(c.id, a, { wasted: v })} caption="thrown away" compact />
              </View>
            </View>
          );
        })
      )}

      {savedCount > 0 && cards.length > 0 ? (
        <Text className="text-md font-semibold text-accent">
          Saved {savedCount}. {cards.length} left to rate.
        </Text>
      ) : null}

      {missing ? <Text className="text-md font-semibold text-pepper">Choose whether you sold out for at least one item.</Text> : null}

      {cards.length > 0 ? (
        <Pressable onPress={() => void save()} isDisabled={saving} accessibilityLabel="Save outcome checks">
          <View className="h-14 flex-row items-center justify-center gap-2 rounded-full bg-accent">
            {saving ? <ActivityIndicator color={Palette.white} /> : null}
            <Text className="text-base font-bold text-white">Save outcome checks</Text>
          </View>
        </Pressable>
      ) : null}
    </ScrollView>
  );
}
