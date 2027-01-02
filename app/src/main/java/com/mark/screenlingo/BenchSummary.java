package com.mark.screenlingo;

import java.util.Locale;

final class BenchSummary {
    static boolean sameSetup(BenchHistory.Run a, BenchHistory.Run b) {
        return !a.suite.isEmpty() && !a.config.isEmpty() && a.stable == b.stable
                && a.suite.equals(b.suite) && a.config.equals(b.config);
    }

    static final class Score {
        double confirmed;
        double estimated;
        double reviewed;
        int pendingPoints;
        boolean manual;
        boolean hasEstimate;
        boolean failed;

        double total() { return confirmed + estimated + reviewed; }
        boolean complete() { return !failed && pendingPoints == 0; }
        String label() {
            if (failed) return "无成绩";
            if (complete()) return amount(total()) + " 分" + provenance(manual, hasEstimate);
            return String.format(Locale.ROOT, "确定 %s · 估算 %s · 人工 %s · 待复核 %d 分",
                    amount(confirmed), amount(estimated), amount(reviewed), pendingPoints);
        }
    }

    static Score score(BenchHistory.Trial trial, BenchQuestions.Question question) {
        Score out = new Score();
        if (!trial.error.isEmpty() || trial.marks.size() != question.criteria.size()) {
            out.failed = true;
            return out;
        }
        for (int i = 0; i < trial.marks.size(); i++) {
            BenchHistory.Mark mark = trial.marks.get(i);
            int points = question.criteria.get(i).points;
            if (mark.manualLevel >= 0) {
                out.manual = true;
                out.reviewed += points * mark.manualLevel / 2.0;
            } else if (mark.autoLevel < 0) out.pendingPoints += points;
            else if (BenchScoring.ESTIMATED.equals(mark.status)) {
                out.hasEstimate = true;
                out.estimated += points * mark.autoLevel / 2.0;
            }
            else out.confirmed += points * mark.autoLevel / 2.0;
        }
        return out;
    }

    static String averages(BenchHistory.Run run, int round) {
        if (!BenchQuestions.VERSION.equals(run.suite)) return "旧题库 · 请查看原始记录";
        int count = 0;
        int scored = 0;
        double reading = 0;
        double translation = 0;
        boolean manual = false;
        boolean estimated = false;
        for (BenchHistory.Trial trial : run.trials) {
            if (trial.round != round || trial.index < 0 || trial.index >= BenchQuestions.ALL.size()) continue;
            BenchQuestions.Question question = BenchQuestions.ALL.get(trial.index);
            Score score = score(trial, question);
            if (trial.error.isEmpty()) count++;
            if (!score.complete()) continue;
            scored++;
            if (question.reading) reading += score.total();
            else translation += score.total();
            manual |= score.manual;
            estimated |= score.hasEstimate;
        }
        if (scored != BenchQuestions.ALL.size()) {
            return "推理已完成" + count + "/6题，最终评分已完成" + scored + "/6题"
                    + " · 确定/估算分数已保留，待复核项目未计为零分";
        }
        return "阅读 " + Math.round(reading / 3) + " · 翻译 " + Math.round(translation / 3)
                + " · 综合 " + Math.round((reading + translation) / 6) + " 分"
                + provenance(manual, estimated);
    }

    private static String provenance(boolean manual, boolean estimated) {
        if (manual && estimated) return "（含人工复核与估算）";
        if (manual) return "（含人工复核）";
        return estimated ? "（含估算）" : "";
    }

    static double average(BenchHistory.Run run, int round, int metric) {
        int count = 0;
        double sum = 0;
        for (BenchHistory.Trial trial : run.trials) {
            if (trial.round != round || !trial.error.isEmpty()) continue;
            double value = metric(trial, metric);
            if (value < 0) continue;
            sum += value;
            count++;
        }
        return count == 0 ? -1 : sum / count;
    }

    static String pairedChange(BenchHistory.Run run, int metric, boolean drop) {
        double first = 0;
        double last = 0;
        int matched = 0;
        for (int i = 0; i < BenchQuestions.ALL.size(); i++) {
            double a = comparableTrial(run, 0, i, metric), b = comparableTrial(run, 2, i, metric);
            if (a < 0 || b < 0) continue;
            first += a;
            last += b;
            matched++;
        }
        if (first <= 0 || matched == 0) return "";
        return amount((drop ? first - last : last - first) * 100 / first) + "%（同题样本 " + matched + "/6）";
    }

    private static double comparableTrial(BenchHistory.Run run, int round, int index, int metric) {
        for (BenchHistory.Trial trial : run.trials) {
            if (trial.round == round && trial.index == index && trial.error.isEmpty()) return metric(trial, metric);
        }
        return -1;
    }

    private static double metric(BenchHistory.Trial trial, int metric) {
        return metric == 0 ? trial.charsPerSecond : metric == 1 ? trial.firstTextMs : trial.firstAnswerMs;
    }

    static String amount(double value) {
        return value == Math.rint(value) ? Long.toString(Math.round(value)) : String.format(Locale.ROOT, "%.1f", value);
    }

    private BenchSummary() {}
}
