package com.mark.screenlingo;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Run without Android, model weights or a remote provider. */
public final class BenchScoringSmoke {
    private static void check(boolean condition, String error) {
        if (!condition) throw new AssertionError(error);
    }

    private static BenchScoring.Item item(BenchQuestions.Question q, String answer, String criterion) {
        BenchScoring.Result result = BenchScoring.analyze(q, answer);
        for (int i = 0; i < q.criteria.size(); i++) {
            if (q.criteria.get(i).id.equals(criterion)) return result.items.get(i);
        }
        throw new AssertionError("Unknown rubric item " + criterion);
    }

    private static void level(BenchScoring.Item item, Integer expectedLevel, String status) {
        check(java.util.Objects.equals(item.level, expectedLevel) && item.status.equals(status),
                "Expected " + expectedLevel + "/" + status + ", got " + item.level + "/" + item.status);
        check(!item.reason.isEmpty(), "Scoring must explain its decision");
    }

    public static void main(String[] args) {
        List<BenchQuestions.Question> questions = BenchQuestions.ALL;
        check(BenchQuestions.VERSION.equals("muyibench-v1") && questions.size() == 6, "Unexpected benchmark version or length");
        Set<String> ids = new HashSet<>();
        for (BenchQuestions.Question question : questions) {
            check(ids.add(question.id), "Duplicate question ID");
            check(question.criteria.stream().mapToInt(c -> c.points).sum() == 100, "Question must be worth 100 points");
            check(question.criteria.stream().map(c -> c.id).distinct().count() == question.criteria.size(), "Duplicate rubric item ID");
            check(!question.prompt.contains(question.reference), "Reference answer should not appear in the prompt");
        }
        String firstPassage = questions.get(0).prompt.split("\n\n", 2)[0];
        for (int i = 0; i < 3; i++) {
            check(questions.get(i).reading && questions.get(i).prompt.startsWith(firstPassage), "Reading material must be shared");
        }
        for (int i = 3; i < 6; i++) {
            BenchQuestions.Question question = questions.get(i);
            check(!question.reading && question.criteria.get(5).points == 10 && question.criteria.get(6).points == 10,
                    "Translation instruction and fluency must each be worth 10 points");
        }

        BenchQuestions.Question facts = questions.get(0);
        BenchScoring.Result reference = BenchScoring.analyze(facts, facts.reference);
        reference.items.forEach(i -> level(i, 2, BenchScoring.CONFIRMED));
        level(item(facts, "1. **日期：** ０６／１５。", "day"), 2, BenchScoring.CONFIRMED);
        level(item(facts, "日期：6月16日", "day"), 0, BenchScoring.CONFIRMED);
        level(item(facts, "日期：6月15日\n日期：6月16日", "day"), null, BenchScoring.REVIEW);
        level(item(facts, "日期：不是6月15日", "day"), 0, BenchScoring.CONFIRMED);
        level(item(facts, "接件上限：30把\n日期：12月15日", "day"), 0, BenchScoring.CONFIRMED);
        level(item(facts, "原定接件点：松叶图书点", "venue"), 1, BenchScoring.CONFIRMED);
        level(item(facts, "原定接件点：松叶图书点二楼", "venue"), 0, BenchScoring.CONFIRMED);
        level(item(facts, "开门：下午2点", "open"), 2, BenchScoring.CONFIRMED);
        level(item(facts, "停止接件：16点半", "cutoff"), 2, BenchScoring.CONFIRMED);
        level(item(facts, "停止接件：4:30", "cutoff"), null, BenchScoring.REVIEW);
        level(item(facts, "接件上限：30把或40把", "capacity"), null, BenchScoring.REVIEW);
        level(item(facts, "实际修完数量：30把\n日期：6月15日", "capacity"), 0, BenchScoring.CONFIRMED);

        BenchQuestions.Question meaning = questions.get(1);
        level(item(meaning, "取号只表示进入等候名单。", "waitlist"), 2, BenchScoring.ESTIMATED);
        level(item(meaning, "取号不是只表示进入等候名单。", "waitlist"), null, BenchScoring.REVIEW);
        level(item(meaning, "免费只限检测和常见调整人工。", "free"), 2, BenchScoring.ESTIMATED);
        BenchQuestions.Question logic = questions.get(2);
        level(item(logic, "14：20：一楼\n14:35:去二楼接件", "floor-before"), 2, BenchScoring.CONFIRMED);
        level(item(logic, "14:20：一楼\n14:35：二楼", "floor-after"), 2, BenchScoring.CONFIRMED);
        level(item(logic, "14:35：一楼", "floor-after"), 0, BenchScoring.CONFIRMED);
        level(item(logic, "实际修完30把。", "count-unknown"), null, BenchScoring.REVIEW);

        BenchQuestions.Question english = questions.get(3);
        level(item(english, english.reference, "latch"), 2, BenchScoring.ESTIMATED);
        level(item(english, english.reference, "fluency"), null, BenchScoring.REVIEW);
        level(item(english, "Translation is not available.", "instruction"), 0, BenchScoring.CONFIRMED);
        level(item(english, "译文：请走正门。", "instruction"), 1, BenchScoring.ESTIMATED);
        level(item(english, "别走正门。", "main"), null, BenchScoring.REVIEW);
        level(item(english, english.prompt.split("\n\n", 2)[1], "latch"), 0, BenchScoring.CONFIRMED);
        BenchQuestions.Question japanese = questions.get(5);
        level(item(japanese, japanese.prompt.split("\n\n", 2)[1], "instruction"), 0, BenchScoring.CONFIRMED);
        level(item(japanese, "館内の地図は受付で借りられます。", "instruction"), null, BenchScoring.REVIEW);
        level(item(questions.get(4), "自行车不能免费过夜。", "overnight"), null, BenchScoring.REVIEW);

        BenchScoring.Result separated = BenchScoring.analyze(facts, "<think>日期：6月15日</think>\n日期：6月16日");
        check(!separated.ambiguous && separated.thought.equals("日期：6月15日"), "A complete leading tag pair may be separated");
        check(separated.answer.equals("日期：6月16日"), "Final answer must be preserved");
        level(separated.items.get(0), 0, BenchScoring.CONFIRMED);
        for (String ambiguous : new String[]{"<think>日期：6月15日", "<THINK", "<think>日期：6月15日</think>",
                "日期：6月15日</think>", "<think>1<think>2</think></think>日期：6月15日"}) {
            BenchScoring.Result result = BenchScoring.analyze(facts, ambiguous);
            check(result.ambiguous, "Malformed tags must be reported as ambiguous");
            result.items.forEach(i -> level(i, null, BenchScoring.REVIEW));
        }
        BenchScoring.analyze(facts, "").items.forEach(i -> level(i, null, BenchScoring.REVIEW));
        System.out.println("PASS MuYi Bench v1 rubrics, deterministic and estimated scoring, and answer separation");
    }
}
