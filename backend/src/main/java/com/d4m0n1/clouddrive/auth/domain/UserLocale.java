package com.d4m0n1.clouddrive.auth.domain;

public enum UserLocale {
    RU("ru"),
    EN("en");

    private final String code;

    UserLocale(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static UserLocale fromCode(String code) {
        for (UserLocale locale : values()) {
            if (locale.code.equals(code)) {
                return locale;
            }
        }
        throw new IllegalArgumentException("Unknown locale: " + code);
    }
}
