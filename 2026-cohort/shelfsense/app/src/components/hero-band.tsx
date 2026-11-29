import { router } from 'expo-router';
import type { ReactNode } from 'react';
import { Text, View } from 'react-native';

import { Icon } from '@/components/icon';
import { Image } from '@/components/image';
import { Pressable } from '@/components/pressable';
import { Palette } from '@/constants/theme';
import { isMockMode } from '@/services/api';
import { useShopStore } from '@/store/shop-store';

const ART = {
  home: { src: require('@/assets/images/art/hero-home.jpg'), ratio: 403 / 296 },
  stock: { src: require('@/assets/images/art/hero-stock.jpg'), ratio: 428 / 255 },
  impact: { src: require('@/assets/images/art/hero-impact.jpg'), ratio: 478 / 229 },
  history: { src: require('@/assets/images/art/hero-history.jpg'), ratio: 403 / 246 },
} as const;

const ART_WIDTH = { home: '46%', stock: '48%', impact: '52%', history: '44%' } as const;

/** Shown for mock data and the shared synthetic demo shop. */
export function DemoBadge({ onLight }: { onLight?: boolean }) {
  const demoShop = useShopStore((state) => state.account?.shopId === 'shop-demo');
  if (!isMockMode() && !demoShop) return null;
  return (
    <View className={`flex-row items-center gap-1.5 self-start rounded-full px-2.5 py-1 ${onLight ? 'bg-mango-soft' : 'bg-white/15'}`}>
      <View className="size-1.5 rounded-full bg-mango" />
      <Text className={`text-2xs font-semibold ${onLight ? 'text-mango-ink' : 'text-white'}`}>Demo data (synthetic)</Text>
    </View>
  );
}

/**
 * The forest-green header band from the picked design: copy on the left, the shopkeeper
 * illustration (a different pose per tab) bleeding off the right edge.
 */
export function HeroBand({
  art,
  children,
  showSettings,
  desktopWelcome = false,
}: {
  art: keyof typeof ART;
  children: ReactNode;
  showSettings?: boolean;
  desktopWelcome?: boolean;
}) {
  const a = ART[art];
  return (
    <View
      className={`flex-row bg-hero ${
        desktopWelcome
          ? 'lg:my-6 lg:ml-6 lg:min-h-[80vh] lg:flex-1 lg:overflow-hidden lg:rounded-3xl'
          : 'lg:mx-auto lg:mt-6 lg:w-full lg:max-w-7xl lg:overflow-hidden lg:rounded-3xl'
      }`}
    >
      <View className="flex-1 gap-1 pb-5 pl-5 pt-safe-offset-2 lg:pb-9 lg:pl-10 lg:pt-9">
        <View className="flex-row items-center gap-2">
          <DemoBadge />
          {showSettings ? (
            <Pressable onPress={() => router.push('/settings')} accessibilityLabel="Settings">
              <View className="size-7 items-center justify-center rounded-full bg-white/15">
                <Icon sf="gearshape.fill" ion="settings-sharp" size={14} color={Palette.white} />
              </View>
            </Pressable>
          ) : null}
        </View>
        {children}
      </View>
      <View className="self-end" style={{ width: ART_WIDTH[art], aspectRatio: a.ratio }}>
        <Image source={a.src} className="size-full" contentFit="cover" />
      </View>
    </View>
  );
}
