---
case-name: Prefix Increment and Strict Inequality Mismatch
description: Distinguishes a + ++b from a++ + b and !== from ===
---
export const combine=(a:number,b:number,flag:boolean,...rest:number[]):[number,bigint]=>{let weight=flag?.5:1.25;weight??=1;const mask=0x7f_00n;const sum=a + ++b+rest.length;return[sum!==0?weight:sum**3,mask];};
