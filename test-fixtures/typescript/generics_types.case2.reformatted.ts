export type LoadState = 'idle' | 'loading' | 'failed';

export interface UserProfile {
  readonly id: string;
  displayName?: string;
}

export class MetricsStore {
  #total = 1_000.5;

  async fetchBuckets(
    user?: UserProfile,
  ): Promise<Record<string, Array<bigint>>> {
    const label = user?.displayName ?? 'anonymous';
    const scaled = this.#total! / 4;
    return { [label]: [scaled] };
  }
}
