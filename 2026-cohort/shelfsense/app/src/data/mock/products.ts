import type { Product, ProductKey } from '@/types/models';

/** The five core perishables of a Lagos neighbourhood shop, priced in naira (late 2026). */
export const MOCK_PRODUCTS: Product[] = [
  {
    id: 'p-bread',
    name: 'Agege bread',
    unit: 'loaf',
    unitPlural: 'loaves',
    pack: 'Large sliced loaf',
    unitCost: 1200,
    shelfLifeDays: 4,
    unitWeightKg: 0.5,
    image: 'bread',
  },
  {
    id: 'p-tomatoes',
    name: 'Tomatoes',
    unit: 'kg',
    unitPlural: 'kg',
    pack: 'Sold by the kg',
    unitCost: 1800,
    shelfLifeDays: 6,
    unitWeightKg: 1,
    image: 'tomatoes',
  },
  {
    id: 'p-milk',
    name: 'Fresh milk',
    unit: 'carton',
    unitPlural: 'cartons',
    pack: '1 L carton',
    unitCost: 2200,
    shelfLifeDays: 7,
    unitWeightKg: 1,
    image: 'milk',
  },
  {
    id: 'p-yoghurt',
    name: 'Yoghurt',
    unit: 'cup',
    unitPlural: 'cups',
    pack: '315 ml strawberry cup',
    unitCost: 900,
    shelfLifeDays: 10,
    unitWeightKg: 0.33,
    image: 'yoghurt',
  },
  {
    id: 'p-eggs',
    name: 'Eggs',
    unit: 'crate',
    unitPlural: 'crates',
    pack: 'Crate of 30',
    unitCost: 5500,
    shelfLifeDays: 21,
    unitWeightKg: 1.8,
    image: 'eggs',
  },
];

/** Typical weekday units sold per product, and how much a by-feel order wastes (share of demand). */
export const DEMAND_PROFILE: Record<ProductKey, { base: number; baselineWasteRate: number }> = {
  bread: { base: 4.5, baselineWasteRate: 0.16 },
  tomatoes: { base: 9, baselineWasteRate: 0.24 },
  milk: { base: 10, baselineWasteRate: 0.09 },
  yoghurt: { base: 14, baselineWasteRate: 0.11 },
  eggs: { base: 3, baselineWasteRate: 0.05 },
};

/**
 * Weekday multipliers (0 = Sunday). Saturday is market day; Sunday mornings are quiet
 * except for bread, which goes with breakfast after church.
 */
export function weekdayFactor(key: ProductKey, weekday: number): number {
  if (weekday === 6) return 1.3;
  if (weekday === 5) return 1.15;
  if (weekday === 0) return key === 'bread' ? 1.1 : 0.8;
  return 1;
}
