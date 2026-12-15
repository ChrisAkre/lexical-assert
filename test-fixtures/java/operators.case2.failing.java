---
case-name: Prefix Increment Regrouping Mismatch
description: Distinguishes a + ++b from a++ + b
---
public class Operators { public int compute(int a, int b, String... labels) { List<List<String>> groups = new ArrayList<>(); Runnable r = Operators::noop; int shift = a; shift >>>= 1; return a + ++b; } static void noop() {} }
