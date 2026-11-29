import { Canvas, Circle, DashPathEffect, Line, Path, RoundedRect, Skia, vec } from '@shopify/react-native-skia';
import { useState } from 'react';
import { Text, View, type LayoutChangeEvent } from 'react-native';

import { Palette } from '@/constants/theme';

function useWidth() {
  const [width, setWidth] = useState(0);
  return { width, onLayout: (e: LayoutChangeEvent) => setWidth(e.nativeEvent.layout.width) };
}

function Axis({ labels }: { labels: string[] }) {
  return (
    <View className="flex-row justify-between">
      {labels.map((l, i) => (
        <Text key={`${l}-${i}`} className="text-2xs text-muted">
          {l}
        </Text>
      ))}
    </View>
  );
}

/** Bars, the last one in full colour; an optional dashed line marks a baseline per bar. */
export function BarChart({
  values,
  color,
  height = 64,
  labels,
  baseline,
}: {
  values: number[];
  color: string;
  height?: number;
  labels: string[];
  baseline?: number[];
}) {
  const { width, onLayout } = useWidth();
  const max = Math.max(1, ...values, ...(baseline ?? []));
  const gap = values.length > 20 ? 2 : 4;
  const barW = values.length === 0 ? 0 : Math.max(2, (width - gap * (values.length - 1)) / values.length);
  const line = Skia.Path.Make();
  baseline?.forEach((b, i) => {
    const x = i * (barW + gap) + barW / 2;
    const y = height - (b / max) * height;
    if (i === 0) line.moveTo(x, y);
    else line.lineTo(x, y);
  });

  return (
    <View className="gap-1.5" onLayout={onLayout}>
      <Canvas style={{ width: '100%', height }}>
        {width > 0
          ? values.map((v, i) => {
              const h = Math.max(2, (v / max) * height);
              return (
                <RoundedRect
                  key={i}
                  x={i * (barW + gap)}
                  y={height - h}
                  width={barW}
                  height={h}
                  r={Math.min(3, barW / 2)}
                  color={color}
                  opacity={i === values.length - 1 ? 1 : 0.35 + (0.45 * i) / Math.max(1, values.length)}
                />
              );
            })
          : null}
        {width > 0 && baseline ? (
          <Path path={line} color={Palette.ink} style="stroke" strokeWidth={1.5}>
            <DashPathEffect intervals={[4, 4]} />
          </Path>
        ) : null}
      </Canvas>
      <Axis labels={labels} />
    </View>
  );
}

/** A thin line chart for a percentage (0–100), with gridlines at 50/75/100. */
export function LineChart({ values, color, height = 64, labels }: { values: (number | null)[]; color: string; height?: number; labels: string[] }) {
  const { width, onLayout } = useWidth();
  const min = 40;
  const pts = values
    .map((v, i) => (v === null ? null : { x: values.length < 2 ? width / 2 : (i / (values.length - 1)) * (width - 8) + 4, y: height - ((v - min) / (100 - min)) * (height - 8) - 4 }))
    .filter((p): p is { x: number; y: number } => p !== null);
  const path = Skia.Path.Make();
  pts.forEach((p, i) => (i === 0 ? path.moveTo(p.x, p.y) : path.lineTo(p.x, p.y)));
  const last = pts[pts.length - 1];

  return (
    <View className="gap-1.5" onLayout={onLayout}>
      <Canvas style={{ width: '100%', height }}>
        {[100, 75, 50].map((g) => {
          const y = height - ((g - min) / (100 - min)) * (height - 8) - 4;
          return <Line key={g} p1={vec(0, y)} p2={vec(width, y)} color={Palette.border} strokeWidth={1} />;
        })}
        {width > 0 && pts.length > 1 ? <Path path={path} color={color} style="stroke" strokeWidth={2} /> : null}
        {width > 0 ? pts.map((p, i) => <Circle key={i} cx={p.x} cy={p.y} r={i === pts.length - 1 ? 4 : 2.5} color={color} />) : null}
        {last ? <Circle cx={last.x} cy={last.y} r={2} color={Palette.white} /> : null}
      </Canvas>
      <Axis labels={labels} />
    </View>
  );
}
