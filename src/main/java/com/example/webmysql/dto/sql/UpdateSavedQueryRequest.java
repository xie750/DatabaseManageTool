package com.example.webmysql.dto.sql;

import jakarta.validation.constraints.NotBlank;

public class UpdateSavedQueryRequest {
    @NotBlank
    private String name;
    @NotBlank
    private String sqlText;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSqlText() {
        return sqlText;
    }

    public void setSqlText(String sqlText) {
        this.sqlText = sqlText;
    }
}
