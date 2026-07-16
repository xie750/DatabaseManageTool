package com.example.webmysql.vo;

public class IndexVO {
    private String indexName;
    private String indexType;       // PRIMARY / UNIQUE / INDEX / FULLTEXT
    private String columnName;
    private Integer ordinalPosition; // 字段在索引中的顺序（用于复合索引）
    private Boolean unique;          // 是否唯一索引

    public String getIndexName() {
        return indexName;
    }

    public void setIndexName(String indexName) {
        this.indexName = indexName;
    }

    public String getIndexType() {
        return indexType;
    }

    public void setIndexType(String indexType) {
        this.indexType = indexType;
    }

    public String getColumnName() {
        return columnName;
    }

    public void setColumnName(String columnName) {
        this.columnName = columnName;
    }

    public Integer getOrdinalPosition() {
        return ordinalPosition;
    }

    public void setOrdinalPosition(Integer ordinalPosition) {
        this.ordinalPosition = ordinalPosition;
    }

    public Boolean getUnique() {
        return unique;
    }

    public void setUnique(Boolean unique) {
        this.unique = unique;
    }
}
