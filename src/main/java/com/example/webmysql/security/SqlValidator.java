package com.example.webmysql.security;

import com.example.webmysql.common.BizException;

public class SqlValidator {

    private static final String[] ALLOWED_PREFIXES = {
        "SELECT", "SHOW", "DESCRIBE", "DESC", "EXPLAIN"
    };

    private static final String[] WRITE_ALLOWED_PREFIXES = {
        "SELECT", "WITH", "SHOW", "DESCRIBE", "DESC", "EXPLAIN",
        "INSERT", "UPDATE", "DELETE"
    };

    private static final String[] DML_DDL_KEYWORDS = {
        "INSERT", "UPDATE", "DELETE", "DROP", "ALTER", "CREATE",
        "TRUNCATE", "CALL", "EXEC", "USE", "RENAME", "GRANT", "REVOKE",
        "REPLACE"
    };

    private static final String[] WRITE_BLOCKED_KEYWORDS = {
        "BACKUP", "RESTORE", "ALTER LOGIN", "ALTER SERVER", "ALTER SYSTEM",
        "CREATE LOGIN", "CREATE USER", "DROP USER", "DROP LOGIN", "DROP DATABASE",
        "TRUNCATE", "CALL", "EXEC", "USE", "GRANT", "REVOKE", "RECONFIGURE",
        "SHUTDOWN", "REPLACE"
    };

    private static final int MAX_SQL_LENGTH = 65535;
    private static final int MAX_RESULT_ROWS = 500;

    private SqlValidator() {
    }

    public static void validate(String sql) {
        validate(sql, false);
    }

    public static void validate(String sql, boolean allowWrite) {
        if (sql == null || sql.isBlank()) {
            throw new BizException("SQL 语句不能为空");
        }

        String trimmed = sql.trim();

        if (trimmed.length() > MAX_SQL_LENGTH) {
            throw new BizException("SQL 语句过长，最大支持 " + MAX_SQL_LENGTH + " 字符");
        }

        String firstStatement = extractFirstStatement(trimmed);

        String upper = firstStatement.toUpperCase();
        boolean allowed = startsWithAnyAllowedPrefix(upper, allowWrite ? WRITE_ALLOWED_PREFIXES : ALLOWED_PREFIXES);
        if (!allowed) {
            throw new BizException(allowWrite
                    ? "不允许执行此类型的 SQL 语句"
                    : "不允许执行此类型的 SQL 语句，仅允许 SELECT、SHOW、DESCRIBE、EXPLAIN");
        }

        String stripped = stripCommentsAndStrings(firstStatement);
        for (String keyword : allowWrite ? WRITE_BLOCKED_KEYWORDS : DML_DDL_KEYWORDS) {
            if (containsKeyword(stripped, keyword)) {
                throw new BizException("SQL 中包含不允许的关键字：" + keyword);
            }
        }

        int semicolonCount = countSemicolonsOutsideStrings(trimmed);
        if (semicolonCount > 1 || (semicolonCount == 1 && !trimmed.trim().endsWith(";"))) {
            throw new BizException("不支持执行多条 SQL 语句");
        }
    }

    public static int getMaxResultRows() {
        return MAX_RESULT_ROWS;
    }

    private static boolean startsWithAnyAllowedPrefix(String upperSql, String[] prefixes) {
        for (String prefix : prefixes) {
            if (upperSql.startsWith(prefix + " ") || upperSql.startsWith(prefix + "(") || upperSql.equals(prefix)) {
                return true;
            }
        }
        return false;
    }

    private static String extractFirstStatement(String sql) {
        StringBuilder result = new StringBuilder();
        boolean inString = false;
        char stringChar = 0;

        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);

            if (!inString && (c == '\'' || c == '"' || c == '`')) {
                inString = true;
                stringChar = c;
                result.append(c);
            } else if (inString && c == stringChar) {
                inString = false;
                result.append(c);
            } else if (!inString && c == ';') {
                break;
            } else if (!inString && c == '-' && i + 1 < sql.length() && sql.charAt(i + 1) == '-') {
                while (i < sql.length() && sql.charAt(i) != '\n') i++;
                continue;
            } else if (!inString && c == '/' && i + 1 < sql.length() && sql.charAt(i + 1) == '*') {
                i += 2;
                while (i < sql.length() - 1 && !(sql.charAt(i) == '*' && sql.charAt(i + 1) == '/')) i++;
                i++;
                continue;
            } else {
                result.append(c);
            }
        }

        return result.toString().trim();
    }

    private static String stripCommentsAndStrings(String sql) {
        StringBuilder result = new StringBuilder();
        boolean inString = false;
        char stringChar = 0;

        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);

            if (!inString && (c == '\'' || c == '"' || c == '`')) {
                inString = true;
                stringChar = c;
            } else if (inString && c == stringChar) {
                inString = false;
            } else if (!inString && c == '-' && i + 1 < sql.length() && sql.charAt(i + 1) == '-') {
                while (i < sql.length() && sql.charAt(i) != '\n') i++;
                continue;
            } else if (!inString && c == '/' && i + 1 < sql.length() && sql.charAt(i + 1) == '*') {
                i += 2;
                while (i < sql.length() - 1 && !(sql.charAt(i) == '*' && sql.charAt(i + 1) == '/')) i++;
                i++;
                continue;
            } else {
                result.append(c);
            }
        }

        return result.toString();
    }

    private static boolean containsKeyword(String text, String keyword) {
        String upper = text.toUpperCase();
        String upperKeyword = keyword.toUpperCase();
        int index = 0;
        while ((index = upper.indexOf(upperKeyword, index)) != -1) {
            boolean beforeOk = index == 0 || !Character.isLetterOrDigit(upper.charAt(index - 1));
            int afterIndex = index + upperKeyword.length();
            boolean afterOk = afterIndex >= upper.length() || !Character.isLetterOrDigit(upper.charAt(afterIndex));
            if (beforeOk && afterOk) {
                return true;
            }
            index += upperKeyword.length();
        }
        return false;
    }

    private static int countSemicolonsOutsideStrings(String sql) {
        int count = 0;
        boolean inString = false;
        char stringChar = 0;

        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);
            if (!inString && (c == '\'' || c == '"' || c == '`')) {
                inString = true;
                stringChar = c;
            } else if (inString && c == stringChar) {
                inString = false;
            } else if (!inString && c == ';') {
                count++;
            }
        }
        return count;
    }
}
