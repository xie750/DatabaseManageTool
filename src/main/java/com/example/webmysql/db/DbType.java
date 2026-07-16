package com.example.webmysql.db;

import com.example.webmysql.common.BizException;

import java.util.Locale;

public enum DbType {
    MYSQL,
    SQL_SERVER,
    DM;

    public static DbType parseSupported(String value) {
        if (value == null) {
            throw new BizException("数据库类型不能为空");
        }
        DbType type;
        try {
            type = DbType.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BizException("当前数据库类型暂未支持");
        }
        if (type != MYSQL && type != SQL_SERVER && type != DM) {
            throw new BizException("当前数据库类型暂未支持");
        }
        return type;
    }
}
