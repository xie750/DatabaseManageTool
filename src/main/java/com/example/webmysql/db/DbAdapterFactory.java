package com.example.webmysql.db;

import com.example.webmysql.common.BizException;
import com.example.webmysql.db.adapter.DbAdapter;
import com.example.webmysql.db.mysql.MySqlAdapter;
import org.springframework.stereotype.Component;

@Component
public class DbAdapterFactory {
    private final MySqlAdapter mySqlAdapter;

    public DbAdapterFactory(MySqlAdapter mySqlAdapter) {
        this.mySqlAdapter = mySqlAdapter;
    }

    public DbAdapter get(DbType dbType) {
        if (dbType == DbType.MYSQL) {
            return mySqlAdapter;
        }
        throw new BizException("当前数据库类型暂未支持");
    }
}
