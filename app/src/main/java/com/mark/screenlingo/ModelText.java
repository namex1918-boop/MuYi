package com.mark.screenlingo;

final class ModelText {
    static int tokenCount(int count) {
        if (count <= 0) throw new IllegalStateException("Invalid model token count");
        return count;
    }

    static boolean malformed(String text) {
        for (int i = 0; i < text.length();) {
            int c = text.codePointAt(i);
            if (c == '\ufffd' || (c >= Character.MIN_SURROGATE && c <= Character.MAX_SURROGATE)
                    || (Character.isISOControl(c) && c != '\n' && c != '\r' && c != '\t')) {
                return true;
            }
            i += Character.charCount(c);
        }
        return false;
    }

    /** Hide a documented thinking channel from the visible answer without claiming it was disabled. */
    static String visibleAnswer(String text) {
        if (text == null) return "";
        String value = text;
        int start = value.indexOf("<think>");
        while (start >= 0) {
            int end = value.indexOf("</think>", start + 7);
            if (end < 0) return value.substring(0, start).trim();
            value = value.substring(0, start) + value.substring(end + 8);
            start = value.indexOf("<think>");
        }
        return value.replaceAll("<\\|(?:im_start|im_end|assistant|user)\\|>", "").trim();
    }

    private ModelText() {}
}
