package com.example.webmysql.mapper.sqlserver;

import com.example.webmysql.vo.IndexVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface SqlServerIndexMapper {
    List<IndexVO> listIndexes(@Param("databaseName") String databaseName,
                              @Param("tableName") String tableName);

    int createIndex(@Param("databaseName") String safeDatabaseName,
                    @Param("indexName") String safeIndexName,
                    @Param("fullTableName") String safeFullTableName,
                    @Param("quotedColumns") String safeQuotedColumns,
                    @Param("unique") boolean unique);

    int dropIndex(@Param("databaseName") String safeDatabaseName,
                  @Param("indexName") String safeIndexName,
                  @Param("fullTableName") String safeFullTableName);
}
