package com.example.webmysql.mapper;

import com.example.webmysql.vo.ColumnVO;
import com.example.webmysql.vo.TableVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface TableMapper {
    List<TableVO> listTables(@Param("databaseName") String databaseName);

    List<ColumnVO> listColumns(@Param("databaseName") String databaseName,
                               @Param("tableName") String tableName);

    int createTable(@Param("fullTableName") String safeFullTableName,
                    @Param("columnsSql") String safeColumnsSql,
                    @Param("comment") String comment);

    int renameTable(@Param("oldFullTableName") String safeOldFullTableName,
                    @Param("newFullTableName") String safeNewFullTableName);

    int alterTableComment(@Param("fullTableName") String safeFullTableName,
                          @Param("comment") String comment);

    int dropTable(@Param("fullTableName") String safeFullTableName);

    int addColumn(@Param("fullTableName") String safeFullTableName,
                  @Param("columnSql") String safeColumnSql);

    int dropColumn(@Param("fullTableName") String safeFullTableName,
                   @Param("columnName") String safeColumnName);

    int modifyColumn(@Param("fullTableName") String safeFullTableName,
                     @Param("columnSql") String safeColumnSql);
}
