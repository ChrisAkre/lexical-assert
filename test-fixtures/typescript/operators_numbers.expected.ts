---
test-name: TypeScript Operators and Numeric Literals Test
description: Tests strict equality, logical assignment, spread, ternary leading-dot float, BigInt, and increment maximal munch
---
export const combine = (
  a: number,
  b: number,
  flag: boolean,
  ...rest: number[]
): [number, bigint] => {
  let weight = flag ? .5 : 1.25;
  weight ||= 1;
  const mask = 0xff_00n;
  const sum = a++ + b + rest.length;
  return [sum === 0 ? weight : sum ** 2, mask];
};
