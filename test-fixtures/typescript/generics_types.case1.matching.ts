---
case-name: Compact TypeScript Generics and Types Match
description: Matches despite collapsed whitespace and spaced nested generic closing brackets
---
export type LoadState='idle'|'loading'|'ready';export interface UserProfile{readonly id:string;displayName?:string;}export class MetricsStore{#total=1_000.5;async fetchBuckets(user?:UserProfile,):Promise<Record<string,Array<number> > >{const label=user?.displayName??'guest';const scaled=this.#total!/2;return{[label]:[scaled]};}}
