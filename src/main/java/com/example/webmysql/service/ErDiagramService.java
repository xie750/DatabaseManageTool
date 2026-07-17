package com.example.webmysql.service;

import com.example.webmysql.vo.er.ErModelVO;

public interface ErDiagramService {
    ErModelVO getErModel(String connectionId, String databaseName);
}
