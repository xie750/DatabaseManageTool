package com.example.webmysql.mapper.sqlserver;

import com.example.webmysql.vo.DatabaseVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface SqlServerDatabaseMapper {
    List<DatabaseVO> listDatabases();

    int createDatabase(@Param("databaseName") String safeDatabaseName);

    int dropDatabase(@Param("databaseName") String safeDatabaseName);
}
