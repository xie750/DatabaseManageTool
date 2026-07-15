package com.example.webmysql.security;

import com.example.webmysql.common.BizException;

import java.util.regex.Pattern;

public final class SqlIdentifierValidator {
    private static final Pattern IDENTIFIER = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]{0,63}$");

    private SqlIdentifierValidator() {
    }

    public static void validate(String name, String label) {
        if (name == null || !IDENTIFIER.matcher(name).matches()) {
            throw new BizException(label + "不合法，只能包含字母、数字、下划线，且不能以数字开头");
        }
    }
}
