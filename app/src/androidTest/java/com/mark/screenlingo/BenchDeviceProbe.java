package com.mark.screenlingo;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.os.Bundle;

/** Opt-in native isolation check. The debug app must already have a compatible .task selected. */
public final class BenchDeviceProbe extends Instrumentation {
    @Override public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        start();
    }

    @Override public void onStart() {
        LocalInference.WORKER.execute(() -> {
            Context context = getTargetContext();
            LocalModels.Entry model = LocalModels.selected(context);
            if (model == null) {
                report(false, "Import and select a compatible .task model in the debug app first.");
                return;
            }
            try {
                Sample sequential = run(context, model, true);
                Sample isolated = run(context, model, false);
                boolean inputsMatch = sequential.prompt.equals(isolated.prompt)
                        && sequential.budget == isolated.budget && sequential.rawTokens == isolated.rawTokens;
                boolean outputsMatch = sequential.answer.equals(isolated.answer);
                report(inputsMatch && outputsMatch, "Question 6 prompt/visible token counts match: " + inputsMatch
                        + "; exact output match: " + outputsMatch + ". Raw prompt tokens " + sequential.rawTokens
                        + ", full-input budget " + sequential.budget + ". An output difference requires checking"
                        + " session isolation and backend nondeterminism. Token IDs are unavailable in MediaPipe Java.");
            } catch (Exception | LinkageError | OutOfMemoryError error) {
                report(false, "Probe failed: " + error.getClass().getSimpleName());
            }
        });
    }

    private Sample run(Context context, LocalModels.Entry entry, boolean sequential) throws Exception {
        int last = BenchQuestions.ALL.size() - 1;
        try (BenchBackend backend = new BenchBackend(context, entry.file, false)) {
            backend.load();
            for (int i = sequential ? 0 : last; i < last; i++) {
                String prompt = BenchQuestions.ALL.get(i).prompt;
                backend.check(prompt);
                backend.generate(prompt, 0, () -> false, () -> {});
            }
            String prompt = BenchQuestions.ALL.get(last).prompt;
            int budget = backend.check(prompt);
            int rawTokens = backend.rawPromptTokenCount(prompt);
            if (rawTokens <= 0) throw new IllegalStateException("Missing native prompt token count");
            return new Sample(prompt, budget, rawTokens, backend.generate(prompt, 0, () -> false, () -> {}).raw);
        }
    }

    private void report(boolean pass, String message) {
        Bundle result = new Bundle();
        result.putString(REPORT_KEY_STREAMRESULT, "\n" + (pass ? "PASS " : "FAIL ") + message + "\n");
        finish(pass ? Activity.RESULT_OK : Activity.RESULT_CANCELED, result);
    }

    private static final class Sample {
        final String prompt, answer;
        final int budget, rawTokens;

        Sample(String prompt, int budget, int rawTokens, String answer) {
            this.prompt = prompt;
            this.budget = budget;
            this.rawTokens = rawTokens;
            this.answer = answer;
        }
    }
}
