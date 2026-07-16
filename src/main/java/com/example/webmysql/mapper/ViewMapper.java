package com.example.webmysql.mapper;

import com.example.webmysql.vo.ViewVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ViewMapper {

    List<ViewVO> listViews(@Param("databaseName") String databaseName);

    int createView(@Param("fullTableName") String fullTableName,
                   @Param("viewDefinition") String viewDefinition,
                   @Param("comment") String comment);

    int dropView(@Param("fullTableName") String fullTableName);
}
