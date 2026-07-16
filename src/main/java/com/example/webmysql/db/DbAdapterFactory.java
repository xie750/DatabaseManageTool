package com.example.webmysql.db;

import com.example.webmysql.common.BizException;
import com.example.webmysql.db.adapter.DbAdapter;
import com.example.webmysql.db.dm.DmAdapter;
import com.example.webmysql.db.mysql.MySqlAdapter;
import com.example.webmysql.db.sqlserver.SqlServerAdapter;
import org.springframework.stereotype.Component;

@Component
public class DbAdapterFactory {
    private final MySqlAdapter mySqlAdapter;
    private final SqlServerAdapter sqlServerAdapter;
    private final DmAdapter dmAdapter;

    public DbAdapterFactory(MySqlAdapter mySqlAdapter,
                            SqlServerAdapter sqlServerAdapter,
                            DmAdapter dmAdapter) {
        this.mySqlAdapter = mySqlAdapter;
        this.sqlServerAdapter = sqlServerAdapter;
        this.dmAdapter = dmAdapter;
    }

    public DbAdapter get(DbType dbType) {
        if (dbType == DbType.MYSQL) {
            return mySqlAdapter;
        }
        if (dbType == DbType.SQL_SERVER) {
            return sqlServerAdapter;
        }
        if (dbType == DbType.DM) {
            return dmAdapter;
        }
        throw new BizException("当前数据库类型暂未支持");
    }
}
