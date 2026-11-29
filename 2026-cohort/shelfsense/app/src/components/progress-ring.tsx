import { Canvas, Path, Skia } from '@shopify/react-native-skia';
import type { ReactNode } from 'react';
import { View } from 'react-native';

import { Palette } from '@/constants/theme';

/** A Skia ring that starts at 12 o'clock; the label sits in its centre. */
export function ProgressRing({
  value,
  size = 88,
  stroke = 9,
  color = Palette.hero,
  children,
}: {
  value: number;
  size?: number;
  stroke?: number;
  color?: string;
  children?: ReactNode;
}) {
  const r = (size - stroke) / 2;
  const track = Skia.Path.Make();
  track.addCircle(size / 2, size / 2, r);
  const arc = Skia.Path.Make();
  arc.addArc({ x: stroke / 2, y: stroke / 2, width: size - stroke, height: size - stroke }, -90, 360 * Math.max(0.001, Math.min(1, value)));
  return (
    <View style={{ width: size, height: size }}>
      <Canvas style={{ width: size, height: size }}>
        <Path path={track} style="stroke" strokeWidth={stroke} color={Palette.border} />
        <Path path={arc} style="stroke" strokeWidth={stroke} strokeCap="round" color={color} />
      </Canvas>
      <View className="absolute inset-0 items-center justify-center">{children}</View>
    </View>
  );
}
