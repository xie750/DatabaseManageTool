package com.example.webmysql.dto.database;

import jakarta.validation.constraints.NotBlank;

public class CreateDatabaseRequest {
    @NotBlank
    private String databaseName;
    @NotBlank
    private String charset;
    @NotBlank
    private String collation;

    public String getDatabaseName() {
        return databaseName;
    }

    public void setDatabaseName(String databaseName) {
        this.databaseName = databaseName;
    }

    public String getCharset() {
        return charset;
    }

    public void setCharset(String charset) {
        this.charset = charset;
    }

    public String getCollation() {
        return collation;
    }

    public void setCollation(String collation) {
        this.collation = collation;
    }
}
