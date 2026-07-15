package com.example.webmysql.mapper;

import org.apache.ibatis.annotations.Param;

public interface MetadataMapper {
    String findPrimaryKey(@Param("databaseName") String databaseName,
                          @Param("tableName") String tableName);

    String findTableComment(@Param("databaseName") String databaseName,
                            @Param("tableName") String tableName);
}
