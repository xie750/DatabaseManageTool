package com.example.webmysql.security;

import com.example.webmysql.common.BizException;

import java.util.Map;
import java.util.Set;

public final class MysqlCharsetValidator {
    private static final Map<String, Set<String>> ALLOWED = Map.of(
            "utf8mb4", Set.of("utf8mb4_general_ci", "utf8mb4_unicode_ci", "utf8mb4_0900_ai_ci"),
            "utf8", Set.of("utf8_general_ci", "utf8_unicode_ci")
    );

    private MysqlCharsetValidator() {
    }

    public static void validate(String charset, String collation) {
        if (!ALLOWED.containsKey(charset) || !ALLOWED.get(charset).contains(collation)) {
            throw new BizException("字符集或排序规则不在白名单中");
        }
    }
}
