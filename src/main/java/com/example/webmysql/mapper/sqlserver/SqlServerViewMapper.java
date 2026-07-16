package com.example.webmysql.mapper.sqlserver;

import com.example.webmysql.vo.ViewVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface SqlServerViewMapper {
    List<ViewVO> listViews(@Param("databaseName") String databaseName);

    int createView(@Param("databaseName") String safeDatabaseName,
                   @Param("fullTableName") String safeFullTableName,
                   @Param("viewDefinition") String viewDefinition);

    int dropView(@Param("databaseName") String safeDatabaseName,
                 @Param("fullTableName") String safeFullTableName);
}
