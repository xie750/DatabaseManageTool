package com.example.webmysql.service.impl;

import com.example.webmysql.common.BizException;
import com.example.webmysql.db.ConnectionContext;
import com.example.webmysql.db.ConnectionRegistry;
import com.example.webmysql.db.DbFeature;
import com.example.webmysql.db.DbType;
import com.example.webmysql.security.SqlIdentifierValidator;
import com.example.webmysql.service.ErDiagramService;
import com.example.webmysql.vo.ColumnVO;
import com.example.webmysql.vo.TableVO;
import com.example.webmysql.vo.er.ErColumnVO;
import com.example.webmysql.vo.er.ErModelVO;
import com.example.webmysql.vo.er.ErRelationVO;
import com.example.webmysql.vo.er.ErTableVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ErDiagramServiceImpl implements ErDiagramService {
    private static final Logger log = LoggerFactory.getLogger(ErDiagramServiceImpl.class);

    private final ConnectionRegistry registry;

    public ErDiagramServiceImpl(ConnectionRegistry registry) {
        this.registry = registry;
    }

    @Override
    public ErModelVO getErModel(String connectionId, String databaseName) {
        ConnectionContext context = registry.require(connectionId);
        requireFeature(context, DbFeature.TABLE_LIST);
        SqlIdentifierValidator.validate(databaseName, "数据库名");

        List<TableVO> sourceTables = context.getAdapter().listTables(context, databaseName);
        List<ErRelationVO> relations = readForeignKeys(context, databaseName, sourceTables);
        Set<String> foreignKeyColumns = relations.stream()
                .map(relation -> columnKey(relation.getSourceTable(), relation.getSourceColumn()))
                .collect(Collectors.toSet());

        List<ErTableVO> tables = new ArrayList<>();
        for (TableVO table : sourceTables) {
            ErTableVO erTable = new ErTableVO();
            erTable.setId("table:" + table.getName());
            erTable.setName(table.getName());
            erTable.setComment(table.getComment());
            erTable.setRowsCount(table.getRowsCount());
            erTable.setColumns(readColumns(context, databaseName, table.getName(), foreignKeyColumns));
            tables.add(erTable);
        }

        ErModelVO model = new ErModelVO();
        model.setConnectionId(connectionId);
        model.setDatabase(databaseName);
        model.setTables(tables);
        model.setRelations(relations);
        return model;
    }

    private List<ErColumnVO> readColumns(ConnectionContext context,
                                         String databaseName,
                                         String tableName,
                                         Set<String> foreignKeyColumns) {
        try {
            List<ColumnVO> columns = context.getAdapter().listColumns(context, databaseName, tableName);
            if (columns == null) {
                return List.of();
            }
            return columns.stream()
                    .map(column -> toErColumn(tableName, column, foreignKeyColumns))
                    .toList();
        } catch (Exception ex) {
            log.warn("ER 图读取表字段失败，database={}, table={}", databaseName, tableName, ex);
            return List.of();
        }
    }

    private ErColumnVO toErColumn(String tableName, ColumnVO column, Set<String> foreignKeyColumns) {
        ErColumnVO erColumn = new ErColumnVO();
        erColumn.setId(tableName + "." + column.getName());
        erColumn.setName(column.getName());
        erColumn.setDataType(column.getColumnType() != null && !column.getColumnType().isBlank()
                ? column.getColumnType()
                : column.getDataType());
        erColumn.setNullable(Boolean.TRUE.equals(column.getNullable()));
        erColumn.setPrimaryKey(Boolean.TRUE.equals(column.getPrimaryKey()));
        erColumn.setForeignKey(foreignKeyColumns.contains(columnKey(tableName, column.getName())));
        erColumn.setAutoIncrement(Boolean.TRUE.equals(column.getAutoIncrement()));
        erColumn.setComment(column.getComment());
        return erColumn;
    }

    private List<ErRelationVO> readForeignKeys(ConnectionContext context, String databaseName, List<TableVO> tables) {
        try {
            if (context.getDbType() == DbType.MYSQL) {
                return readMySqlForeignKeys(context, databaseName);
            }

            List<ErRelationVO> relations = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            try (Connection connection = context.getDataSource().getConnection()) {
                DatabaseMetaData metadata = connection.getMetaData();
                for (TableVO table : tables) {
                    readForeignKeysForTable(metadata, context.getDbType(), databaseName, table.getName(), relations, seen);
                }
            }
            return relations;
        } catch (Exception ex) {
            // 外键元数据在不同驱动上的支持差异较大，失败时不应阻断表和字段展示。
            log.warn("ER 图读取外键失败，database={}", databaseName, ex);
            return List.of();
        }
    }

    private List<ErRelationVO> readMySqlForeignKeys(ConnectionContext context, String databaseName) throws SQLException {
        String sql = """
                SELECT
                    k.CONSTRAINT_NAME,
                    k.TABLE_NAME AS SOURCE_TABLE,
                    k.COLUMN_NAME AS SOURCE_COLUMN,
                    k.REFERENCED_TABLE_NAME AS TARGET_TABLE,
                    k.REFERENCED_COLUMN_NAME AS TARGET_COLUMN,
                    r.UPDATE_RULE,
                    r.DELETE_RULE
                FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE k
                LEFT JOIN INFORMATION_SCHEMA.REFERENTIAL_CONSTRAINTS r
                    ON r.CONSTRAINT_SCHEMA = k.CONSTRAINT_SCHEMA
                   AND r.CONSTRAINT_NAME = k.CONSTRAINT_NAME
                   AND r.TABLE_NAME = k.TABLE_NAME
                WHERE k.CONSTRAINT_SCHEMA = ?
                  AND k.REFERENCED_TABLE_NAME IS NOT NULL
                ORDER BY k.TABLE_NAME, k.CONSTRAINT_NAME, k.ORDINAL_POSITION
                """;
        List<ErRelationVO> relations = new ArrayList<>();
        try (Connection connection = context.getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, databaseName);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    relations.add(toMySqlRelation(rs));
                }
            }
        }
        return relations;
    }

    private ErRelationVO toMySqlRelation(ResultSet rs) throws SQLException {
        String sourceTable = rs.getString("SOURCE_TABLE");
        String sourceColumn = rs.getString("SOURCE_COLUMN");
        String targetTable = rs.getString("TARGET_TABLE");
        String targetColumn = rs.getString("TARGET_COLUMN");
        String name = rs.getString("CONSTRAINT_NAME");

        ErRelationVO relation = new ErRelationVO();
        relation.setName(name == null || name.isBlank() ? sourceTable + "_" + sourceColumn + "_fk" : name);
        relation.setSourceTable(sourceTable);
        relation.setSourceColumn(sourceColumn);
        relation.setTargetTable(targetTable);
        relation.setTargetColumn(targetColumn);
        relation.setUpdateRule(defaultRule(rs.getString("UPDATE_RULE")));
        relation.setDeleteRule(defaultRule(rs.getString("DELETE_RULE")));
        relation.setRelationType("PHYSICAL");
        relation.setId(safeId("fk_" + relation.getName() + "_" + sourceTable + "_" + sourceColumn));
        return relation;
    }

    private String defaultRule(String value) {
        return value == null || value.isBlank() ? "UNKNOWN" : value;
    }

    private void readForeignKeysForTable(DatabaseMetaData metadata,
                                         DbType dbType,
                                         String databaseName,
                                         String tableName,
                                         List<ErRelationVO> relations,
                                         Set<String> seen) throws SQLException {
        List<MetadataScope> scopes = metadataScopes(dbType, databaseName);
        for (MetadataScope scope : scopes) {
            try (ResultSet rs = metadata.getImportedKeys(scope.catalog(), scope.schema(), normalizeTableName(dbType, tableName))) {
                while (rs.next()) {
                    ErRelationVO relation = toRelation(rs);
                    String key = relation.getSourceTable() + "." + relation.getSourceColumn()
                            + "->" + relation.getTargetTable() + "." + relation.getTargetColumn();
                    if (seen.add(key)) {
                        relations.add(relation);
                    }
                }
            }
        }
    }

    private List<MetadataScope> metadataScopes(DbType dbType, String databaseName) {
        if (dbType == DbType.MYSQL) {
            return List.of(new MetadataScope(databaseName, null), new MetadataScope(null, databaseName));
        }
        if (dbType == DbType.SQL_SERVER) {
            return List.of(new MetadataScope(databaseName, "dbo"), new MetadataScope(databaseName, null), new MetadataScope(null, "dbo"));
        }
        if (dbType == DbType.DM) {
            String schema = databaseName.toUpperCase(Locale.ROOT);
            return List.of(new MetadataScope(null, schema), new MetadataScope(databaseName, schema));
        }
        return List.of(new MetadataScope(databaseName, null), new MetadataScope(null, databaseName), new MetadataScope(null, null));
    }

    private String normalizeTableName(DbType dbType, String tableName) {
        return dbType == DbType.DM ? tableName.toUpperCase(Locale.ROOT) : tableName;
    }

    private ErRelationVO toRelation(ResultSet rs) throws SQLException {
        String sourceTable = rs.getString("FKTABLE_NAME");
        String sourceColumn = rs.getString("FKCOLUMN_NAME");
        String targetTable = rs.getString("PKTABLE_NAME");
        String targetColumn = rs.getString("PKCOLUMN_NAME");
        String name = rs.getString("FK_NAME");

        ErRelationVO relation = new ErRelationVO();
        relation.setName(name == null || name.isBlank() ? sourceTable + "_" + sourceColumn + "_fk" : name);
        relation.setSourceTable(sourceTable);
        relation.setSourceColumn(sourceColumn);
        relation.setTargetTable(targetTable);
        relation.setTargetColumn(targetColumn);
        relation.setUpdateRule(importedKeyRule(rs.getShort("UPDATE_RULE")));
        relation.setDeleteRule(importedKeyRule(rs.getShort("DELETE_RULE")));
        relation.setRelationType("PHYSICAL");
        relation.setId(safeId("fk_" + relation.getName() + "_" + sourceTable + "_" + sourceColumn));
        return relation;
    }

    private String importedKeyRule(short rule) {
        return switch (rule) {
            case DatabaseMetaData.importedKeyCascade -> "CASCADE";
            case DatabaseMetaData.importedKeyRestrict -> "RESTRICT";
            case DatabaseMetaData.importedKeySetNull -> "SET_NULL";
            case DatabaseMetaData.importedKeySetDefault -> "SET_DEFAULT";
            case DatabaseMetaData.importedKeyNoAction -> "NO_ACTION";
            default -> "UNKNOWN";
        };
    }

    private String safeId(String value) {
        return value.replaceAll("[^A-Za-z0-9_:-]", "_");
    }

    private String columnKey(String tableName, String columnName) {
        return (tableName + "." + columnName).toLowerCase(Locale.ROOT);
    }

    private void requireFeature(ConnectionContext context, DbFeature feature) {
        if (context.getSupportedFeatures() == null || !context.getSupportedFeatures().contains(feature)) {
            throw new BizException("当前数据库不支持该能力：" + feature.name());
        }
    }

    private record MetadataScope(String catalog, String schema) {
    }
}
