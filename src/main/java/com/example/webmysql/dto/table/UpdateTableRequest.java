package com.example.webmysql.dto.table;

/**
 * 表结构修改请求。
 * 前端提交一个操作列表，后端按顺序逐条执行 ALTER TABLE，
 * 所有操作在同一个请求中原子完成。
 */
public class UpdateTableRequest {
    /**
     * 要执行的操作列表，按顺序执行。
     * 至少需要包含一个操作。
     */
    private java.util.List<TableOperation> operations;

    /**
     * 危险操作二次确认参数。
     * 修改表结构属于高危操作，前端必须传递 confirm=true。
     */
    private Boolean confirm;

    public java.util.List<TableOperation> getOperations() {
        return operations;
    }

    public void setOperations(java.util.List<TableOperation> operations) {
        this.operations = operations;
    }

    public Boolean getConfirm() {
        return confirm;
    }

    public void setConfirm(Boolean confirm) {
        this.confirm = confirm;
    }
}
