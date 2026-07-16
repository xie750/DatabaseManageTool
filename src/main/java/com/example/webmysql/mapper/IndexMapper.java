package com.example.webmysql.mapper;

import com.example.webmysql.vo.IndexVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface IndexMapper {

    List<IndexVO> listIndexes(@Param("fullTableName") String fullTableName);

    int createIndex(@Param("indexName") String indexName,
                    @Param("fullTableName") String fullTableName,
                    @Param("quotedColumns") String quotedColumns,
                    @Param("indexType") String indexType,
                    @Param("unique") boolean unique);

    int dropIndex(@Param("indexName") String indexName,
                  @Param("fullTableName") String fullTableName);
}
