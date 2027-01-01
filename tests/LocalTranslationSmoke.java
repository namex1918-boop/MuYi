package com.mark.screenlingo;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.ToIntFunction;

public class LocalTranslationSmoke {
    private static final String LANGUAGE = "日语", TARGET = "Simplified Chinese";
    // Simulate a tokenizer whose cost varies with the script. Include the actual prompt overhead.
    private static final ToIntFunction<String> COST = s -> s.getBytes(StandardCharsets.UTF_8).length;
    private static final ToIntFunction<String> PROMPT_COST = s -> COST.applyAsInt(LocalTranslation.prompt(s, LANGUAGE, TARGET));

    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }

    private static List<String> roundTrip(String source) throws Exception {
        List<String> pieces = LocalTranslation.split(source, PROMPT_COST);
        check(String.join("", pieces).equals(source));
        String echoed = LocalTranslation.translate(pieces, LANGUAGE, TARGET, prompt -> {
            check(!ModelText.malformed(prompt));
            int cost = COST.applyAsInt(prompt);
            check(cost <= LocalTranslation.PROMPT_TOKENS);
            String body = prompt.substring(prompt.indexOf("\n<source>\n") + 10, prompt.lastIndexOf("\n</source>"));
            return LocalTranslation.checkedReply(body, cost, COST);
        });
        check(echoed.equals(source));
        return pieces;
    }

    public static void main(String[] args) throws Exception {
        check(roundTrip("短いメッセージ 🌟").size() == 1);
        String paragraph = "The rain eased toward evening, and we continued walking. ".repeat(12).trim();
        String longText = paragraph + "\r\n\r\n" + "雨がやんでから駅まで歩きました。".repeat(18);
        check(PROMPT_COST.applyAsInt(longText) > LocalTranslation.CONTEXT_TOKENS);
        check(roundTrip(longText).size() > 2);
        check(roundTrip("日本語".repeat(250)).size() > 2);
        String cluster = "👩🏽‍💻";
        for (String piece : roundTrip(cluster.repeat(180))) {
            check(piece.equals(cluster.repeat(piece.length() / cluster.length())));
        }
        try {
            LocalTranslation.split("星", ignored -> 1024);
            throw new AssertionError("oversized indivisible input was accepted");
        } catch (LocalTranslation.Problem expected) {}

        check(!ModelText.malformed("译文\r\n\t café 🌟"));
        for (String invalid : List.of("译文\ufffd", "译文\ud83d", "\u0000", "  ")) {
            try {
                LocalTranslation.checkedReply(invalid, 300, COST);
                throw new AssertionError("malformed or empty output was accepted");
            } catch (LocalTranslation.Problem expected) {}
        }
        try {
            LocalTranslation.checkedReply("疑似截断", 448, ignored -> 544);
            throw new AssertionError("output at the context limit was accepted");
        } catch (LocalTranslation.Problem expected) {}
        check(LocalTranslation.checkedReply(" 正常译文 ", 448, COST).equals("正常译文"));
        System.out.println("PASS long model input budgets, Unicode and newlines, malformed and incomplete replies");
    }
}
