import { useState } from 'react';
import Svg, { Circle, Line, Polyline, Rect } from 'react-native-svg';
import { Text, View, type LayoutChangeEvent } from 'react-native';

import { Palette } from '@/constants/theme';

function useWidth() {
  const [width, setWidth] = useState(0);
  return { width, onLayout: (e: LayoutChangeEvent) => setWidth(e.nativeEvent.layout.width) };
}

function Axis({ labels }: { labels: string[] }) {
  return (
    <View className="flex-row justify-between">
      {labels.map((label, index) => (
        <Text key={`${label}-${index}`} className="text-2xs text-muted">
          {label}
        </Text>
      ))}
    </View>
  );
}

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
  const barWidth = values.length === 0 ? 0 : Math.max(2, (width - gap * (values.length - 1)) / values.length);
  const baselinePoints = baseline
    ?.map((value, index) => `${index * (barWidth + gap) + barWidth / 2},${height - (value / max) * height}`)
    .join(' ');

  return (
    <View className="gap-1.5" onLayout={onLayout}>
      <Svg width="100%" height={height}>
        {width > 0
          ? values.map((value, index) => {
              const barHeight = Math.max(2, (value / max) * height);
              return (
                <Rect
                  key={index}
                  x={index * (barWidth + gap)}
                  y={height - barHeight}
                  width={barWidth}
                  height={barHeight}
                  rx={Math.min(3, barWidth / 2)}
                  fill={color}
                  opacity={index === values.length - 1 ? 1 : 0.35 + (0.45 * index) / Math.max(1, values.length)}
                />
              );
            })
          : null}
        {width > 0 && baselinePoints ? (
          <Polyline
            points={baselinePoints}
            fill="none"
            stroke={Palette.ink}
            strokeWidth={1.5}
            strokeDasharray="4 4"
          />
        ) : null}
      </Svg>
      <Axis labels={labels} />
    </View>
  );
}

export function LineChart({
  values,
  color,
  height = 64,
  labels,
}: {
  values: (number | null)[];
  color: string;
  height?: number;
  labels: string[];
}) {
  const { width, onLayout } = useWidth();
  const min = 40;
  const points = values
    .map((value, index) =>
      value === null
        ? null
        : {
            x: values.length < 2 ? width / 2 : (index / (values.length - 1)) * (width - 8) + 4,
            y: height - ((value - min) / (100 - min)) * (height - 8) - 4,
          },
    )
    .filter((point): point is { x: number; y: number } => point !== null);
  const last = points[points.length - 1];

  return (
    <View className="gap-1.5" onLayout={onLayout}>
      <Svg width="100%" height={height}>
        {[100, 75, 50].map((grid) => {
          const y = height - ((grid - min) / (100 - min)) * (height - 8) - 4;
          return <Line key={grid} x1={0} y1={y} x2={width} y2={y} stroke={Palette.border} strokeWidth={1} />;
        })}
        {width > 0 && points.length > 1 ? (
          <Polyline
            points={points.map((point) => `${point.x},${point.y}`).join(' ')}
            fill="none"
            stroke={color}
            strokeWidth={2}
          />
        ) : null}
        {width > 0
          ? points.map((point, index) => (
              <Circle
                key={index}
                cx={point.x}
                cy={point.y}
                r={index === points.length - 1 ? 4 : 2.5}
                fill={color}
              />
            ))
          : null}
        {last ? <Circle cx={last.x} cy={last.y} r={2} fill={Palette.white} /> : null}
      </Svg>
      <Axis labels={labels} />
    </View>
  );
}
