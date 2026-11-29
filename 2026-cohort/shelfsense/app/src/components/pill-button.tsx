import { Text, View } from 'react-native';

import { Pressable } from '@/components/pressable';

const TONES = {
  solid: { box: 'bg-accent', text: 'text-white' },
  soft: { box: 'bg-mint', text: 'text-accent' },
  ghost: { box: 'bg-transparent', text: 'text-accent' },
} as const;

/** The rounded pill action from the picked design ("Take action ›", "View ›"). */
export function PillButton({
  label,
  onPress,
  tone = 'soft',
  arrow = true,
  disabled,
}: {
  label: string;
  onPress: () => void;
  tone?: keyof typeof TONES;
  arrow?: boolean;
  disabled?: boolean;
}) {
  const t = TONES[tone];
  return (
    <Pressable onPress={onPress} isDisabled={disabled} accessibilityRole="button" accessibilityLabel={label}>
      <View className={`min-h-9 flex-row items-center gap-1.5 rounded-full px-4 py-1.5 ${t.box} ${disabled ? 'opacity-50' : ''}`}>
        <Text className={`shrink text-sm font-semibold ${t.text}`}>{label}</Text>
        {arrow ? <Text className={`text-lg font-semibold leading-none ${t.text}`}>›</Text> : null}
      </View>
    </Pressable>
  );
}
