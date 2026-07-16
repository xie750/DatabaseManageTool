package com.example.webmysql.mapper;

import com.example.webmysql.vo.SqlHistoryVO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SqlHistoryMapper {

    @Insert("INSERT INTO sql_history (connection_id, sql, executed_at, affected_rows, elapsed_ms, success, error) " +
            "VALUES (#{connectionId}, #{sql}, #{executedAt}, #{affectedRows}, #{elapsedMs}, #{success}, #{error})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    void insert(SqlHistoryVO history);

    @Select("SELECT id, connection_id AS connectionId, sql, executed_at AS executedAt, " +
            "affected_rows AS affectedRows, elapsed_ms AS elapsedMs, success, error " +
            "FROM sql_history " +
            "WHERE connection_id = #{connectionId} " +
            "ORDER BY executed_at DESC " +
            "LIMIT 100")
    List<SqlHistoryVO> findByConnectionId(@Param("connectionId") String connectionId);

    @Select("SELECT COUNT(1) FROM sql_history WHERE connection_id = #{connectionId}")
    long countByConnectionId(@Param("connectionId") String connectionId);

    @Delete("DELETE FROM sql_history WHERE connection_id = #{connectionId}")
    void deleteByConnectionId(@Param("connectionId") String connectionId);
}
