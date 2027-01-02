package com.mark.screenlingo;

public final class LocalModelProfileSmoke {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
    public static void main(String[] args) {
        LocalModelProfile qwen = LocalModelProfile.fromLabel("qwen3_thinking_4b_q4_block128_ekv2048.task");
        check(!qwen.noThinkSupported, "MediaPipe 0.10.27 must not claim Qwen3 toggle support");
        check(qwen.userPrompt("翻译").equals("翻译"), "Qwen3 prompt must not get guessed control text");
        LocalModelProfile gemma = LocalModelProfile.fromLabel("Gemma 3 1B INT4");
        check(!gemma.noThinkSupported && gemma.userPrompt("翻译").equals("翻译"), "Gemma must not receive Qwen control");
        LocalModelProfile unknown = LocalModelProfile.fromLabel("custom.task");
        check(!unknown.noThinkSupported, "Unknown model must not receive guessed control");
        System.out.println("PASS model-family thinking control is opt-in and isolated");
    }
}
