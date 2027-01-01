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

    private ModelText() {}
}
