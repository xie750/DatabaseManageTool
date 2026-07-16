package com.example.webmysql.dto.database;

public class CreateFunctionRequest {
    private String functionName;
    private String functionDefinition;

    public String getFunctionName() {
        return functionName;
    }

    public void setFunctionName(String functionName) {
        this.functionName = functionName;
    }

    public String getFunctionDefinition() {
        return functionDefinition;
    }

    public void setFunctionDefinition(String functionDefinition) {
        this.functionDefinition = functionDefinition;
    }
}
