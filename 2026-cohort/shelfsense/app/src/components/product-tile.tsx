import { View } from 'react-native';

import { Image } from '@/components/image';
import type { ProductKey } from '@/types/models';

const TILES: Record<ProductKey, number> = {
  bread: require('@/assets/images/products/bread.jpg'),
  tomatoes: require('@/assets/images/products/tomatoes.png'),
  milk: require('@/assets/images/products/milk.png'),
  yoghurt: require('@/assets/images/products/yoghurt.jpg'),
  eggs: require('@/assets/images/products/eggs.png'),
};

const SIZES = { sm: 'size-9 rounded-lg', md: 'size-12 rounded-xl', lg: 'size-14 rounded-2xl' } as const;

/** The illustrated product tile cut from the picked design. */
export function ProductTile({ image, size = 'md' }: { image: ProductKey; size?: keyof typeof SIZES }) {
  return (
    <View className={`${SIZES[size]} overflow-hidden`}>
      <Image source={TILES[image]} className="size-full" contentFit="cover" />
    </View>
  );
}
