package com.example.webmysql.db;

import com.example.webmysql.common.BizException;
import com.example.webmysql.db.adapter.DbAdapter;
import com.example.webmysql.db.mysql.MySqlAdapter;
import com.example.webmysql.db.sqlserver.SqlServerAdapter;
import org.springframework.stereotype.Component;

@Component
public class DbAdapterFactory {
    private final MySqlAdapter mySqlAdapter;
    private final SqlServerAdapter sqlServerAdapter;

    public DbAdapterFactory(MySqlAdapter mySqlAdapter,
                            SqlServerAdapter sqlServerAdapter) {
        this.mySqlAdapter = mySqlAdapter;
        this.sqlServerAdapter = sqlServerAdapter;
    }

    public DbAdapter get(DbType dbType) {
        if (dbType == DbType.MYSQL) {
            return mySqlAdapter;
        }
        if (dbType == DbType.SQL_SERVER) {
            return sqlServerAdapter;
        }
        throw new BizException("当前数据库类型暂未支持");
    }
}
