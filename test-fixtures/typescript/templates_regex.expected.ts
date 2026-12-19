---
test-name: TypeScript Templates Comments and RegExp Test
description: Tests nested interpolated template literals, RegExp literals containing quotes and slashes, and comments with apostrophes
---
// user's matcher — don't treat regex quotes as strings
export function describeMatch(input: string, id: number): string {
  const pattern = /don't|["']|https?:[/][/]/gi;
  const matched = !pattern.test(input);
  return `Result for ${formatMeta({ id }, `item_${id}`)}: ${matched}`;
}
