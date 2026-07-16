package com.example.webmysql.mapper.dm;

import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

public interface DmDataMapper {
    List<Map<String, Object>> pageRows(@Param("schemaName") String schemaName,
                                       @Param("fullTableName") String fullTableName,
                                       @Param("limit") int limit,
                                       @Param("offset") int offset);

    long countRows(@Param("schemaName") String schemaName,
                   @Param("fullTableName") String fullTableName);

    int insertRow(@Param("schemaName") String schemaName,
                  @Param("fullTableName") String fullTableName,
                  @Param("columnsSql") String columnsSql,
                  @Param("valuesSql") String valuesSql,
                  @Param("row") Map<String, Object> row);

    int updateRowByPk(@Param("schemaName") String schemaName,
                      @Param("fullTableName") String fullTableName,
                      @Param("setSql") String setSql,
                      @Param("pkName") String pkName,
                      @Param("pkValue") Object pkValue,
                      @Param("row") Map<String, Object> row);

    int deleteRowByPk(@Param("schemaName") String schemaName,
                      @Param("fullTableName") String fullTableName,
                      @Param("pkName") String pkName,
                      @Param("pkValue") Object pkValue);
}
