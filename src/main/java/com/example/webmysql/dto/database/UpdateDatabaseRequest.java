package com.example.webmysql.dto.database;

import jakarta.validation.constraints.NotBlank;

public class UpdateDatabaseRequest {
    @NotBlank
    private String charset;
    @NotBlank
    private String collation;
    private Boolean confirm;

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

    public Boolean getConfirm() {
        return confirm;
    }

    public void setConfirm(Boolean confirm) {
        this.confirm = confirm;
    }
}
