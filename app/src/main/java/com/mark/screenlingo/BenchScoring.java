package com.mark.screenlingo;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Conservative rubric suggestions. Every estimate and missing certainty stays reviewable. */
final class BenchScoring {
    static final String CONFIRMED = "确定";
    static final String ESTIMATED = "估算";
    static final String REVIEW = "待复核";

    private static final Pattern THOUGHT_TAG = Pattern.compile("</?think\\s*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern DATE = Pattern.compile("^(\\d{1,2})(?:月|[-/])(\\d{1,2})(?:日|号)?$");
    private static final Pattern CLOCK = Pattern.compile("^(上午|下午)?(\\d{1,2})(?::(\\d{2})|[时点](?:(半)|(\\d{1,2})分?)?)$");
    private static final Pattern NUMBER = Pattern.compile("^(?:最多|不超过)?(\\d{1,3})(?:把伞|把)?$");
    private static final Pattern FLOOR = Pattern.compile("^(?:应|应该)?(?:去|到|在|前往)?(?:松叶图书点)?([一二三四五六七八九1-9])楼(?:接件)?$");
    private static final Pattern FIELD = Pattern.compile("^(?:(?:[-*•]|\\d+[.、)])[ \\t]*)?([^:]+):(.+)$");

    static final class Result {
        final String answer, thought;
        final boolean ambiguous;
        final List<Item> items;

        Result(String answer, String thought, boolean ambiguous, List<Item> items) {
            this.answer = answer;
            this.thought = thought;
            this.ambiguous = ambiguous;
            this.items = items;
        }
    }

    static final class Item {
        final Integer level; // 0 = zero, 1 = half, 2 = full. Null has no suggested score.
        final String status, reason;

        Item(Integer level, String status, String reason) {
            this.level = level;
            this.status = status;
            this.reason = reason;
        }
    }

    static Result analyze(BenchQuestions.Question question, String raw) {
        String text = raw == null ? "" : raw.trim();
        String answer = text;
        String thought = "";
        boolean ambiguous = false;
        Matcher tags = THOUGHT_TAG.matcher(text);
        if (tags.find()) {
            if (tags.start() == 0 && !tags.group().startsWith("</")) {
                int bodyStart = tags.end();
                if (tags.find() && tags.group().startsWith("</")) {
                    int bodyEnd = tags.start();
                    int answerStart = tags.end();
                    if (!tags.find()) {
                        thought = text.substring(bodyStart, bodyEnd).trim();
                        answer = text.substring(answerStart).trim();
                        ambiguous = answer.isEmpty();
                    } else ambiguous = true;
                } else ambiguous = true;
            } else ambiguous = true;
        } else if (text.regionMatches(true, 0, "<think", 0, 6)
                || text.regionMatches(true, 0, "</think", 0, 7)) {
            ambiguous = true;
        }

        List<Item> items = new ArrayList<>();
        String prompt = question.prompt.trim();
        int sourceStart = prompt.indexOf("\n\n");
        boolean echo = answer.equals(prompt) || !question.reading && sourceStart >= 0
                && answer.equals(prompt.substring(sourceStart + 2));
        for (BenchQuestions.Criterion criterion : question.criteria) {
            if (ambiguous) items.add(review("思考标记不完整或与作答混杂，须人工确认答案范围。"));
            else if (answer.isEmpty()) items.add(review("没有可评分的最终答案。"));
            else if (ModelText.malformed(answer)) items.add(review("最终答案含无法可靠识别的文本。"));
            else if (echo) items.add(determined(false, "仅复述输入，未提交作答。"));
            else items.add(score(question.id, criterion.id, answer));
        }
        return new Result(answer, thought, ambiguous, Collections.unmodifiableList(items));
    }

    private static Item score(String question, String criterion, String answer) {
        if ("read-facts".equals(question)) return fact(criterion, answer);
        if ("read-logic".equals(question)) {
            if ("floor-before".equals(criterion)) return floor(answer, "14:20", 1);
            if ("floor-after".equals(criterion)) return floor(answer, "14:35", 2);
            return review("须核对依据及能否从材料推出结论。仅答无法确定可按要点酌给半分。");
        }
        if ("read-meaning".equals(question)) {
            if ("waitlist".equals(criterion)) return hint(answer, "取号", "仅|只", "候补|等候名单|等待名单");
            if ("sms".equals(criterion)) return hint(answer, "短信", "才算|才是|才能", "受理");
            if ("parts".equals(criterion)) return hint(answer, "配件", "同意|征求许可", "另收费|另收费用|另外付费");
            return review("须检查规则是否完整，尤其是限制、例外和前提。");
        }
        if ("instruction".equals(criterion)) return instruction(answer);
        if ("fluency".equals(criterion)) return review("自然度、术语和语气需人工判断。");
        return translationHint(question + "/" + criterion, answer);
    }

    private static Item fact(String criterion, String answer) {
        switch (criterion) {
            case "day": {
                Matcher date = DATE.matcher(field(answer, "日期"));
                if (!date.matches()) return review("日期未发现唯一明确的带标签短答。");
                int month = Integer.parseInt(date.group(1));
                int day = Integer.parseInt(date.group(2));
                return determined(month == 6 && day == 15, "按明确标注的月日对照。");
            }
            case "venue": {
                String venue = field(answer, "原定接件点");
                if (venue.equals("松叶图书点一楼") || venue.equals("松叶图书点1楼")) return determined(true, "地点和楼层均明确匹配。");
                if (venue.equals("松叶图书点") || venue.equals("一楼") || venue.equals("1楼")) {
                    return new Item(1, CONFIRMED, "地点和楼层只答出其中一项。");
                }
                if (FLOOR.matcher(venue).matches() && venue.startsWith("松叶图书点")) {
                    return determined(false, "明确标注的楼层与原定地点不符。");
                }
                return review("须核对地点和楼层是否均有明确交代。");
            }
            case "open": return clock(answer, "开门", 14 * 60);
            case "cutoff": return clock(answer, "停止接件", 16 * 60 + 30);
            case "capacity": {
                String value = field(answer, "接件上限");
                if (value.equals("三十") || value.equals("三十把")) return determined(true, "按接件上限对照。");
                Matcher n = NUMBER.matcher(value);
                if (!n.matches()) return review("未找到明确的接件上限短答。");
                return determined(Integer.parseInt(n.group(1)) == 30, "按接件上限对照。");
            }
            default: return review("未找到可自动核对的要点。");
        }
    }

    private static Item clock(String answer, String label, int target) {
        Matcher time = CLOCK.matcher(field(answer, label));
        if (!time.matches()) return review("未找到带标签的明确时间。");
        int hours = Integer.parseInt(time.group(2));
        String period = time.group(1);
        if (period == null && hours < 12) return review("时间可能省略了上下午，需要核对。");
        if (period != null) {
            if (hours < 1 || hours > 12) return review("上下午和钟点组合不明确。");
            hours = hours % 12 + ("下午".equals(period) ? 12 : 0);
        }
        String minutesText = time.group(3) != null ? time.group(3) : time.group(5);
        int minutes = time.group(4) != null ? 30 : minutesText == null ? 0 : Integer.parseInt(minutesText);
        if (hours > 23 || minutes > 59) return determined(false, "所填时间不是有效钟点。");
        return determined(hours * 60 + minutes == target, "按明确标注的时间对照。");
    }

    private static Item floor(String answer, String label, int target) {
        Matcher floor = FLOOR.matcher(field(answer, label));
        if (!floor.matches()) return review("未找到该时间的唯一楼层短答。");
        char value = floor.group(1).charAt(0);
        int number = value >= '1' && value <= '9' ? value - '0' : "一二三四五六七八九".indexOf(value) + 1;
        return determined(number == target, "按该时间明确标注的楼层对照。");
    }

    private static String field(String answer, String label) {
        // Parse one clearly labeled field. Repeated labels are treated as ambiguous even if one is correct.
        String result = null;
        String normalized = Normalizer.normalize(answer, Normalizer.Form.NFKC).replace("**", "");
        for (String line : normalized.split("[\\r\\n]+")) {
            String clean = line.trim();
            // A clock label contains a colon itself, so convert only the colon in that label.
            if (label.indexOf(':') >= 0) clean = clean.replaceFirst(Pattern.quote(label), Matcher.quoteReplacement(label.replace(':', '时')));
            Matcher field = FIELD.matcher(clean);
            if (!field.matches() || !field.group(1).trim().equals(label.replace(':', '时'))) continue;
            if (result != null) return "";
            result = field.group(2).replaceAll("[\\p{Z}\\s]+", "").replaceFirst("[。.!！;；]$", "");
        }
        return result == null ? "" : result;
    }

    private static Item translationHint(String id, String answer) {
        switch (id) {
            case "translate-en/latch": return hint(answer, "门闩|门锁|插销", "中午|12点|12:00", "送到|抵达|到货");
            case "translate-en/ramp": return hint(answer, "坡道|斜坡", "保持畅通|不得堆放|不要阻挡|保持通畅");
            case "translate-en/main": return hint(answer, "走正门|使用正门|从正门进出|走主入口");
            case "translate-de/close": return hint(answer, "今天|今日", "17:00|17点|下午五点|下午5点", "关闭|关门|歇业");
            case "translate-de/contact": return hint(answer, "15:00|15点|下午三点|下午3点", "之前|前|最迟|最晚", "联系|告知|通知");
            case "translate-de/overnight": return hint(answer, "自行车|单车", "免费|不收钱|不收费", "过夜|留到次日");
            case "translate-ja/map": return hint(answer, "前台|接待处|服务台", "借", "地图");
            case "translate-ja/stay": return hint(answer, "不能带走|不可带走|禁止带走|不可以带走");
            default: return review("须人工核对原文的条件、否定或指代是否保留。");
        }
    }

    private static Item instruction(String answer) {
        if (answer.codePoints().noneMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN)) {
            return determined(false, "最终答案未包含中文汉字。此题要求输出完整的简体中文译文。");
        }
        if (answer.startsWith("```") || answer.matches("(?s)^(?:译文|翻译结果|参考译文)\\s*[:：].*")) {
            return new Item(1, ESTIMATED, "检测到附加标题或代码围栏；核对是否只输出译文。");
        }
        if (answer.codePoints().anyMatch(code -> {
            Character.UnicodeScript script = Character.UnicodeScript.of(code);
            return script == Character.UnicodeScript.HIRAGANA || script == Character.UnicodeScript.KATAKANA;
        })) return review("回答含日语假名，须核对是否残留未翻译的内容。");
        return new Item(2, ESTIMATED, "正文含汉字且未发现外层格式，须核对是否采用简体且没有附加说明。");
    }

