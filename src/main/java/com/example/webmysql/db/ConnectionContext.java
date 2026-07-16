package com.example.webmysql.db;

import com.example.webmysql.db.adapter.DbAdapter;
import com.zaxxer.hikari.HikariDataSource;
import org.apache.ibatis.session.SqlSessionFactory;

import java.util.Set;

public class ConnectionContext {
    private String connectionId;
    private String connectionKey;
    private DbType dbType;
    private HikariDataSource dataSource;
    private SqlSessionFactory sqlSessionFactory;
    private DbAdapter adapter;
    private Set<DbFeature> supportedFeatures;

    public String getConnectionId() {
        return connectionId;
    }

    public void setConnectionId(String connectionId) {
        this.connectionId = connectionId;
    }

    public String getConnectionKey() {
        return connectionKey;
    }

    public void setConnectionKey(String connectionKey) {
        this.connectionKey = connectionKey;
    }

    public DbType getDbType() {
        return dbType;
    }

    public void setDbType(DbType dbType) {
        this.dbType = dbType;
    }

    public HikariDataSource getDataSource() {
        return dataSource;
    }

    public void setDataSource(HikariDataSource dataSource) {
        this.dataSource = dataSource;
    }

    public SqlSessionFactory getSqlSessionFactory() {
        return sqlSessionFactory;
    }

    public void setSqlSessionFactory(SqlSessionFactory sqlSessionFactory) {
        this.sqlSessionFactory = sqlSessionFactory;
    }

    public DbAdapter getAdapter() {
        return adapter;
    }

    public void setAdapter(DbAdapter adapter) {
        this.adapter = adapter;
    }

    public Set<DbFeature> getSupportedFeatures() {
        return supportedFeatures;
    }

    public void setSupportedFeatures(Set<DbFeature> supportedFeatures) {
        this.supportedFeatures = supportedFeatures;
    }
}
