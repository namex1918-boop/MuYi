package com.mark.screenlingo;

public final class LocalChatCommandSmoke {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
    public static void main(String[] args) {
        check(LocalChatCommand.isHelp("/help"), "exact command");
        check(LocalChatCommand.isHelp("  /help  "), "trimmed command");
        check(!LocalChatCommand.isHelp("请翻译 /help"), "embedded command must translate normally");
        check(!LocalChatCommand.isHelp("/help now"), "arguments are not accepted");
        check(!LocalChatCommand.isHelp(null), "null is not a command");
        System.out.println("PASS /help exact command interception and ordinary-text guard");
    }
}
