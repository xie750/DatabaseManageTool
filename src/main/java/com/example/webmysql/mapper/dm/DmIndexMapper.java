package com.example.webmysql.mapper.dm;

import com.example.webmysql.vo.IndexVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface DmIndexMapper {
    List<IndexVO> listIndexes(@Param("schemaName") String schemaName,
                              @Param("tableName") String tableName);

    int createIndex(@Param("schemaName") String schemaName,
                    @Param("indexName") String indexName,
                    @Param("fullTableName") String fullTableName,
                    @Param("quotedColumns") String quotedColumns,
                    @Param("unique") boolean unique);

    int dropIndex(@Param("schemaName") String schemaName,
                  @Param("tableName") String tableName,
                  @Param("indexName") String indexName);
}
