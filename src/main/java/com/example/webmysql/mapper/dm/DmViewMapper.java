package com.example.webmysql.mapper.dm;

import com.example.webmysql.vo.ViewVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface DmViewMapper {
    List<ViewVO> listViews(@Param("schemaName") String schemaName);

    int createView(@Param("schemaName") String schemaName,
                   @Param("fullTableName") String fullTableName,
                   @Param("viewDefinition") String viewDefinition);

    int dropView(@Param("schemaName") String schemaName,
                 @Param("fullTableName") String fullTableName);
}
