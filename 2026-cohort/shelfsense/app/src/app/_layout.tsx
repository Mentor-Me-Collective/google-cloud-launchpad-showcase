import '@/global.css';

import { useEffect } from 'react';
import * as Network from 'expo-network';
import { DefaultTheme, Stack, ThemeProvider } from 'expo-router';
import { HeroUINativeProvider } from 'heroui-native';
import { GestureHandlerRootView } from 'react-native-gesture-handler';
import { KeyboardProvider } from 'react-native-keyboard-controller';
import { Platform } from 'react-native';
import * as WebBrowser from 'expo-web-browser';

import { ThemeSwitchHost } from '@/components/theme-switch-host';
import { useShopStore } from '@/store/shop-store';
import { WelcomeScreen } from '@/screens/welcome-screen';
import { hideExpoDeveloperUi } from '@/lib/dev-menu';

// Expo's floating gear and developer menu belong to whoever is debugging Expo, not to
// the person looking at their own app. See src/lib/dev-menu.ts for why this is JS and
// not an app.json plugin option.
hideExpoDeveloperUi();

if (Platform.OS === 'web') {
  WebBrowser.maybeCompleteAuthSession();
}

// ShelfSense is light-only (app.json userInterfaceStyle). Color scheme note kept from the starter:
// Color scheme is driven by app.json `userInterfaceStyle` (automatic / light / dark) —
// set by the design system at lock time. Uniwind follows the system color scheme by
// default (adaptive themes), so the HeroUI/Uniwind design tokens switch light/dark on
// their own; we only mirror it into React Navigation's theme here.
//
// KeyboardProvider (react-native-keyboard-controller) is mounted once at the root so any
// screen can use KeyboardAwareScrollView / keyboard hooks for proper form handling — this
// is the keyboard library the design system mandates over RN's KeyboardAvoidingView. It is
// pre-baked into the scaffold (along with MMKV for persistence and Skia for charts) so the
// native module set is fixed up front and screen work hot-reloads without a native rebuild.
export default function RootLayout() {
  const signedIn = useShopStore((s) => s.token !== null);
  const authReady = useShopStore((s) => s.authReady);
  const restoreSession = useShopStore((s) => s.restoreSession);
  const bootstrap = useShopStore((s) => s.bootstrap);
  const setOnline = useShopStore((s) => s.setOnline);
  const token = useShopStore((s) => s.token);

  useEffect(() => {
    void restoreSession();
  }, [restoreSession]);

  useEffect(() => {
    if (authReady && signedIn) void bootstrap();
  }, [authReady, signedIn, token, bootstrap]);

  useEffect(() => {
    const subscription = Network.addNetworkStateListener((state) => {
      const online = state.isConnected === true && state.isInternetReachable !== false;
      setOnline(online);
      if (online && useShopStore.getState().token) void bootstrap();
    });
    return () => subscription.remove();
  }, [bootstrap, setOnline]);

  if (!authReady) return null;

  return (
    <GestureHandlerRootView style={{ flex: 1 }}>
      <KeyboardProvider>
        <HeroUINativeProvider>
          <ThemeProvider value={DefaultTheme}>
            <ThemeSwitchHost>
              {signedIn ? <Stack screenOptions={{ headerShown: false }} /> : <WelcomeScreen />}
            </ThemeSwitchHost>
          </ThemeProvider>
        </HeroUINativeProvider>
      </KeyboardProvider>
    </GestureHandlerRootView>
  );
}
