---
case-name: Compact C# Multi-Char Operators Match
description: Matches a+++b with a++ + b and preserves multi-character C# operators
---
public static class OperatorDemo{public static int Evaluate(int a,int b,int[]values,string?label){label??="fallback";int sliceLen=values[0..2].Length+(label?.Length??0);return a+++b+sliceLen;}}
