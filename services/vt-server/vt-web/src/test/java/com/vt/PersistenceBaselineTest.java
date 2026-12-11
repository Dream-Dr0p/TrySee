package com.vt;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 迁移基线校验：对本地 MySQL 8 执行 Flyway，确认 V1 建表与种子数据符合预期。
 *
 * <p>数据库不可达时整例跳过（Assumptions.abort），不阻塞 `mvn verify`；
 * 先跑 scripts/dev-up.ps1，再执行 `mvnw verify` 即会真实校验。</p>
 */
class PersistenceBaselineTest {

    private static final String URL = "jdbc:mysql://"
            + System.getenv().getOrDefault("DB_HOST", "localhost") + ":"
            + System.getenv().getOrDefault("MYSQL_PORT", "3306") + "/"
            + System.getenv().getOrDefault("MYSQL_DATABASE", "vt")
            + "?useUnicode=true&characterEncoding=utf8&useSSL=false"
            + "&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String USER = System.getenv().getOrDefault("MYSQL_USER", "vt");
    private static final String PASSWORD = System.getenv().getOrDefault("MYSQL_PASSWORD", "change_me_vt");

    @Test
    void iterationThreeMigrationShouldCreateSeventeenBusinessTables() throws Exception {
        Connection connection;
        try {
            connection = DriverManager.getConnection(URL, USER, PASSWORD);
        } catch (SQLException ex) {
            Assumptions.abort("本地 MySQL 不可达，跳过迁移校验（先运行 scripts/dev-up.ps1）：" + ex.getMessage());
            return;
        }

        try (connection) {
            Flyway.configure()
                    .dataSource(URL, USER, PASSWORD)
                    .locations("classpath:db/migration")
                    .load()
                    .migrate();

            assertThat(tableNames(connection))
                    .contains("admin_role", "admin_user", "admin_user_role", "interest_tag", "audit_log",
                            "user", "user_interest", "user_avatar", "notification",
                            "video", "video_tag", "transcode_task", "video_review",
                            "video_like", "video_comment", "user_behavior_event", "recommendation_exposure")
                    .contains("flyway_schema_history");

            assertThat(rowCount(connection, "admin_role")).isEqualTo(2);
            assertThat(rowCount(connection, "admin_user")).isEqualTo(2);
            assertThat(rowCount(connection, "admin_user_role")).isEqualTo(2);
            assertThat(rowCount(connection, "interest_tag")).isGreaterThanOrEqualTo(30);

            // 角色关联必须真的接上，而不是各插各的
            assertThat(rowCount(connection, "admin_user u JOIN admin_user_role ur ON ur.admin_user_id = u.id"))
                    .isEqualTo(2);
        }
    }

    private List<String> tableNames(Connection connection) throws SQLException {
        List<String> names = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(
                     "SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE()")) {
            while (rs.next()) {
                names.add(rs.getString(1).toLowerCase());
            }
        }
        return names;
    }

    private long rowCount(Connection connection, String from) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM " + from)) {
            rs.next();
            return rs.getLong(1);
        }
    }
}
