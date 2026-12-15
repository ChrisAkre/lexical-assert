---
case-name: Prefix Increment Mismatch in C#
description: Distinguishes a + ++b from a++ + b in C#
---
public static class OperatorDemo { public static int Evaluate(int a, int b, int[] values, string? label) { label ??= "fallback"; int sliceLen = values[0..2].Length + (label?.Length ?? 0); return a + ++b + sliceLen; } }
