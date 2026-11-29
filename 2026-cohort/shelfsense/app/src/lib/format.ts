import type { Product } from '@/types/models';

/** "₦114,830": whole units, thousands separators, no decimals. */
export function formatMoney(amount: number, currency: string): string {
  const rounded = Math.max(0, Math.round(amount));
  const sign = rounded < 0 ? '-' : '';
  // Grouped by hand: Hermes on some Android phones ignores the locale and drops the commas.
  const digits = String(Math.abs(rounded)).replace(/\B(?=(\d{3})+(?!\d))/g, ',');
  return `${sign}${currency}${digits}`;
}

/** "23 kg" or "4.5 kg" */
export function formatKg(kg: number): string {
  const safeKg = Math.max(0, kg);
  const v = safeKg >= 10 ? Math.round(safeKg) : Math.round(safeKg * 10) / 10;
  return `${v} kg`;
}

/** "12 kg", "1 loaf", "14 loaves" */
export function formatUnits(n: number, product: Product): string {
  return `${n} ${n === 1 ? product.unit : product.unitPlural}`;
}

/** One meal is roughly 0.5 kg of food (WRAP convention). */
export function mealsFromKg(kg: number): number {
  return Math.max(0, Math.round(Math.max(0, kg) * 2.4));
}

/** 2.5 kg CO2e per kg of food waste avoided (FAO average for mixed perishables). */
export function co2FromKg(kg: number): number {
  return Math.round(kg * 2.5);
}

/** An average petrol car emits about 0.24 kg CO2e per km. */
export function kmFromCo2(co2: number): number {
  return Math.round(co2 / 0.24);
}

export function pctChange(now: number, before: number): number | null {
  if (before <= 0) return null;
  return Math.round(((now - before) / before) * 100);
}
