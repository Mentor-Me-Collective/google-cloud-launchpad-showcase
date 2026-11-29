import { Ionicons } from '@expo/vector-icons';
import { SymbolView, type SymbolViewProps } from 'expo-symbols';
import type { ComponentProps } from 'react';

import { Palette } from '@/constants/theme';

/** SF Symbol on iOS, Ionicons fallback on Android and web. */
export function Icon({
  sf,
  ion,
  size = 18,
  color = Palette.ink,
}: {
  sf: SymbolViewProps['name'];
  ion: ComponentProps<typeof Ionicons>['name'];
  size?: number;
  color?: string;
}) {
  return (
    <SymbolView
      name={sf}
      size={size}
      tintColor={color}
      type="monochrome"
      fallback={<Ionicons name={ion} size={size} color={color} />}
    />
  );
}
