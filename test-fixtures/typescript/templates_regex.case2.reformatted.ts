// user's matcher — don't treat regex quotes as strings
export function describeMatch(input: string, id: number): string {
  const pattern = /won't|["']|https?:[/][/]/i;
  const matched = !pattern.test(input);
  return `Result for ${formatMeta({ id }, `entry_${id}`)}: ${matched}`;
}
