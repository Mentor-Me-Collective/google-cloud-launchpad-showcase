import { router, type Href } from 'expo-router';
import { useState } from 'react';
import { Text, TextInput, View } from 'react-native';
import { KeyboardAwareScrollView } from 'react-native-keyboard-controller';

import { Card } from '@/components/card';
import { DemoBadge } from '@/components/hero-band';
import { Icon } from '@/components/icon';
import { ListRow } from '@/components/list-row';
import { PillButton } from '@/components/pill-button';
import { ProductTile } from '@/components/product-tile';
import { Pressable } from '@/components/pressable';
import { Section } from '@/components/section';
import { Segmented } from '@/components/segmented';
import { Palette } from '@/constants/theme';
import { formatDay, formatTime } from '@/lib/dates';
import { confirmDelete } from '@/lib/confirm';
import { API_BASE_URL, API_MODE } from '@/services/api';
import { useShopStore } from '@/store/shop-store';
import type { Product } from '@/types/models';
import { MAX_SHOP_NAME, validatePrice, validateShopName } from '@/utils/validation';

const CURRENCIES = ['₦', '$', '£'] as const;

function PriceRow({ product, currency }: { product: Product; currency: string }) {
  const updateProduct = useShopStore((s) => s.updateProduct);
  const [text, setText] = useState(String(product.unitCost));
  const [error, setError] = useState<string | null>(null);

  function commit() {
    const price = Number(text);
    const problem = Number.isFinite(price) ? validatePrice(price) : 'Enter a number.';
    setError(problem);
    if (problem) return;
    if (price !== product.unitCost) void updateProduct({ ...product, unitCost: price });
  }

  return (
    <View className="gap-1 py-2.5">
      <View className="flex-row items-center gap-3">
        <ProductTile image={product.image} size="sm" />
        <View className="flex-1">
          <Text className="text-md font-semibold text-foreground">{product.name}</Text>
          <Text className="text-xs text-muted">Cost per {product.unit}</Text>
        </View>
        <View className="h-11 w-28 flex-row items-center gap-1 rounded-xl border border-border bg-background px-3">
          <Text className="text-md text-muted">{currency}</Text>
          <TextInput
            value={text}
            onChangeText={(v) => setText(v.replace(/[^0-9]/g, '').slice(0, 7))}
            onEndEditing={commit}
            onBlur={commit}
            keyboardType="number-pad"
            maxLength={7}
            accessibilityLabel={`${product.name} cost`}
            className="flex-1 text-md font-semibold leading-none text-foreground"
          />
        </View>
      </View>
      {error ? <Text className="text-xs text-pepper">{error}</Text> : null}
    </View>
  );
}

export function SettingsScreen() {
  const s = useShopStore();
  const [name, setName] = useState(s.account?.shopName ?? '');
  const [nameError, setNameError] = useState<string | null>(null);

  function saveName() {
    const problem = validateShopName(name);
    setNameError(problem);
    if (!problem) s.setShopName(name.trim());
  }

  return (
    <KeyboardAwareScrollView className="flex-1 bg-background" contentContainerClassName="w-full self-center px-5 pt-safe-offset-2 pb-safe-offset-4 gap-6 lg:max-w-4xl lg:px-10 lg:py-8" bottomOffset={24}>
      <View className="flex-row items-center justify-between">
        <Pressable onPress={() => router.back()} accessibilityLabel="Back">
          <View className="size-11 items-center justify-center rounded-full bg-mint">
            <Icon sf="chevron.left" ion="arrow-back" size={18} color={Palette.hero} />
          </View>
        </Pressable>
        <DemoBadge onLight />
      </View>
      <Text className="text-3xl font-bold text-foreground">Settings</Text>

      <Section title="Shop">
        <Card>
          <View className="gap-2">
            <Text className="text-md font-semibold text-foreground">Shop name</Text>
            <TextInput
              value={name}
              onChangeText={setName}
              onEndEditing={saveName}
              onBlur={saveName}
              maxLength={MAX_SHOP_NAME}
              className="h-12 rounded-xl border border-border bg-background px-3 text-md leading-none text-foreground"
            />
            {nameError ? <Text className="text-xs text-pepper">{nameError}</Text> : null}
            <Text className="pt-2 text-md font-semibold text-foreground">Currency</Text>
            <Segmented values={CURRENCIES} value={(CURRENCIES.find((c) => c === s.currency) ?? '₦') as (typeof CURRENCIES)[number]} onChange={s.setCurrency} />
          </View>
        </Card>
      </Section>

      <Section title="Products">
        <Card list>
          {s.products.map((p) => (
            <PriceRow key={p.id} product={p} currency={s.currency} />
          ))}
        </Card>
      </Section>

      <Section title="Data">
        <Card list>
          <ListRow
            title="Data mode"
            subtitle={API_MODE === 'mock' ? 'Demo data: 28 days of example sales' : `Live server: ${API_BASE_URL || 'no address set'}`}
            right={<Text className={`text-md font-bold ${API_MODE === 'mock' ? 'text-mango-ink' : 'text-accent'}`}>{API_MODE === 'mock' ? 'Demo' : 'Live'}</Text>}
          />
          <ListRow title="Last saved from server" right={<Text className="text-md text-muted">{s.lastSyncedAt ? `${formatDay(s.lastSyncedAt.slice(0, 10))}, ${formatTime(s.lastSyncedAt)}` : 'Not yet'}</Text>} />
          <ListRow
            title="Waiting to send"
            subtitle="Saved on this phone, sent when you are back online"
            right={<Text className="text-md font-semibold text-foreground">{s.outbox.length}</Text>}
            onPress={() => router.push('/sync' as Href)}
          />
        </Card>
      </Section>

      <Section title="Privacy">
        <Card>
          <Text className="text-md text-foreground">
          ShelfSense keeps a local copy of your shop’s counts, cards and outcomes so you can keep working offline. Changes wait on this device until they sync. Live shop data is sent only to the ShelfSense server for your approved account.
          </Text>
        </Card>
      </Section>

      <Section title="Account">
        <Card list>
          <View className="gap-3 py-2">
            <View className="gap-0.5">
              <Text className="text-md font-semibold text-foreground">Sign out</Text>
              <Text className="text-xs text-muted">
                {s.outbox.length
                  ? `${s.outbox.length} unsynced change${s.outbox.length === 1 ? '' : 's'} will be removed from this device`
                  : API_MODE === 'mock'
                    ? 'You will need your demo PIN to open the shop again'
                    : 'Clear this device and sign in again'}
              </Text>
            </View>
            <PillButton
              label="Sign out"
              tone="solid"
              arrow={false}
              onPress={() =>
                confirmDelete({
                  title: 'Sign out and clear this device?',
                  message: s.outbox.length
                    ? 'Your unsynced changes will be removed from this device. Sign in again to load the shop from the server.'
                    : 'This removes the cached shop data and session from this device.',
                  confirmLabel: 'Sign out',
                  onConfirm: () => void s.signOut(),
                })
              }
            />
          </View>
          {API_MODE === 'mock' ? (
            <ListRow
              title="Reset demo data"
              subtitle="Start again with fresh example history"
              onPress={() =>
                confirmDelete({
                  title: 'Reset demo data?',
                  message: 'All counts, cards and ratings on this phone are replaced with fresh example data.',
                  confirmLabel: 'Reset',
                  onConfirm: () => {
                    void s.resetDemo();
                    router.back();
                  },
                })
              }
            />
          ) : null}
        </Card>
      </Section>
    </KeyboardAwareScrollView>
  );
}
