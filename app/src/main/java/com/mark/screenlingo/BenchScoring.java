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
    private static final Pattern DATE = Pattern.compile("(?:(\\d{4})年)?([0-9零〇一二三四五六七八九十百]{1,4})(?:月|[-/])([0-9零〇一二三四五六七八九十百]{1,4})(?:日|号)?");
    private static final Pattern CLOCK = Pattern.compile("(上午|下午)?([0-9零〇一二三四五六七八九十]{1,4})(?::|：|[时点])([0-9零〇一二三四五六七八九十]{1,4}|半)?");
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
            if ("waitlist".equals(criterion)) return meaning(answer, "取号", "候补|等候名单|等待名单", "取号并不表示正式受理");
            if ("sms".equals(criterion)) return meaning(answer, "短信", "受理", "收到短信才算正式受理");
            if ("inquiry".equals(criterion)) return meaning(answer, "现场询问|到现场询问", "不保证|不能保证", "14:00未收到短信可现场问询但不保证受理");
            if ("free".equals(criterion)) return meaning(answer, "免费", "检测|常见调整", "免费范围限检测和常见调整的人工费");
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
                String value = field(answer, "日期");
                if (value.equals("\u0000")) return review("同一日期字段出现多个答案，存在冲突。");
                if (value.isEmpty() && hasLabel(answer)) return determined(false, "回答含结构化字段但未填写日期字段。");
                if (value.contains("不是") || value.contains("并非") || value.contains("不为")) {
                    return determined(false, "明确否定了所填写的日期。");
                }
                Matcher date = DATE.matcher(value.isEmpty() ? answer : value);
                if (!date.find()) return hasLabel(answer) ? determined(false, "已明确填写日期但无法匹配有效日期。") : review("日期未发现唯一明确的短答。");
                int month = integer(date.group(2));
                int day = integer(date.group(3));
                return determined(month == 6 && day == 15, "按明确标注的月日对照。");
            }
            case "venue": {
                String venue = field(answer, "原定接件点");
                if (venue.equals("\u0000")) return review("同一地点字段出现多个答案，存在冲突。");
                if (venue.isEmpty() && hasLabel(answer)) return determined(false, "回答含结构化字段但未填写原定接件点。");
                if (venue.equals("松叶图书点一楼") || venue.equals("松叶图书点1楼")) return determined(true, "地点和楼层均明确匹配。");
                if (venue.equals("松叶图书点") || venue.equals("一楼") || venue.equals("1楼")) {
                    return new Item(1, CONFIRMED, "地点和楼层只答出其中一项。");
                }
                if (FLOOR.matcher(venue).matches() && venue.startsWith("松叶图书点")) {
                    return determined(false, "明确标注的楼层与原定地点不符。");
                }
                Integer floor = floorNumber(venue.isEmpty() ? answer : venue);
                if (floor != null && floor != 1) return determined(false, "回答中的楼层与原定接件点不符。");
                return hasLabel(answer) ? determined(false, "已明确填写原定接件点但遗漏或写错地点/楼层。") : review("须核对地点和楼层是否均有明确交代。");
            }
            case "open": return clock(answer, "开门", 14 * 60);
            case "cutoff": return clock(answer, "停止接件", 16 * 60 + 30);
            case "capacity": {
                String value = field(answer, "接件上限");
                if (value.equals("\u0000")) return review("同一接件上限字段出现多个答案，存在冲突。");
                if (value.isEmpty() && hasLabel(answer)) return determined(false, "回答含结构化字段但未填写接件上限。");
                Integer number = quantity(value.isEmpty() ? answer : value);
                if (number == null) return value.isEmpty() ? review("未找到明确的接件上限短答。")
                        : review("接件上限包含多个或冲突的数量，须人工核对。");
                return determined(number == 30, "按接件上限对照。");
            }
            default: return review("未找到可自动核对的要点。");
        }
    }

    private static Item clock(String answer, String label, int target) {
        String value = field(answer, label);
        if (value.equals("\u0000")) return review("同一时间字段出现多个答案，存在冲突。");
        if (value.isEmpty() && hasLabel(answer)) return determined(false, "回答含结构化字段但未填写所问时间字段。");
        Matcher time = CLOCK.matcher(value.isEmpty() ? answer : value);
        if (!time.find()) return hasLabel(answer) ? determined(false, "已明确填写时间但无法匹配有效钟点。") : review("未找到带标签的明确时间。");
        int hours = integer(time.group(2));
        String period = time.group(1);
        if (period == null && hours < 12) return review("时间可能省略了上下午，需要核对。");
        if (period != null) {
            if (hours < 1 || hours > 12) return review("上下午和钟点组合不明确。");
            hours = hours % 12 + ("下午".equals(period) ? 12 : 0);
        }
        String minutesText = time.group(3);
        int minutes = "半".equals(minutesText) ? 30 : minutesText == null || minutesText.isEmpty() ? 0 : integer(minutesText);
        if (hours > 23 || minutes > 59) return determined(false, "所填时间不是有效钟点。");
        return determined(hours * 60 + minutes == target, "按明确标注的时间对照。");
    }

    private static Item floor(String answer, String label, int target) {
        String value = field(answer, label);
        Integer number = floorNumber(value);
        if (number == null) {
            Matcher timed = Pattern.compile(Pattern.quote(label) + "[^\\r\\n]{0,12}?([一二三四五六七八九1-9])(?:楼|层)").matcher(answer);
            if (timed.find()) number = floorNumber(timed.group());
        }
        return number == null ? review("未找到该时间的唯一楼层短答。")
                : determined(number == target, "按该时间明确标注的楼层对照。");
    }

    private static String field(String answer, String label) {
        // Parse one clearly labeled field. Repeated labels are treated as ambiguous even if one is correct.
        String normalized = Normalizer.normalize(answer, Normalizer.Form.NFKC).replace("**", "");
        String[] labels = {"日期", "原定接件点", "开门", "停止接件", "接件上限"};
        Matcher target = Pattern.compile(Pattern.quote(label) + "\\s*[:：]").matcher(normalized);
        if (!target.find()) return "";
        int start = target.end();
        if (target.find()) return "\u0000";
        int end = normalized.length();
        for (String next : labels) {
            Matcher match = Pattern.compile(Pattern.quote(next) + "\\s*[:：]").matcher(normalized);
            if (match.find(start) && match.start() < end) end = match.start();
        }
        return normalized.substring(start, end).replaceAll("[\\p{Z}\\s]+", "").replaceFirst("[。.!！;；]$", "");
    }

    private static boolean hasLabel(String answer) { return answer.matches("(?s).*?(日期|原定接件点|开门|停止接件|接件上限)\\s*[:：].*"); }

    private static Integer floorNumber(String value) {
        if (value == null || value.isEmpty()) return null;
        Matcher match = Pattern.compile("([一二三四五六七八九1-9])(?:楼|层)").matcher(value);
        if (!match.find()) return null;
        char number = match.group(1).charAt(0);
        return number >= '1' && number <= '9' ? number - '0' : "一二三四五六七八九".indexOf(number) + 1;
    }

    private static Integer quantity(String value) {
        if (value == null) return null;
        Matcher match = Pattern.compile("(?:最多|不超过|上限)?\\s*([0-9零〇一二三四五六七八九十百]+)\\s*(?:把|件)?").matcher(value);
        if (!match.find()) return null;
        int result = integer(match.group(1));
        if (match.find()) return null;
        return result;
    }

    private static int integer(String value) {
        if (value.matches("[0-9]+")) return Integer.parseInt(value);
        if (value.length() == 1) return "零〇一二三四五六七八九".indexOf(value.charAt(0)) % 10;
        int total = 0, current = 0;
        for (int i = 0; i < value.length(); i++) {
            int digit = "零〇一二三四五六七八九".indexOf(value.charAt(i));
            if (digit >= 0) current = digit % 10;
            else if (value.charAt(i) == '十') { total += (current == 0 ? 1 : current) * 10; current = 0; }
            else if (value.charAt(i) == '百') { total += (current == 0 ? 1 : current) * 100; current = 0; }
        }
        return total + current;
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

    private static Item meaning(String answer, String object, String expected, String reference) {
        String compact = Normalizer.normalize(answer, Normalizer.Form.NFKC).replaceAll("[\\p{Z}\\s]", "");
        boolean objectPresent = false;
        for (String alias : object.split("\\|")) if (compact.contains(alias)) objectPresent = true;
        if (!objectPresent) return review("未找到该语义对象，无法安全判断是否遗漏。" );
        boolean negative = compact.contains("不是") || compact.contains("并非") || compact.contains("不表示")
                || compact.contains("不算") || (!expected.contains("不保证") && compact.contains("不保证")) || compact.contains("不免费")
                || compact.contains("无需") || compact.contains("不用");
        boolean complete = false;
        for (String alias : expected.split("\\|")) if (compact.contains(alias)) complete = true;
        if (negative && complete) return review("同一回答同时出现正向要点和否定关系，存在语义冲突。");
        if (complete && !negative) return new Item(2, ESTIMATED, "检测到完整语义要点，仍需核对条件范围：" + reference);
        if (negative && !complete) return determined(false, "明确出现与参考语义相反的否定关系：" + reference);
        return determined(false, "已提及该语义对象但遗漏必要条件：" + reference);
    }

    private static Item determined(boolean matches, String reason) { return new Item(matches ? 2 : 0, CONFIRMED, reason); }
    private static Item review(String reason) { return new Item(null, REVIEW, reason); }

    private BenchScoring() {}
}
