package com.example.webmysql.dto.sql;

import java.util.LinkedHashMap;
import java.util.Map;

public class SqlResultRow {
    private Map<String, Object> values = new LinkedHashMap<>();

    public Map<String, Object> getValues() {
        return values;
    }

    public void setValues(Map<String, Object> values) {
        this.values = values;
    }
}
