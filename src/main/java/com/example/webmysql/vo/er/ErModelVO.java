package com.example.webmysql.vo.er;

import java.util.ArrayList;
import java.util.List;

public class ErModelVO {
    private String connectionId;
    private String database;
    private List<ErTableVO> tables = new ArrayList<>();
    private List<ErRelationVO> relations = new ArrayList<>();

    public String getConnectionId() {
        return connectionId;
    }

    public void setConnectionId(String connectionId) {
        this.connectionId = connectionId;
    }

    public String getDatabase() {
        return database;
    }

    public void setDatabase(String database) {
        this.database = database;
    }

    public List<ErTableVO> getTables() {
        return tables;
    }

    public void setTables(List<ErTableVO> tables) {
        this.tables = tables;
    }

    public List<ErRelationVO> getRelations() {
        return relations;
    }

    public void setRelations(List<ErRelationVO> relations) {
        this.relations = relations;
    }
}
