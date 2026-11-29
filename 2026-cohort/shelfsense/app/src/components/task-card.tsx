import { Text, View } from 'react-native';

import { PillButton } from '@/components/pill-button';
import { ProductTile } from '@/components/product-tile';
import type { ProductKey } from '@/types/models';

export type TaskTone = 'urgent' | 'soon' | 'good' | 'done';

const STATUS_TEXT: Record<TaskTone, string> = {
  urgent: 'text-pepper',
  soon: 'text-mango-ink',
  good: 'text-muted',
  done: 'text-accent',
};

/** One product's task on Home: the amber "URGENT" card from the design, or a calm white one. */
export function TaskCard({
  image,
  title,
  detail,
  status,
  tone,
  actionLabel,
  onPress,
}: {
  image: ProductKey;
  title: string;
  detail: string;
  status: string;
  tone: TaskTone;
  actionLabel: string;
  onPress: () => void;
}) {
  const urgent = tone === 'urgent';
  return (
    <View className={`flex-row items-center gap-3 rounded-2xl border px-3 py-3 ${urgent ? 'border-mango bg-mango-soft' : 'border-border bg-white'}`}>
      <ProductTile image={image} size="lg" />
      <View className="flex-1 gap-0.5">
        {urgent ? (
          <View className="self-start rounded-md bg-pepper px-1.5 py-0.5">
            <Text className="text-2xs font-bold text-white">URGENT</Text>
          </View>
        ) : null}
        <Text className="text-base font-bold text-foreground" numberOfLines={2}>
          {title}
        </Text>
        <Text className="text-md text-foreground" numberOfLines={2}>
          {detail}
        </Text>
        <Text className={`text-xs ${STATUS_TEXT[tone]}`} numberOfLines={2}>
          {status}
        </Text>
      </View>
      <PillButton label={actionLabel} tone={urgent ? 'solid' : 'soft'} onPress={onPress} />
    </View>
  );
}
