package com.example.webmysql.vo.er;

import java.util.ArrayList;
import java.util.List;

public class ErTableVO {
    private String id;
    private String name;
    private String comment;
    private Long rowsCount;
    private Integer width = 280;
    private Boolean collapsed = false;
    private List<ErColumnVO> columns = new ArrayList<>();

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public Long getRowsCount() {
        return rowsCount;
    }

    public void setRowsCount(Long rowsCount) {
        this.rowsCount = rowsCount;
    }

    public Integer getWidth() {
        return width;
    }

    public void setWidth(Integer width) {
        this.width = width;
    }

    public Boolean getCollapsed() {
        return collapsed;
    }

    public void setCollapsed(Boolean collapsed) {
        this.collapsed = collapsed;
    }

    public List<ErColumnVO> getColumns() {
        return columns;
    }

    public void setColumns(List<ErColumnVO> columns) {
        this.columns = columns;
    }
}
