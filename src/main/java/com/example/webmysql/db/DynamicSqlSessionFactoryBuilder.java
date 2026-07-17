package com.example.webmysql.db;

import com.zaxxer.hikari.HikariDataSource;
import org.apache.ibatis.session.LocalCacheScope;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.type.JdbcType;
import org.springframework.core.io.Resource;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

@Component
public class DynamicSqlSessionFactoryBuilder {
    private final PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();

    public SqlSessionFactory build(HikariDataSource dataSource, DbType dbType) throws Exception {
        SqlSessionFactoryBean bean = new SqlSessionFactoryBean();
        bean.setDataSource(dataSource);
        bean.setMapperLocations(mapperLocations(dbType));

        org.apache.ibatis.session.Configuration configuration = new org.apache.ibatis.session.Configuration();
        configuration.setMapUnderscoreToCamelCase(true);
        configuration.setJdbcTypeForNull(JdbcType.NULL);
        configuration.setLocalCacheScope(LocalCacheScope.STATEMENT);
        bean.setConfiguration(configuration);
        return bean.getObject();
    }

    private Resource[] mapperLocations(DbType dbType) throws Exception {
        return switch (dbType) {
            case MYSQL -> resolver.getResources("classpath*:mapper/*.xml");
            case DM -> resolver.getResources("classpath*:mapper/dm/*.xml");
            case SQL_SERVER -> resolver.getResources("classpath*:mapper/sqlserver/*.xml");
        };
    }
}
