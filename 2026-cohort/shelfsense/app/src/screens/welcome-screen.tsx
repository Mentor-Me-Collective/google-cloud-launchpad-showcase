import * as Google from 'expo-auth-session/providers/google';
import { useEffect, useState } from 'react';
import { ActivityIndicator, Platform, Text, TextInput, View } from 'react-native';
import { KeyboardAwareScrollView } from 'react-native-keyboard-controller';

import { HeroBand } from '@/components/hero-band';
import { Pressable } from '@/components/pressable';
import { Palette } from '@/constants/theme';
import { API_MODE } from '@/services/api';
import { useShopStore } from '@/store/shop-store';
import { MAX_SHOP_NAME, validatePin, validateShopName } from '@/utils/validation';

export function WelcomeScreen() {
  const account = useShopStore((s) => s.account);
  const errorMessage = useShopStore((s) => s.error);
  const createAccount = useShopStore((s) => s.createAccount);
  const signIn = useShopStore((s) => s.signIn);
  const clearError = useShopStore((s) => s.clearError);
  const [shopName, setShopName] = useState(account?.shopName ?? '');
  const [email, setEmail] = useState('owner@example.com');
  const [pin, setPin] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [working, setWorking] = useState(false);
  const returning = Boolean(account);
  const mockMode = API_MODE === 'mock';
  const localAuth = API_MODE === 'live' && process.env.EXPO_PUBLIC_LOCAL_AUTH === 'true';

  async function submitDemo() {
    setError(null);
    clearError();
    const problem = (returning ? null : validateShopName(shopName)) ?? validatePin(pin);
    if (problem) {
      setError(problem);
      return;
    }
    setWorking(true);
    if (returning) {
      const ok = await signIn(pin);
      setWorking(false);
      if (!ok) {
        setPin('');
        setError('That PIN is not right. Try again.');
      }
      return;
    }
    await createAccount(shopName, pin);
    setWorking(false);
  }

  return (
    <KeyboardAwareScrollView className="flex-1 bg-background" contentContainerClassName="pb-safe-offset-4 gap-6 lg:min-h-screen lg:flex-row lg:items-center lg:gap-0" bottomOffset={24}>
      <HeroBand art="home" desktopWelcome>
        <Text className="pt-2 text-title font-bold text-white lg:text-5xl">ShelfSense</Text>
        <Text className="text-md text-white/85">Less waste. More money. Every morning.</Text>
      </HeroBand>

      <View className="gap-5 px-5 lg:flex-1 lg:px-14 lg:py-12">
        <View className="gap-1">
          <Text className="text-xl font-bold text-foreground">{mockMode ? (returning ? `Welcome back, ${account?.shopName}` : 'Set up your demo shop') : 'Sign in to ShelfSense'}</Text>
          <Text className="text-md text-muted">
            {mockMode
              ? returning
                ? 'Enter your 4-digit demo PIN.'
                : 'Create a local demo shop with a 4-digit PIN.'
              : localAuth ? 'Local development sign-in. No Google or cloud account is required.' : 'Sign in with an approved Google account.'}
          </Text>
        </View>

        {mockMode && !returning ? (
          <View className="gap-1.5">
            <Text className="text-md font-semibold text-foreground">Shop name</Text>
            <TextInput
              value={shopName}
              onChangeText={setShopName}
              maxLength={MAX_SHOP_NAME}
              placeholder="e.g. Funmi Provisions"
              placeholderTextColor={Palette.muted}
              autoCapitalize="words"
              className="h-13 rounded-2xl border border-border bg-white px-4 text-base leading-none text-foreground"
            />
          </View>
        ) : null}

        {mockMode ? (
          <View className="gap-1.5">
            <Text className="text-md font-semibold text-foreground">{returning ? 'PIN' : 'Choose a 4-digit PIN'}</Text>
            <TextInput
              value={pin}
              onChangeText={(v) => setPin(v.replace(/\D/g, '').slice(0, 4))}
              keyboardType="number-pad"
              secureTextEntry
              maxLength={4}
              placeholder="• • • •"
              placeholderTextColor={Palette.muted}
              className="h-13 rounded-2xl border border-border bg-white px-4 text-2xl leading-none tracking-widest text-foreground"
            />
            <Text className="text-xs text-muted">Demo-only PIN; it does not authorize access to the live API.</Text>
          </View>
        ) : null}

        {mockMode ? (
          <>
            {error || errorMessage ? <Text className="text-md font-semibold text-pepper">{error ?? errorMessage}</Text> : null}
            <Pressable
              onPress={() => void submitDemo()}
              isDisabled={working}
              accessibilityRole="button"
              accessibilityLabel="Open demo shop"
            >
              <View className="h-14 flex-row items-center justify-center gap-2 rounded-full bg-accent">
                {working ? <ActivityIndicator color={Palette.white} /> : null}
                <Text className="text-base font-bold text-white">Open demo shop</Text>
              </View>
            </Pressable>
            <DemoAccountButton working={working} onStart={() => { setError(null); clearError(); }} />
          </>
        ) : localAuth ? (
          <LocalSignInAction email={email} onEmailChange={setEmail} errorMessage={errorMessage} />
        ) : (
          <GoogleSignInAction errorMessage={errorMessage} />
        )}
      </View>
    </KeyboardAwareScrollView>
  );
}

