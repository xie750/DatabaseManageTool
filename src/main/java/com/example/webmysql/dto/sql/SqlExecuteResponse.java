package com.example.webmysql.dto.sql;

import java.util.List;

public class SqlExecuteResponse {
    private boolean success;
    private String error;
    private int affectedRows;
    private long elapsedMs;
    private List<SqlResultColumn> columns;
    private List<SqlResultRow> rows;
    private long totalRows;
    private int page;
    private int pageSize;

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public int getAffectedRows() {
        return affectedRows;
    }

    public void setAffectedRows(int affectedRows) {
        this.affectedRows = affectedRows;
    }

    public long getElapsedMs() {
        return elapsedMs;
    }

    public void setElapsedMs(long elapsedMs) {
        this.elapsedMs = elapsedMs;
    }

    public List<SqlResultColumn> getColumns() {
        return columns;
    }

    public void setColumns(List<SqlResultColumn> columns) {
        this.columns = columns;
    }

    public List<SqlResultRow> getRows() {
        return rows;
    }

    public void setRows(List<SqlResultRow> rows) {
        this.rows = rows;
    }

    public long getTotalRows() {
        return totalRows;
    }

    public void setTotalRows(long totalRows) {
        this.totalRows = totalRows;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    public int getPageSize() {
        return pageSize;
    }

    public void setPageSize(int pageSize) {
        this.pageSize = pageSize;
    }
}
