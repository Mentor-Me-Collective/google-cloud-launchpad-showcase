import { daysBetween, fromDateKey, toDateKey } from '@/lib/dates';

export const MAX_UNITS = 500;
export const MAX_EXPIRY_DAYS = 60;
export const MAX_SHOP_NAME = 40;
export const MAX_PRICE = 1_000_000;

/** Returns a short problem description, or null when the value is fine. */
export function validateUnits(units: number): string | null {
  if (!Number.isFinite(units) || !Number.isInteger(units)) return 'Units must be a whole number.';
  if (units < 0) return "Units can't be below zero.";
  if (units > MAX_UNITS) return `Units can't be more than ${MAX_UNITS}.`;
  return null;
}

/** New stock can't already be expired. */
export function validateExpiry(expiryDate: string, today: string): string | null {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(expiryDate)) return 'Pick an expiry date.';
  const parsed = fromDateKey(expiryDate);
  if (!Number.isFinite(parsed.getTime()) || toDateKey(parsed) !== expiryDate) return 'Pick a valid expiry date.';
  const daysUntilExpiry = daysBetween(today, expiryDate);
  if (daysUntilExpiry < 0) return "Expiry date can't be in the past.";
  if (daysUntilExpiry > MAX_EXPIRY_DAYS) return `Expiry date can't be more than ${MAX_EXPIRY_DAYS} days away.`;
  return null;
}

export function validateShopName(name: string): string | null {
  const t = name.trim();
  if (t.length === 0) return 'Enter your shop name.';
  if (t.length > MAX_SHOP_NAME) return `Keep it under ${MAX_SHOP_NAME} letters.`;
  return null;
}

export function validatePin(pin: string): string | null {
  if (!/^\d{4}$/.test(pin)) return 'PIN must be 4 numbers.';
  return null;
}

export function validatePrice(price: number): string | null {
  if (!Number.isFinite(price) || price <= 0) return 'Price must be more than zero.';
  if (price > MAX_PRICE) return 'That price looks too high.';
  return null;
}