function LocalSignInAction({ email, onEmailChange, errorMessage }: { email: string; onEmailChange: (value: string) => void; errorMessage: string | null }) {
  const signInLocal = useShopStore((s) => s.signInLocal);
  const registerLocal = useShopStore((s) => s.registerLocal);
  const clearError = useShopStore((s) => s.clearError);
  const [working, setWorking] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [createMode, setCreateMode] = useState(false);
  const [shopName, setShopName] = useState('My Shop');

  async function submit() {
    setError(null);
    clearError();
    if (!email.trim().includes('@')) {
      setError('Enter a valid email address.');
      return;
    }
    if (createMode && !shopName.trim()) {
      setError('Enter a shop name.');
      return;
    }
    setWorking(true);
    const ok = createMode ? await registerLocal(email.trim(), shopName.trim()) : await signInLocal(email.trim());
    setWorking(false);
    if (!ok) setError(createMode ? 'Could not create this local shop.' : 'That email is not on the local allow-list.');
  }

  return (
    <>
      <View className="gap-1.5">
        <Text className="text-md font-semibold text-foreground">Local email</Text>
        <TextInput value={email} onChangeText={onEmailChange} autoCapitalize="none" keyboardType="email-address" className="h-13 rounded-2xl border border-border bg-white px-4 text-base leading-none text-foreground" />
      </View>
      {createMode ? (
        <View className="gap-1.5">
          <Text className="text-md font-semibold text-foreground">Shop name</Text>
          <TextInput value={shopName} onChangeText={setShopName} maxLength={MAX_SHOP_NAME} autoCapitalize="words" className="h-13 rounded-2xl border border-border bg-white px-4 text-base leading-none text-foreground" />
        </View>
      ) : null}
      {error || errorMessage ? <Text className="text-md font-semibold text-pepper">{error ?? errorMessage}</Text> : null}
      <Pressable onPress={() => void submit()} isDisabled={working} accessibilityRole="button" accessibilityLabel={createMode ? 'Create local shop' : 'Sign in locally'}>
        <View className="h-14 flex-row items-center justify-center gap-2 rounded-full bg-accent">
          {working ? <ActivityIndicator color={Palette.white} /> : null}
          <Text className="text-base font-bold text-white">{createMode ? 'Create fresh local shop' : 'Sign in locally'}</Text>
        </View>
      </Pressable>
      <Pressable onPress={() => { setCreateMode(!createMode); setError(null); clearError(); }} accessibilityLabel={createMode ? 'Use existing local shop' : 'Create a fresh local shop'}>
        <Text className="text-center text-md font-semibold text-accent">{createMode ? 'Use an existing local shop' : 'Create a fresh local shop'}</Text>
      </Pressable>
      <DemoAccountButton working={working} onStart={() => { setError(null); clearError(); }} />
      <Text className="text-center text-xs text-muted">Local auth is for development only and is disabled in deployed environments.</Text>
    </>
  );
}

