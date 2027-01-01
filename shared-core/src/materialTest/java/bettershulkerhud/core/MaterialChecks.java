package bettershulkerhud.core;

public final class MaterialChecks {
    private MaterialChecks() {}

    public static void main(String[] args) {
        MaterialMathTest.main(args);
        SourcePolicyTest.main(args);
        ConsolidationTest.main(args);
        System.out.println("Stock math, source selection and 2000 randomized consolidation plans passed.");
    }
}
