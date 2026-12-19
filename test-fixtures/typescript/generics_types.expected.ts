---
test-name: TypeScript Generics and Types Test
description: Tests interfaces, literal unions, nested generics, private fields, optional chaining, and division after non-null assertion
---
export type LoadState = 'idle' | 'loading' | 'ready';

export interface UserProfile {
  readonly id: string;
  displayName?: string;
}

export class MetricsStore {
  #total = 1_000.5;

  async fetchBuckets(
    user?: UserProfile,
  ): Promise<Record<string, Array<number>>> {
    const label = user?.displayName ?? 'guest';
    const scaled = this.#total! / 2;
    return { [label]: [scaled] };
  }
}
