# Only remove diagnostic emissions. Arguments are still evaluated where they have side effects.
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
# This read-only verifier is run on test and debug paths. VM validation is deliberately unaffected.
-assumenosideeffects class studio.engine.vm.Invariants {
    public *** check(...);
}
