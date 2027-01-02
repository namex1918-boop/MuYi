package com.mark.screenlingo;

final class LocalChatCommand {
    private LocalChatCommand() {}
    static boolean isHelp(String value) { return value != null && "/help".equals(value.trim()); }
}
