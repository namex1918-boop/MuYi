package com.mark.screenlingo;

public final class BenchSummarySmoke {
    private static void check(boolean predicate) { if (!predicate) throw new AssertionError(); }

    public static void main(String[] args) {
        BenchHistory.Run run = new BenchHistory.Run();
        run.suite = BenchQuestions.VERSION;
        for (int i = 0; i < BenchQuestions.ALL.size(); i++) {
            BenchHistory.Trial trial = new BenchHistory.Trial();
            trial.index = i;
            for (BenchQuestions.Criterion ignored : BenchQuestions.ALL.get(i).criteria) {
                BenchHistory.Mark mark = new BenchHistory.Mark();
                mark.autoLevel = 2;
                mark.status = BenchScoring.CONFIRMED;
                trial.marks.add(mark);
            }
            run.trials.add(trial);
        }
        check(BenchSummary.averages(run, 0).contains("综合 100 分"));
        BenchHistory.Trial translation = run.trials.get(3);
        BenchHistory.Mark estimate = translation.marks.get(0);
        estimate.status = BenchScoring.ESTIMATED;
        estimate.autoLevel = 1;
        BenchHistory.Mark pending = translation.marks.get(1);
        pending.status = BenchScoring.REVIEW;
        pending.autoLevel = -1;
        BenchSummary.Score partial = BenchSummary.score(translation, BenchQuestions.ALL.get(3));
        check(partial.pendingPoints == 15 && partial.estimated == 7.5 && !partial.complete());
        check(BenchSummary.averages(run, 0).contains("5/6"));
        pending.manualLevel = 0;
        BenchSummary.Score reviewed = BenchSummary.score(translation, BenchQuestions.ALL.get(3));
        check(reviewed.complete() && reviewed.total() == 77.5 && reviewed.manual && pending.autoLevel == -1);
        check(reviewed.label().startsWith("77.5 分"));
        check(BenchSummary.averages(run, 0).contains("综合 96 分（含人工复核与估算）"));
        translation.error = "超时";
        check(BenchSummary.averages(run, 0).contains("5/6"));
        check(BenchSummary.average(run, 0, 0) < 0);
        run.trials.get(0).charsPerSecond = 100;
        run.trials.get(1).charsPerSecond = 300;
        BenchHistory.Trial late = new BenchHistory.Trial();
        late.round = 2;
        late.index = 0;
        late.charsPerSecond = 90;
        run.trials.add(late);
        check(BenchSummary.pairedChange(run, 0, true).equals("10%（同题样本 1/6）"));
        late.index = 2;
        check(BenchSummary.pairedChange(run, 0, true).isEmpty());
        System.out.println("PASS benchmark score provenance, fractional weights and incomplete or failed runs");
    }
}
