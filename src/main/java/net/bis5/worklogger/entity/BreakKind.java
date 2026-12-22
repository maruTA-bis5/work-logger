package net.bis5.worklogger.entity;

public enum BreakKind {
    BREAK("休憩"),
    LUNCH("昼休み"),
    PRIVATE_OUT("私用外出");

    private final String displayName;

    BreakKind(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
