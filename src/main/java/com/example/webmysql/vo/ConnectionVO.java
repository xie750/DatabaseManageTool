package com.example.webmysql.vo;

import com.example.webmysql.db.DbFeature;
import com.example.webmysql.db.DbType;

import java.util.Set;

public class ConnectionVO {
    private String connectionId;
    private String connectionKey;
    private DbType dbType;
    private String host;
    private Integer port;
    private String username;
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

    public String getHost() {
        return host;
    }

    public void setHost(String host) {
        this.host = host;
    }

    public Integer getPort() {
        return port;
    }

    public void setPort(Integer port) {
        this.port = port;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public Set<DbFeature> getSupportedFeatures() {
        return supportedFeatures;
    }

    public void setSupportedFeatures(Set<DbFeature> supportedFeatures) {
        this.supportedFeatures = supportedFeatures;
    }
}
