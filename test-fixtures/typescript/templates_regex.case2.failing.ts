---
case-name: Nested Template Expression and RegExp Mismatch
description: Splices diffs inside nested template interpolation and RegExp literal
---
// user's matcher — don't treat regex quotes as strings
export function describeMatch(input:string,id:number):string{const pattern=/won't|["']|https?:[/][/]/i;const matched=!pattern.test(input);return `Result for ${formatMeta({id},`entry_${id}`)}: ${matched}`;}
