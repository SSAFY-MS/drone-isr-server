package com.ssafy.droneisr.config;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import lombok.extern.slf4j.Slf4j;

/**
 * mybatis 모드에서 이미 있는 DB에 나중에 생긴 컬럼을 더한다. schema-*.sql은 CREATE TABLE IF NOT EXISTS라
 * 테이블이 이미 있으면 새 컬럼이 생기지 않는다(jpa 모드는 ddl-auto=update가 더한다).
 * MySQL 8에는 ADD COLUMN IF NOT EXISTS가 없어 DB 메타데이터로 있는지 보고 없을 때만 ALTER를 실행한다.
 * MyBatisConfig가 스키마 파일을 실행한 뒤 부른다.
 */
@Slf4j
public final class SchemaUpgrader {

    private record Column(String table, String column, String mysqlDdl, String postgresqlDdl) {
    }

    // 12-22 드론 관리(F1301~F1304): 모델, 메모, 등록자, 시각. 등록자 외래 키는 컬럼과 함께 더한다
    private static final List<Column> COLUMNS = List.of(
            new Column("drone", "model", "VARCHAR(50) NULL", "VARCHAR(50)"),
            new Column("drone", "memo", "VARCHAR(200) NULL", "VARCHAR(200)"),
            new Column("drone", "registered_by_id", "BIGINT NULL", "BIGINT"),
            new Column("drone", "created_at", "DATETIME(6) NULL", "TIMESTAMP(6) WITH TIME ZONE"),
            new Column("drone", "updated_at", "DATETIME(6) NULL", "TIMESTAMP(6) WITH TIME ZONE"));

    private SchemaUpgrader() {
    }

    public static void upgrade(Connection conn, String databaseId) {
        try (Statement st = conn.createStatement()) {
            DatabaseMetaData meta = conn.getMetaData();
            for (Column c : COLUMNS) {
                if (exists(meta, conn, c.table(), c.column())) {
                    continue;
                }
                String ddl = "mysql".equals(databaseId) ? c.mysqlDdl() : c.postgresqlDdl();
                st.execute("ALTER TABLE " + c.table() + " ADD COLUMN " + c.column() + " " + ddl);
                log.info("컬럼 추가: {}.{}", c.table(), c.column());
                if ("registered_by_id".equals(c.column())) {
                    st.execute("ALTER TABLE drone ADD CONSTRAINT fk_drone_registered_by "
                            + "FOREIGN KEY (registered_by_id) REFERENCES member (id)");
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("스키마 컬럼 추가 실패", e);
        }
    }

    // 이름의 대소문자는 DB마다 달라(H2는 설정에 따라 대문자) 둘 다 본다
    private static boolean exists(DatabaseMetaData meta, Connection conn, String table, String column) throws SQLException {
        for (String t : List.of(table, table.toUpperCase())) {
            for (String col : List.of(column, column.toUpperCase())) {
                try (ResultSet rs = meta.getColumns(conn.getCatalog(), null, t, col)) {
                    if (rs.next()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
