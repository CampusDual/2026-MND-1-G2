package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Migra los estados de pedidos y repara identidades de pedido que comienzan en cero.
 */
public class V25__Migrate_supplier_order_states_and_identity extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        migrateStatuses(connection);
        repairOrderIdentity(connection);
    }

    private void migrateStatuses(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE supplier_orders DROP CONSTRAINT ck_supplier_orders_status");
            statement.execute("""
                    UPDATE supplier_orders
                    SET status = CASE status
                        WHEN 'Borrador' THEN 'Pendiente'
                        WHEN 'Enviado' THEN 'Pendiente'
                        WHEN 'Confirmado' THEN 'Aceptado'
                        WHEN 'Preparando' THEN 'Aceptado'
                        WHEN 'En tránsito' THEN 'Enviado'
                        ELSE status
                    END
                    """);
            statement.execute("""
                    ALTER TABLE supplier_orders
                    ADD CONSTRAINT ck_supplier_orders_status
                    CHECK (status IN ('Pendiente', 'Aceptado', 'Enviado', 'Recibido', 'Cancelado'))
                    """);
        }
    }

    private void repairOrderIdentity(Connection connection) throws SQLException {
        long maxOrderId = findMaximumOrderId(connection);
        long nextOrderId = maxOrderId + 1;
        if (orderIdZeroExists(connection)) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("ALTER TABLE supplier_order_lines DROP CONSTRAINT "
                        + "fk_supplier_order_lines_order_supplier");
                statement.execute("UPDATE supplier_order_lines SET order_id = " + nextOrderId
                        + " WHERE order_id = 0");
                statement.execute("UPDATE supplier_orders SET order_id = " + nextOrderId
                        + " WHERE order_id = 0");
                statement.execute("""
                        ALTER TABLE supplier_order_lines
                        ADD CONSTRAINT fk_supplier_order_lines_order_supplier
                        FOREIGN KEY (order_id, supplier_id)
                        REFERENCES supplier_orders (order_id, supplier_id)
                        """);
            }
            nextOrderId = findMaximumOrderId(connection) + 1;
        }
        try (Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE supplier_orders ALTER COLUMN order_id RESTART WITH " + nextOrderId);
        }
    }

    private long findMaximumOrderId(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT COALESCE(MAX(order_id), 0) FROM supplier_orders")) {
            result.next();
            return result.getLong(1);
        }
    }

    private boolean orderIdZeroExists(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT COUNT(*) FROM supplier_orders WHERE order_id = 0")) {
            result.next();
            return result.getLong(1) > 0;
        }
    }
}