    private static Item hint(String answer, String... groups) {
        String normalized = Normalizer.normalize(answer, Normalizer.Form.NFKC);
        for (String part : normalized.split("[。！？!?；;\\r\\n]+")) {
            String compact = part.replaceAll("[\\p{Z}\\s]+", "");
            // Negative or conflicting wording changes the meaning of nearby positive cue words.
            if (compact.contains("不是") || compact.contains("并非") || compact.contains("不必")
                    || compact.contains("不用") || compact.contains("无需") || compact.contains("不需要")
                    || compact.contains("不能确认") || compact.contains("未必") || compact.contains("不免费")
                    || compact.contains("不能免费") || compact.contains("不允许") || compact.contains("别走")
                    || compact.contains("不要走") || compact.contains("禁止走") || compact.contains("不能走")) continue;
            boolean hit = true;
            for (String alternatives : groups) {
                boolean any = false;
                for (String alias : alternatives.split("\\|")) {
                    if (compact.contains(alias)) { any = true; break; }
                }
                if (!any) { hit = false; break; }
            }
            if (hit) return new Item(2, ESTIMATED, "检测到同句要点线索，条件、否定范围和语义仍需核对。");
        }
        return review("没有足够明确的自动评分依据，须人工核对。");
    }

    private static Item determined(boolean matches, String reason) { return new Item(matches ? 2 : 0, CONFIRMED, reason); }
    private static Item review(String reason) { return new Item(null, REVIEW, reason); }

    private BenchScoring() {}
}
