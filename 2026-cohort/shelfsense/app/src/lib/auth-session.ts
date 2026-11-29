import { Platform } from 'react-native';
import * as SecureStore from 'expo-secure-store';

const SESSION_KEY = 'shelfsense.auth-session.v1';

export interface CachedAuthSession {
  token: string;
  expiresAt: string;
  user: {
    email: string;
    shopId: string;
    shopName: string;
  };
}

export async function readAuthSession(): Promise<CachedAuthSession | null> {
  const raw =
    Platform.OS === 'web'
      ? globalThis.sessionStorage?.getItem(SESSION_KEY) ?? null
      : await SecureStore.getItemAsync(SESSION_KEY);
  if (!raw) return null;
  try {
    const parsed: unknown = JSON.parse(raw);
    if (
      typeof parsed === 'object' &&
      parsed !== null &&
      'token' in parsed &&
      typeof parsed.token === 'string' &&
      'expiresAt' in parsed &&
      typeof parsed.expiresAt === 'string' &&
      'user' in parsed &&
      typeof parsed.user === 'object' &&
      parsed.user !== null &&
      'email' in parsed.user &&
      typeof parsed.user.email === 'string' &&
      'shopId' in parsed.user &&
      typeof parsed.user.shopId === 'string' &&
      'shopName' in parsed.user &&
      typeof parsed.user.shopName === 'string'
    ) {
      return parsed as CachedAuthSession;
    }
  } catch {
    await clearAuthSession();
  }
  await clearAuthSession();
  return null;
}

export async function writeAuthSession(session: CachedAuthSession): Promise<void> {
  const value = JSON.stringify(session);
  if (Platform.OS === 'web') {
    globalThis.sessionStorage?.setItem(SESSION_KEY, value);
    return;
  }
  await SecureStore.setItemAsync(SESSION_KEY, value, {
    keychainAccessible: SecureStore.WHEN_UNLOCKED_THIS_DEVICE_ONLY,
  });
}

export async function clearAuthSession(): Promise<void> {
  if (Platform.OS === 'web') {
    globalThis.sessionStorage?.removeItem(SESSION_KEY);
    return;
  }
  await SecureStore.deleteItemAsync(SESSION_KEY);
}
