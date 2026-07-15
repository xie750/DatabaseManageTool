package com.example.webmysql.dto.data;

import java.util.Map;

public class RowCreateRequest {
    private Map<String, Object> row;

    public Map<String, Object> getRow() {
        return row;
    }

    public void setRow(Map<String, Object> row) {
        this.row = row;
    }
}
