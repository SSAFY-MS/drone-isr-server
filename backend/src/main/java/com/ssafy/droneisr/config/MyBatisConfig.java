package com.ssafy.droneisr.config;

import java.sql.SQLException;
import java.util.Properties;

import javax.sql.DataSource;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.mapping.DatabaseIdProvider;
import org.apache.ibatis.mapping.VendorDatabaseIdProvider;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.DataSourceInitializer;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

/**
 * {@code isr.persistence=mybatis}(기본)일 때의 설정. 쓰는 SQL은 접속한 DB({@code DB_URL})로 정해진다.
 *
 * <ul>
 *   <li>DatabaseIdProvider: 접속한 DB의 제품 이름으로 databaseId(postgresql | mysql)를 정한다.
 *       매퍼 XML에서 databaseId가 붙은 SQL은 그 DB에서만, 안 붙은 SQL은 모든 DB에서 쓴다</li>
 *   <li>스키마: 같은 databaseId의 {@code db/schema-<databaseId>.sql}을 기동할 때 실행한다(CREATE TABLE IF NOT EXISTS).
 *       그 뒤 이미 있던 테이블에 빠진 컬럼을 더한다({@link SchemaUpgrader})</li>
 * </ul>
 */
@Configuration
@ConditionalOnProperty(name = PersistenceSwitch.PROPERTY, havingValue = PersistenceSwitch.MYBATIS, matchIfMissing = true)
@MapperScan(basePackages = "com.ssafy.droneisr", annotationClass = Mapper.class)
public class MyBatisConfig {

    @Bean
    public DatabaseIdProvider databaseIdProvider() {
        Properties vendors = new Properties();
        vendors.setProperty("PostgreSQL", "postgresql");
        vendors.setProperty("MySQL", "mysql");
        vendors.setProperty("H2", "mysql");   // 테스트의 H2는 MODE=MySQL로 띄우므로 MySQL SQL을 쓴다
        VendorDatabaseIdProvider provider = new VendorDatabaseIdProvider();
        provider.setProperties(vendors);
        return provider;
    }

    @Bean
    public DataSourceInitializer schemaInitializer(DataSource dataSource, DatabaseIdProvider databaseIdProvider)
            throws SQLException {
        String databaseId = databaseIdProvider.getDatabaseId(dataSource);
        if (databaseId == null) {
            throw new IllegalStateException("지원하지 않는 DB다(PostgreSQL, MySQL만 된다)");
        }
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator(
                new ClassPathResource("db/schema-" + databaseId + ".sql"));
        populator.setSqlScriptEncoding("UTF-8");
        DataSourceInitializer initializer = new DataSourceInitializer();
        initializer.setDataSource(dataSource);
        // 스키마 파일(이미 있으면 건너뜀) 다음에, 이미 있던 테이블에 나중에 생긴 컬럼을 더한다(SchemaUpgrader)
        initializer.setDatabasePopulator(connection -> {
            populator.populate(connection);
            SchemaUpgrader.upgrade(connection, databaseId);
        });
        return initializer;
    }
}
