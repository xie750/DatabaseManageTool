package com.example.webmysql.mapper.sqlserver;

import com.example.webmysql.vo.ColumnVO;
import com.example.webmysql.vo.TableVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface SqlServerTableMapper {
    List<TableVO> listTables(@Param("databaseName") String databaseName);

    List<ColumnVO> listColumns(@Param("databaseName") String databaseName,
                               @Param("tableName") String tableName);

    int createTable(@Param("databaseName") String safeDatabaseName,
                    @Param("fullTableName") String safeFullTableName,
                    @Param("columnsSql") String safeColumnsSql);

    int renameTable(@Param("databaseName") String safeDatabaseName,
                    @Param("oldFullTableName") String safeOldFullTableName,
                    @Param("newTableName") String safeNewTableName);

    int dropTable(@Param("databaseName") String safeDatabaseName,
                  @Param("fullTableName") String safeFullTableName);

    int addColumn(@Param("databaseName") String safeDatabaseName,
                  @Param("fullTableName") String safeFullTableName,
                  @Param("columnSql") String safeColumnSql);

    int dropColumn(@Param("databaseName") String safeDatabaseName,
                   @Param("fullTableName") String safeFullTableName,
                   @Param("columnName") String safeColumnName);

    int modifyColumn(@Param("databaseName") String safeDatabaseName,
                     @Param("fullTableName") String safeFullTableName,
                     @Param("columnSql") String safeColumnSql);

    String findPrimaryKey(@Param("databaseName") String databaseName,
                          @Param("tableName") String tableName);

    String findTableComment(@Param("databaseName") String databaseName,
                            @Param("tableName") String tableName);
}
