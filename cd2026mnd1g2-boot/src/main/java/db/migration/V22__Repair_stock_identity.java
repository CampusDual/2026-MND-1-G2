package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Corrige el inicio de la identidad de productos y repara el producto legado con id cero.
 */
public class V22__Repair_stock_identity extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        long nextId = findNextProductId(connection);
        if (productIdZeroExists(connection)) {
            long replacementId = nextId;
            try (Statement statement = connection.createStatement()) {
                statement.execute("ALTER TABLE stock_movements DROP CONSTRAINT fk_stock_movements_product");
                statement.execute("ALTER TABLE stock_subcategories DROP CONSTRAINT fk_stock_subcategories_product");
                statement.execute("ALTER TABLE product_suppliers DROP CONSTRAINT fk_product_suppliers_product");
            }
            updateProductReferences(connection, "stock_movements", replacementId);
            updateProductReferences(connection, "stock_subcategories", replacementId);
            updateProductReferences(connection, "product_suppliers", replacementId);
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE stock SET product_id = ? WHERE product_id = 0")) {
                statement.setLong(1, replacementId);
                statement.executeUpdate();
            }
            try (Statement statement = connection.createStatement()) {
                statement.execute("""
                        ALTER TABLE stock_movements ADD CONSTRAINT fk_stock_movements_product
                        FOREIGN KEY (product_id) REFERENCES stock (product_id)
                        """);
                statement.execute("""
                        ALTER TABLE stock_subcategories ADD CONSTRAINT fk_stock_subcategories_product
                        FOREIGN KEY (product_id) REFERENCES stock (product_id)
                        """);
                statement.execute("""
                        ALTER TABLE product_suppliers ADD CONSTRAINT fk_product_suppliers_product
                        FOREIGN KEY (product_id) REFERENCES stock (product_id)
                        """);
            }
            nextId = findNextProductId(connection);
        }
        restartProductIdentity(connection, nextId);
    }

    private long findNextProductId(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COALESCE(MAX(product_id), 0) + 1 FROM stock")) {
            result.next();
            return result.getLong(1);
        }
    }

    private boolean productIdZeroExists(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM stock WHERE product_id = 0")) {
            result.next();
            return result.getLong(1) > 0;
        }
    }

    private void updateProductReferences(Connection connection, String tableName, long replacementId)
            throws SQLException {
        String sql = "UPDATE " + tableName + " SET product_id = ? WHERE product_id = 0";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, replacementId);
            statement.executeUpdate();
        }
    }

    private void restartProductIdentity(Connection connection, long nextId) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE stock ALTER COLUMN product_id RESTART WITH " + nextId);
        }
    }
}
