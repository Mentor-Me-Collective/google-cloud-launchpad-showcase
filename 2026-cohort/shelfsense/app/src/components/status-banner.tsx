import { Text, View } from 'react-native';

import { Icon } from '@/components/icon';
import { PillButton } from '@/components/pill-button';
import { Palette } from '@/constants/theme';

/** Shown when the server can't be reached: the screen keeps the last saved data underneath. */
export function ErrorBanner({ message, onRetry }: { message: string; onRetry: () => void }) {
  return (
    <View className="flex-row items-center gap-3 rounded-2xl border border-pepper/30 bg-pepper-soft p-3">
      <Icon sf="wifi.exclamationmark" ion="cloud-offline" size={18} color={Palette.pepper} />
      <View className="flex-1 gap-0.5">
        <Text className="text-md font-semibold text-foreground">{message}</Text>
        <Text className="text-xs text-muted">Showing your last saved data.</Text>
      </View>
      <PillButton label="Retry" tone="solid" arrow={false} onPress={onRetry} />
    </View>
  );
}

/** A non-alarming status for offline-first work; changes remain on the device until sync. */
export function SyncStatusBanner({
  isOnline,
  pendingCount,
  onRetry,
  onDetails,
}: {
  isOnline: boolean;
  pendingCount: number;
  onRetry: () => void;
  onDetails?: () => void;
}) {
  if (isOnline && pendingCount === 0) return null;
  const waiting = pendingCount === 1 ? '1 change is waiting to sync.' : `${pendingCount} changes are waiting to sync.`;
  const title = isOnline ? waiting : pendingCount ? `Offline. ${waiting}` : 'Offline. Your saved data is still available.';
  return (
    <View className="flex-row items-center gap-3 rounded-2xl border border-mango/40 bg-mango-soft p-3">
      <Icon sf={isOnline ? 'arrow.triangle.2.circlepath' : 'wifi.slash'} ion={isOnline ? 'sync' : 'cloud-offline'} size={18} color={Palette.mangoInk} />
      <View className="flex-1 gap-0.5">
        <Text className="text-md font-semibold text-foreground">{title}</Text>
        <Text className="text-xs text-muted">{isOnline ? 'We will retry safely. Nothing will be sent twice.' : 'Recommendations need a connection.'}</Text>
      </View>
      <View className="items-end gap-1">
        {isOnline && pendingCount > 0 ? <PillButton label="Sync" tone="solid" arrow={false} onPress={onRetry} /> : null}
        {pendingCount > 0 && onDetails ? <PillButton label="Details" tone="ghost" arrow={false} onPress={onDetails} /> : null}
      </View>
    </View>
  );
}
