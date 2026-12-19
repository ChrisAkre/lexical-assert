---
case-name: Reindented Interpolation and Comment Match
description: Ignores formatting whitespace inside template expressions while preserving template text and regex literals
---
//   user's   matcher   —   don't   treat   regex   quotes   as   strings
export function describeMatch(input:string,id:number):string{const pattern=/don't|["']|https?:[/][/]/gi;const matched=!pattern.test(input);return `Result for ${
  formatMeta( { id } , `item_${ id }` )
}: ${ matched }`;}
