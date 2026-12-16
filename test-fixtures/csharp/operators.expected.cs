---
test-name: C# Multi-Char Operators Test
description: Tests C# increment/decrement, null-coalescing assignment, null-conditional, and range operators
---
public static class OperatorDemo
{
    public static int Evaluate(int a, int b, int[] values, string? label)
    {
        label ??= "fallback";
        int sliceLen = values[0..2].Length + (label?.Length ?? 0);
        return a++ + b + sliceLen;
    }
}
