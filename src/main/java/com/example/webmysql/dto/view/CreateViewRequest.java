package com.example.webmysql.dto.view;

/**
 * 创建视图请求。
 */
public class CreateViewRequest {
    /**
     * 视图名。
     */
    private String viewName;

    /**
     * 视图定义 SQL（SELECT 语句）。
     */
    private String viewDefinition;

    /**
     * 视图备注。
     */
    private String comment;

    public String getViewName() {
        return viewName;
    }

    public void setViewName(String viewName) {
        this.viewName = viewName;
    }

    public String getViewDefinition() {
        return viewDefinition;
    }

    public void setViewDefinition(String viewDefinition) {
        this.viewDefinition = viewDefinition;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }
}
