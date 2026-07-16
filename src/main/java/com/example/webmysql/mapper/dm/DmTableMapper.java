package com.example.webmysql.mapper.dm;

import com.example.webmysql.vo.ColumnVO;
import com.example.webmysql.vo.TableVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface DmTableMapper {
    List<TableVO> listTables(@Param("schemaName") String schemaName);

    List<ColumnVO> listColumns(@Param("schemaName") String schemaName,
                               @Param("tableName") String tableName);

    int createTable(@Param("schemaName") String schemaName,
                    @Param("fullTableName") String fullTableName,
                    @Param("columnsSql") String columnsSql);

    int renameTable(@Param("schemaName") String schemaName,
                    @Param("oldFullTableName") String oldFullTableName,
                    @Param("newTableName") String newTableName);

    int dropTable(@Param("schemaName") String schemaName,
                  @Param("fullTableName") String fullTableName);

    int addColumn(@Param("schemaName") String schemaName,
                  @Param("fullTableName") String fullTableName,
                  @Param("columnSql") String columnSql);

    int dropColumn(@Param("schemaName") String schemaName,
                   @Param("fullTableName") String fullTableName,
                   @Param("columnName") String columnName);

    int modifyColumn(@Param("schemaName") String schemaName,
                     @Param("fullTableName") String fullTableName,
                     @Param("columnSql") String columnSql);

    String findPrimaryKey(@Param("schemaName") String schemaName,
                          @Param("tableName") String tableName);

    String findTableComment(@Param("schemaName") String schemaName,
                            @Param("tableName") String tableName);
}
