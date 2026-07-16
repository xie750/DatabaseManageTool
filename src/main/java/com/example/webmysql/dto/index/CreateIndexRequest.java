package com.example.webmysql.dto.index;

/**
 * 创建索引请求。
 */
public class CreateIndexRequest {
    /**
     * 索引名。
     */
    private String indexName;

    /**
     * 索引类型：INDEX / UNIQUE / FULLTEXT。
     */
    private String indexType;

    /**
     * 是否唯一索引（indexType=UNIQUE 时为 true）。
     */
    private Boolean unique;

    /**
     * 索引字段列表（支持复合索引，顺序决定索引字段顺序）。
     */
    private java.util.List<String> columnNames;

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

    public Boolean getUnique() {
        return unique;
    }

    public void setUnique(Boolean unique) {
        this.unique = unique;
    }

    public java.util.List<String> getColumnNames() {
        return columnNames;
    }

    public void setColumnNames(java.util.List<String> columnNames) {
        this.columnNames = columnNames;
    }
}