function GoogleSignInAction({ errorMessage }: { errorMessage: string | null }) {
  const clearError = useShopStore((s) => s.clearError);
  const webClientId = process.env.EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID;
  const iosClientId = process.env.EXPO_PUBLIC_GOOGLE_IOS_CLIENT_ID;
  const androidClientId = process.env.EXPO_PUBLIC_GOOGLE_ANDROID_CLIENT_ID;
  const configured = Platform.OS === 'web' ? webClientId : Platform.OS === 'ios' ? iosClientId : androidClientId;

  return (
    <View className="gap-3">
      {configured ? (
        <ConfiguredGoogleSignInAction errorMessage={errorMessage} onClearError={clearError} />
      ) : (
        <View className="gap-1.5 rounded-2xl border border-border bg-white p-4">
          <Text className="text-center text-sm font-semibold text-foreground">Google sign-in is not configured.</Text>
          <Text className="text-center text-xs text-muted">You can still try ShelfSense with the instant demo account below.</Text>
        </View>
      )}
      <DemoAccountButton working={false} onStart={clearError} />
    </View>
  );
}

function ConfiguredGoogleSignInAction({
  errorMessage,
  onClearError,
}: {
  errorMessage: string | null;
  onClearError: () => void;
}) {
  const signInGoogle = useShopStore((s) => s.signInGoogle);
  const [request, response, promptAsync] = Google.useIdTokenAuthRequest({
    webClientId: process.env.EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID,
    iosClientId: process.env.EXPO_PUBLIC_GOOGLE_IOS_CLIENT_ID,
    androidClientId: process.env.EXPO_PUBLIC_GOOGLE_ANDROID_CLIENT_ID,
  });
  const [error, setError] = useState<string | null>(null);
  const [working, setWorking] = useState(false);

  useEffect(() => {
    if (!response) return;
    if (response.type !== 'success') {
      if (response.type === 'error') setError('Google sign-in failed. Try again.');
      setWorking(false);
      return;
    }
    const idToken = response.params.id_token;
    if (!idToken) {
      setError('Google did not return an ID token. Check the OAuth client configuration.');
      setWorking(false);
      return;
    }
    setWorking(true);
    void signInGoogle(idToken).finally(() => setWorking(false));
  }, [response, signInGoogle]);

  async function beginGoogleSignIn() {
    setError(null);
    onClearError();
    if (!request) {
      setError('Google sign-in is not ready. Check the client IDs and try again.');
      return;
    }
    setWorking(true);
    try {
      await promptAsync();
    } catch {
      setError('Could not open Google sign-in. Check your connection and try again.');
      setWorking(false);
    }
  }

  return (
    <>
      {error || errorMessage ? <Text className="text-md font-semibold text-pepper">{error ?? errorMessage}</Text> : null}
      <Pressable
        onPress={() => void beginGoogleSignIn()}
        isDisabled={working || !request}
        accessibilityRole="button"
        accessibilityLabel="Sign in with Google"
      >
        <View className="h-14 flex-row items-center justify-center gap-2 rounded-full bg-accent">
          {working ? <ActivityIndicator color={Palette.white} /> : null}
          <Text className="text-base font-bold text-white">Continue with Google</Text>
        </View>
      </Pressable>
      <Text className="text-center text-xs text-muted">
        After sign-in, this device can use cached data offline for up to 30 days. Changes sync when you reconnect.
      </Text>
    </>
  );
}

function DemoAccountButton({ working, onStart }: { working: boolean; onStart: () => void }) {
  const signInDemo = useShopStore((s) => s.signInDemo);
  const [loading, setLoading] = useState(false);

  async function handleDemo() {
    onStart();
    setLoading(true);
    await signInDemo();
    setLoading(false);
  }

  return (
    <View className="gap-2.5 pt-2">
      <View className="flex-row items-center gap-3">
        <View className="h-px flex-1 bg-border" />
        <Text className="text-2xs font-bold uppercase tracking-wider text-muted">or try without account</Text>
        <View className="h-px flex-1 bg-border" />
      </View>
      <Pressable
        onPress={() => void handleDemo()}
        isDisabled={working || loading}
        accessibilityRole="button"
        accessibilityLabel="Try Demo Account"
      >
        <View className="h-13 flex-row items-center justify-center gap-2 rounded-full border-2 border-accent bg-accent/5">
          {loading ? <ActivityIndicator color={Palette.hero} /> : null}
          <Text className="text-base font-bold text-accent">Try Demo Account</Text>
        </View>
      </Pressable>
      <Text className="text-center text-xs text-muted">
        Instant access with pre-loaded demo inventory, action cards, and metrics.
      </Text>
    </View>
  );
}
