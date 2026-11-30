package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Registra cuentas de demostración de trabajadores en las relaciones existentes.
 */
public class V11__SeedDemoWorkers extends BaseJavaMigration {
    private static final String WORKER_ROLE = "ROLE_WORKER";
    private static final String DEMO_PASSWORD = "worker1234";

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        Long roleId = findRoleId(connection);
        if (roleId == null) {
            roleId = insertRole(connection);
        }

        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        seedWorker(connection, roleId, encoder, "Laura Méndez", "HOUSEKEEPING");
        seedWorker(connection, roleId, encoder, "Daniel Rodríguez", "MANTENIMIENTO");
        seedWorker(connection, roleId, encoder, "Sofía Castro", "HOUSEKEEPING");
    }

    private void seedWorker(
            Connection connection,
            Long roleId,
            BCryptPasswordEncoder encoder,
            String username,
            String department) throws SQLException {
        Long userId = findUserId(connection, username);
        if (userId == null) {
            userId = insertUser(connection, encoder, username);
            insertWorkerRole(connection, userId, roleId);
            insertWorker(connection, userId);
            return;
        }

        if (!hasWorkerRole(connection, userId, roleId) || !hasWorkerProfile(connection, userId)) {
            throw new SQLException("El usuario existente '" + username
                    + "' no se modificó: debe revisarse su rol y relación de trabajador.");
        }
    }

    private Long findRoleId(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id FROM roles WHERE name = ?")) {
            statement.setString(1, WORKER_ROLE);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong("id") : null;
            }
        }
    }

    private Long insertRole(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO roles (name) VALUES (?)")) {
            statement.setString(1, WORKER_ROLE);
            statement.executeUpdate();
        }
        return findRoleId(connection);
    }

    private Long findUserId(Connection connection, String username) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id FROM users WHERE username = ?")) {
            statement.setString(1, username);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong("id") : null;
            }
        }
    }

    private Long insertUser(
            Connection connection,
            BCryptPasswordEncoder encoder,
            String username) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO users (username, password, enabled) VALUES (?, ?, ?)")) {
            statement.setString(1, username);
            statement.setString(2, encoder.encode(DEMO_PASSWORD));
            statement.setBoolean(3, true);
            statement.executeUpdate();
        }
        return findUserId(connection, username);
    }

    private void insertWorkerRole(Connection connection, Long userId, Long roleId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO user_roles (user_id, role_id) VALUES (?, ?)")) {
            statement.setLong(1, userId);
            statement.setLong(2, roleId);
            statement.executeUpdate();
        }
    }

    private boolean hasWorkerRole(Connection connection, Long userId, Long roleId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(1) FROM user_roles WHERE user_id = ? AND role_id = ?")) {
            statement.setLong(1, userId);
            statement.setLong(2, roleId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && resultSet.getInt(1) > 0;
            }
        }
    }

    private boolean hasWorkerProfile(Connection connection, Long userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(1) FROM workers WHERE user_id = ?")) {
            statement.setLong(1, userId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && resultSet.getInt(1) > 0;
            }
        }
    }

    private void insertWorker(Connection connection, Long userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO workers (user_id) VALUES (?)")) {
            statement.setLong(1, userId);
            statement.executeUpdate();
        }
    }
}
