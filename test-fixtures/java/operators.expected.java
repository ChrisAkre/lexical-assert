---
test-name: Java Multi-Char Operators Test
description: Tests maximal-munch multi-character operators while preserving diamond and nested generic whitespace flexibility
---
public class Operators {
    public int compute(int a, int b, String... labels) {
        List<List<String>> groups = new ArrayList<>();
        Runnable r = Operators::noop;
        int shift = a;
        shift >>>= 1;
        return a++ + b;
    }

    static void noop() {}
}
