import { Text, View } from 'react-native';
import Animated, { useAnimatedStyle, type SharedValue } from 'react-native-reanimated';

import { Icon } from '@/components/icon';
import { ProductTile } from '@/components/product-tile';
import { Palette } from '@/constants/theme';
import { formatUnits } from '@/lib/format';
import { actionTitle } from '@/store/activity';
import type { ActionCard, CardAction, Product } from '@/types/models';

/** Colour code per action: amber = act soon, red = expiring today, green = calm, blue = buy. */
export function actionTheme(card: ActionCard, expiresToday: boolean) {
  if (card.action === 'DISCOUNT' && expiresToday) return { box: 'bg-pepper-soft border-pepper', chip: 'bg-pepper', label: 'SELL TODAY' };
  if (card.action === 'DISCOUNT') return { box: 'bg-mango-soft border-mango', chip: 'bg-mango', label: 'DISCOUNT' };
  if (card.action === 'MOVE_TO_FRONT') return { box: 'bg-mango-soft border-mango', chip: 'bg-mango', label: 'MOVE TO FRONT' };
  if (card.action === 'ORDER') return { box: 'bg-sky-soft border-sky', chip: 'bg-sky', label: 'ORDER' };
  return { box: 'bg-mint border-mint-strong', chip: 'bg-accent', label: 'HOLD' };
}

const ACTION_ICON: Record<CardAction, { sf: 'cart.fill' | 'tag.fill' | 'arrow.up.to.line' | 'hand.raised.fill'; ion: 'cart' | 'pricetag' | 'arrow-up' | 'hand-left' }> = {
  ORDER: { sf: 'cart.fill', ion: 'cart' },
  DISCOUNT: { sf: 'tag.fill', ion: 'pricetag' },
  MOVE_TO_FRONT: { sf: 'arrow.up.to.line', ion: 'arrow-up' },
  HOLD: { sf: 'hand.raised.fill', ion: 'hand-left' },
};

const CONFIDENCE_DOTS = { High: 3, Medium: 2, Low: 1 } as const;

export function ActionCardView({
  card,
  product,
  expiresToday,
  stampLabel,
  stampOpacity,
  stampScale,
}: {
  card: ActionCard;
  product: Product;
  expiresToday: boolean;
  stampLabel?: string;
  stampOpacity?: SharedValue<number>;
  stampScale?: SharedValue<number>;
}) {
  const theme = actionTheme(card, expiresToday);
  const icon = ACTION_ICON[card.action];
  const dots = CONFIDENCE_DOTS[card.confidence];

  return (
    <View className={`gap-4 rounded-3xl border-2 px-5 py-5 ${theme.box}`}>
      <View className="flex-row items-center gap-3">
        <ProductTile image={product.image} size="lg" />
        <View className="flex-1 gap-1">
          <Text className="text-base font-bold text-foreground">{product.name}</Text>
          <View className={`flex-row items-center gap-1 self-start rounded-md px-2 py-0.5 ${theme.chip}`}>
            <Icon sf={icon.sf} ion={icon.ion} size={11} color={Palette.white} />
            <Text className="text-2xs font-bold text-white">{theme.label}</Text>
          </View>
        </View>
      </View>

      <Text className="text-3xl font-extrabold text-foreground">{actionTitle(card.action, product, card.quantity, card.discountPct)}</Text>
      <Text className="text-md text-foreground">{card.reason}</Text>
      {card.reasonSource === 'nvidia' ? <Text className="text-xs font-semibold text-accent">AI reason</Text> : null}
      {card.quantity !== undefined ? (
        <Text className="text-md font-semibold text-accent">
          Recommended order: {formatUnits(card.quantity, product)} before the next delivery.
        </Text>
      ) : null}

      <View className="flex-row gap-2">
        {[
          { label: 'FORECAST', value: `${Math.round(card.forecast ?? 0)} ${product.unitPlural}` },
          { label: 'ON HAND', value: `${card.unitsOnHand ?? 0} ${product.unitPlural}` },
          { label: 'EXPIRY', value: `${card.daysToExpiry ?? 0} days` },
        ].map((item) => (
          <View key={item.label} className="flex-1 gap-1 rounded-2xl bg-white/80 px-3 py-2.5">
            <Text className="text-2xs font-semibold text-muted">{item.label}</Text>
            <Text className="text-xs font-bold text-foreground" numberOfLines={1}>{item.value}</Text>
          </View>
        ))}
      </View>

      <View className="flex-row gap-3">
        <View className="flex-1 gap-1 rounded-2xl bg-white/80 px-3 py-2.5">
          <Text className="text-2xs font-semibold text-muted">HOW SURE</Text>
          <View className="flex-row items-center gap-1.5">
            {[1, 2, 3].map((i) => (
              <View key={i} className={`size-2 rounded-full ${i <= dots ? 'bg-accent' : 'bg-border'}`} />
            ))}
            <Text className="text-md font-bold text-foreground">{card.confidence}</Text>
          </View>
        </View>
        <View className="flex-1 gap-1 rounded-2xl bg-white/80 px-3 py-2.5">
          <Text className="text-2xs font-semibold text-muted">IF YOU DO NOTHING</Text>
          <Text className={`text-md font-bold ${card.expectedWasteIfNothing > 0 ? 'text-pepper' : 'text-accent'}`}>
            {card.expectedWasteIfNothing > 0 ? `${formatUnits(card.expectedWasteIfNothing, product)} wasted` : 'No waste expected'}
          </Text>
        </View>
      </View>

      {stampOpacity && stampScale ? <Stamp label={stampLabel ?? ''} opacity={stampOpacity} scale={stampScale} /> : null}
    </View>
  );
}

/** The green "APPROVED" seal that presses onto the card (the app's signature moment). */
function Stamp({ label, opacity, scale }: { label: string; opacity: SharedValue<number>; scale: SharedValue<number> }) {
  const style = useAnimatedStyle(() => ({
    opacity: opacity.get(),
    transform: [{ scale: scale.get() }, { rotate: '-12deg' }],
  }));
  return (
    <Animated.View pointerEvents="none" style={style} className="absolute inset-0 items-center justify-center">
      <View className="rounded-2xl border-4 border-accent bg-white/90 px-5 py-2">
        <Text className="text-3xl font-black tracking-widest text-accent">{label}</Text>
      </View>
    </Animated.View>
  );
}
