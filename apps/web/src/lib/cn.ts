export function cn(...classes: ReadonlyArray<string | false | null | undefined>): string {
  return classes.filter((value): value is string => typeof value === 'string' && value.length > 0).join(' ');
}
