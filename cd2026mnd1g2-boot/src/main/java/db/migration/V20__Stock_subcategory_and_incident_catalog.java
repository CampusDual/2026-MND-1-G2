package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

public class V20__Stock_subcategory_and_incident_catalog extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        String uniqueConstraint = findStockSubcategoryUniqueConstraint(context);
        if (uniqueConstraint != null) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("ALTER TABLE stock DROP CONSTRAINT \"" + uniqueConstraint.replace("\"", "\"\"") + "\"");
            }
        }
        String databaseProduct = connection.getMetaData().getDatabaseProductName();
        String nullableColumnSql = databaseProduct.contains("HSQL")
                ? "ALTER TABLE stock ALTER COLUMN subcategory_id SET NULL"
                : "ALTER TABLE stock ALTER COLUMN subcategory_id DROP NOT NULL";
        try (Statement statement = context.getConnection().createStatement()) {
            statement.execute(nullableColumnSql);
        }

        try (PreparedStatement statement = context.getConnection().prepareStatement(
                "UPDATE request_categories SET active = FALSE "
                        + "WHERE type = 'INCIDENT' AND name = 'Otro problema'")) {
            statement.executeUpdate();
        }
    }

    private String findStockSubcategoryUniqueConstraint(Context context) throws Exception {
        String query = """
                SELECT tc.CONSTRAINT_NAME
                FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS tc
                JOIN INFORMATION_SCHEMA.KEY_COLUMN_USAGE kcu
                  ON kcu.CONSTRAINT_CATALOG = tc.CONSTRAINT_CATALOG
                 AND kcu.CONSTRAINT_SCHEMA = tc.CONSTRAINT_SCHEMA
                 AND kcu.CONSTRAINT_NAME = tc.CONSTRAINT_NAME
                WHERE tc.TABLE_NAME = 'STOCK'
                  AND tc.CONSTRAINT_TYPE = 'UNIQUE'
                  AND kcu.COLUMN_NAME = 'SUBCATEGORY_ID'
                """;
        try (PreparedStatement statement = context.getConnection().prepareStatement(query);
             ResultSet result = statement.executeQuery()) {
            return result.next() ? result.getString(1) : null;
        }
    }
}
