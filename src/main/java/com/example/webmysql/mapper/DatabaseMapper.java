package com.example.webmysql.mapper;

import com.example.webmysql.vo.DatabaseVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface DatabaseMapper {
    List<DatabaseVO> listDatabases();

    int createDatabase(@Param("databaseName") String safeDatabaseName,
                       @Param("charset") String charset,
                       @Param("collation") String collation);

    int alterDatabase(@Param("databaseName") String safeDatabaseName,
                      @Param("charset") String charset,
                      @Param("collation") String collation);

    int dropDatabase(@Param("databaseName") String safeDatabaseName);
}
