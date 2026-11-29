import { router } from 'expo-router';
import { ScrollView, Text, View } from 'react-native';

import { Card } from '@/components/card';
import { Icon } from '@/components/icon';
import { PillButton } from '@/components/pill-button';
import { Pressable } from '@/components/pressable';
import { Section } from '@/components/section';
import { Palette } from '@/constants/theme';
import { formatDay, formatTime } from '@/lib/dates';
import { useShopStore } from '@/store/shop-store';
import type { OutboxItem } from '@/types/store';

function label(item: OutboxItem): string {
  if (item.kind === 'stock') return 'Stock check';
  if (item.kind === 'decision') return 'Card decision';
  return 'Next-day outcome';
}

function detail(item: OutboxItem): string {
  if (item.kind === 'stock') return `${item.input.productId} for ${item.input.date}`;
  return item.kind === 'decision' ? item.input.decision : 'Outcome update';
}

export function SyncScreen() {
  const isOnline = useShopStore((s) => s.isOnline);
  const outbox = useShopStore((s) => s.outbox);
  const loading = useShopStore((s) => s.loading);
  const retrySync = useShopStore((s) => s.retrySync);

  return (
    <ScrollView className="flex-1 bg-background" contentContainerClassName="w-full self-center gap-6 px-5 pb-safe-offset-4 pt-safe-offset-2 lg:max-w-4xl lg:px-10 lg:py-8">
      <View className="flex-row items-center justify-between">
        <Pressable onPress={() => router.back()} accessibilityLabel="Back">
          <View className="size-11 items-center justify-center rounded-full bg-mint">
            <Icon sf="chevron.left" ion="arrow-back" size={18} color={Palette.hero} />
          </View>
        </Pressable>
        <View className={`rounded-full px-3 py-1.5 ${isOnline ? 'bg-mint' : 'bg-mango-soft'}`}>
          <Text className={`text-xs font-bold ${isOnline ? 'text-accent' : 'text-mango-ink'}`}>{isOnline ? 'ONLINE' : 'OFFLINE'}</Text>
        </View>
      </View>

      <View className="gap-1">
        <Text className="text-3xl font-bold text-foreground">Sync details</Text>
        <Text className="text-md text-muted">Changes stay on this device until ShelfSense confirms they are saved.</Text>
      </View>

      {outbox.length === 0 ? (
        <Card>
          <View className="items-center gap-2 py-5">
            <Icon sf="checkmark.circle.fill" ion="checkmark-circle" size={32} color={Palette.hero} />
            <Text className="text-lg font-bold text-foreground">Everything is synced</Text>
            <Text className="text-center text-md text-muted">There are no changes waiting to send.</Text>
          </View>
        </Card>
      ) : (
        <Section title={`${outbox.length} change${outbox.length === 1 ? '' : 's'} waiting`}>
          <View className="gap-3">
            {outbox.map((item) => (
              <Card key={item.input.requestId}>
                <View className="gap-1">
                  <Text className="text-md font-bold text-foreground">{label(item)}</Text>
                  <Text className="text-sm text-muted">{detail(item)}</Text>
                  <Text className="pt-1 text-xs text-muted">Saved {formatDay(item.queuedAt.slice(0, 10))}, {formatTime(item.queuedAt)} · {item.attempts === 0 ? 'Not sent yet' : item.attempts === 1 ? '1 retry' : `${item.attempts} retries`}</Text>
                  {item.lastError ? <Text className="pt-1 text-xs text-pepper">Last attempt: {item.lastError}</Text> : null}
                </View>
              </Card>
            ))}
          </View>
        </Section>
      )}

      {outbox.length > 0 ? (
        <PillButton
          label={loading ? 'Syncing…' : isOnline ? 'Sync now' : 'Try when online'}
          tone="solid"
          arrow={false}
          disabled={!isOnline || loading}
          onPress={() => void retrySync()}
        />
      ) : null}
    </ScrollView>
  );
}
