import type { Rating } from '@/types/models';

export function scoreOutcome(soldOut: boolean, unitsWasted: number, expectedWaste: number | null): Rating {
  if (expectedWaste === null) return 'unscored';
  const exceededExpectedWaste = unitsWasted > expectedWaste;
  if (soldOut && exceededExpectedWaste) return 'mixed';
  if (soldOut) return 'too_little';
  if (exceededExpectedWaste) return 'too_much';
  return 'right';
}
