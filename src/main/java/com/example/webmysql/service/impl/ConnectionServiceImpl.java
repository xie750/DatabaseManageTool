package com.example.webmysql.service.impl;

import com.example.webmysql.common.BizException;
import com.example.webmysql.db.ConnectionContext;
import com.example.webmysql.db.ConnectionRegistry;
import com.example.webmysql.db.DbAdapterFactory;
import com.example.webmysql.db.DbType;
import com.example.webmysql.db.DynamicSqlSessionFactoryBuilder;
import com.example.webmysql.db.adapter.DbAdapter;
import com.example.webmysql.dto.connection.ConnectionRequest;
import com.example.webmysql.service.ConnectionService;
import com.example.webmysql.vo.ConnectionVO;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.util.UUID;

@Service
public class ConnectionServiceImpl implements ConnectionService {
    private final ConnectionRegistry registry;
    private final DbAdapterFactory adapterFactory;
    private final DynamicSqlSessionFactoryBuilder sqlSessionFactoryBuilder;

    public ConnectionServiceImpl(ConnectionRegistry registry,
                                 DbAdapterFactory adapterFactory,
                                 DynamicSqlSessionFactoryBuilder sqlSessionFactoryBuilder) {
        this.registry = registry;
        this.adapterFactory = adapterFactory;
        this.sqlSessionFactoryBuilder = sqlSessionFactoryBuilder;
    }

    @Override
    public boolean test(ConnectionRequest request) {
        DbType dbType = DbType.parseSupported(request.getDbType());
        try (HikariDataSource dataSource = createDataSource(request, dbType);
             Connection ignored = dataSource.getConnection()) {
            return true;
        } catch (Exception ex) {
            throw new BizException("连接失败，请检查地址、端口、用户名、密码和数据库权限");
        }
    }

    @Override
    public ConnectionVO create(ConnectionRequest request) {
        DbType dbType = DbType.parseSupported(request.getDbType());
        HikariDataSource dataSource = createDataSource(request, dbType);
        try (Connection ignored = dataSource.getConnection()) {
            DbAdapter adapter = adapterFactory.get(dbType);
            String connectionId = "c_" + UUID.randomUUID().toString().replace("-", "");

            ConnectionContext context = new ConnectionContext();
            context.setConnectionId(connectionId);
            context.setDbType(dbType);
            context.setDataSource(dataSource);
            context.setSqlSessionFactory(sqlSessionFactoryBuilder.build(dataSource));
            context.setAdapter(adapter);
            context.setSupportedFeatures(adapter.supportedFeatures());
            registry.put(context);

            ConnectionVO vo = new ConnectionVO();
            vo.setConnectionId(connectionId);
            vo.setHost(request.getHost());
            vo.setPort(request.getPort());
            vo.setUsername(request.getUsername());
            return vo;
        } catch (Exception ex) {
            dataSource.close();
            throw new BizException("连接失败，请检查地址、端口、用户名、密码和数据库权限");
        }
    }

    @Override
    public void close(String connectionId) {
        registry.remove(connectionId);
    }

    private HikariDataSource createDataSource(ConnectionRequest request, DbType dbType) {
        if (dbType != DbType.MYSQL) {
            throw new BizException("当前数据库类型暂未支持");
        }
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:mysql://" + request.getHost() + ":" + request.getPort()
                + "/?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai"
                + "&useSSL=false&allowPublicKeyRetrieval=true");
        config.setUsername(request.getUsername());
        config.setPassword(request.getPassword());
        config.setDriverClassName("com.mysql.cj.jdbc.Driver");
        config.setMaximumPoolSize(5);
        config.setMinimumIdle(0);
        config.setConnectionTimeout(5000);
        config.setIdleTimeout(60000);
        config.setPoolName("webmysql-" + UUID.randomUUID());
        return new HikariDataSource(config);
    }
}
