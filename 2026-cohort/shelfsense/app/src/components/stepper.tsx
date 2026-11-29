import { Text, View } from 'react-native';

import { Icon } from '@/components/icon';
import { Pressable } from '@/components/pressable';
import { Palette } from '@/constants/theme';
import { MAX_UNITS } from '@/utils/validation';

/** The mint − value + pill from the design. Never goes below zero or above the max. */
export function Stepper({
  value,
  onChange,
  caption,
  max = MAX_UNITS,
  step = 1,
  compact,
}: {
  value: number;
  onChange: (v: number) => void;
  caption?: string;
  max?: number;
  step?: number;
  compact?: boolean;
}) {
  const btn = compact ? 'size-10' : 'size-11';
  return (
    <View className="items-center gap-1">
      <View className="flex-row items-center rounded-full bg-mint p-0.5">
        <Pressable onPress={() => onChange(Math.max(0, value - step))} isDisabled={value <= 0} accessibilityLabel="Less">
          <View className={`${btn} items-center justify-center rounded-full bg-mint-strong/40 ${value <= 0 ? 'opacity-40' : ''}`}>
            <Icon sf="minus" ion="remove" size={18} color={Palette.hero} />
          </View>
        </Pressable>
        <View className={`${compact ? 'min-w-11' : 'min-w-13'} items-center justify-center bg-white py-1.5`}>
          <Text className={`text-center font-bold tabular-nums text-foreground ${compact ? 'text-lg' : 'text-2xl'}`}>{value}</Text>
        </View>
        <Pressable onPress={() => onChange(Math.min(max, value + step))} isDisabled={value >= max} accessibilityLabel="More">
          <View className={`${btn} items-center justify-center rounded-full bg-mint-strong/40 ${value >= max ? 'opacity-40' : ''}`}>
            <Icon sf="plus" ion="add" size={18} color={Palette.hero} />
          </View>
        </Pressable>
      </View>
      {caption ? <Text className="text-2xs text-muted">{caption}</Text> : null}
    </View>
  );
}
