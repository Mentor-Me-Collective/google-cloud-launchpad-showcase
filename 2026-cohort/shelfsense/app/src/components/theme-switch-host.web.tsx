import { createContext, use } from 'react';
import { View } from 'react-native';
import { Uniwind } from 'uniwind';
import { router } from 'expo-router';

import { SyncStatusBanner } from '@/components/status-banner';
import { useShopStore } from '@/store/shop-store';

export type ThemeChoice = 'light' | 'dark' | 'system';

interface SwitchOrigin {
  x: number;
  y: number;
}

type ThemeSwitchFn = (next: ThemeChoice, origin?: SwitchOrigin) => void;

const ThemeSwitchContext = createContext<ThemeSwitchFn | null>(null);

export const useThemeSwitch = (): ThemeSwitchFn => {
  const fn = use(ThemeSwitchContext);
  return fn ?? ((next) => Uniwind.setTheme(next));
};

export function ThemeSwitchHost({ children }: { children: React.ReactNode }) {
  const token = useShopStore((s) => s.token);
  const isOnline = useShopStore((s) => s.isOnline);
  const pendingCount = useShopStore((s) => s.outbox.length);
  const bootstrap = useShopStore((s) => s.bootstrap);
  return (
    <ThemeSwitchContext.Provider value={(next) => Uniwind.setTheme(next)}>
      <View style={{ flex: 1 }}>
        {children}
        {token && (!isOnline || pendingCount > 0) ? (
          <View pointerEvents="box-none" style={{ position: 'absolute', top: 48, left: 12, right: 12, zIndex: 100 }}>
            <SyncStatusBanner isOnline={isOnline} pendingCount={pendingCount} onRetry={() => void bootstrap()} onDetails={() => router.push('/sync' as never)} />
          </View>
        ) : null}
      </View>
    </ThemeSwitchContext.Provider>
  );
}
