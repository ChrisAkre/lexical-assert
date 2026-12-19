---
case-name: Maximal Munch and Ternary Leading-Dot Float Match
description: "Matches flag?.5:1.25 with flag ? .5 : 1.25 and a+++b with a++ + b"
---
export const combine=(a:number,b:number,flag:boolean,...rest:number[]):[number,bigint]=>{let weight=flag?.5:1.25;weight||=1;const mask=0xff_00n;const sum=a+++b+rest.length;return[sum===0?weight:sum**2,mask];};
