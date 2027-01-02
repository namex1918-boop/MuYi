package com.mark.screenlingo;

/** The same ordering is used for device runs and the host regression test. */
final class BenchSequence {
    interface Steps {
        void preflight(int question) throws Exception;
        void before(int round, int question) throws Exception;
        void generate(int round, int question) throws Exception;
    }

    static void run(int questions, boolean stable, Steps steps) throws Exception {
        for (int question = 0; question < questions; question++) steps.preflight(question);
        for (int round = 0; round < (stable ? 3 : 1); round++) {
            for (int question = 0; question < questions; question++) {
                steps.before(round, question);
                steps.generate(round, question);
            }
        }
    }

    private BenchSequence() {}
}
