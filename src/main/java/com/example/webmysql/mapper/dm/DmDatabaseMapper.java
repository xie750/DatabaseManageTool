package com.example.webmysql.mapper.dm;

import com.example.webmysql.vo.DatabaseVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface DmDatabaseMapper {
    List<DatabaseVO> listDatabases();

    int createDatabase(@Param("schemaName") String safeSchemaName);

    int dropDatabase(@Param("schemaName") String safeSchemaName);
}
