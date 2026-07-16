package com.example.webmysql.mapper.sqlserver;

import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

public interface SqlServerDataMapper {
    List<Map<String, Object>> pageRows(@Param("databaseName") String safeDatabaseName,
                                       @Param("fullTableName") String safeFullTableName,
                                       @Param("limit") int limit,
                                       @Param("offset") int offset);

    long countRows(@Param("databaseName") String safeDatabaseName,
                   @Param("fullTableName") String safeFullTableName);

    int insertRow(@Param("databaseName") String safeDatabaseName,
                  @Param("fullTableName") String safeFullTableName,
                  @Param("columnsSql") String safeColumnsSql,
                  @Param("valuesSql") String safeValuesSql,
                  @Param("row") Map<String, Object> row);

    int updateRowByPk(@Param("databaseName") String safeDatabaseName,
                      @Param("fullTableName") String safeFullTableName,
                      @Param("setSql") String safeSetSql,
                      @Param("pkName") String safePkName,
                      @Param("pkValue") Object pkValue,
                      @Param("row") Map<String, Object> row);

    int deleteRowByPk(@Param("databaseName") String safeDatabaseName,
                      @Param("fullTableName") String safeFullTableName,
                      @Param("pkName") String safePkName,
                      @Param("pkValue") Object pkValue);
}
