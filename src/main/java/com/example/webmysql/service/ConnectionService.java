package com.example.webmysql.service;

import com.example.webmysql.dto.connection.ConnectionRequest;
import com.example.webmysql.vo.ConnectionVO;

public interface ConnectionService {
    boolean test(ConnectionRequest request);

    ConnectionVO create(ConnectionRequest request);

    void close(String connectionId);
}
