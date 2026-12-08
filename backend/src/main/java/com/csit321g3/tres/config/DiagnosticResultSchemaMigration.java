package com.csit321g3.tres.config;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import javax.sql.DataSource;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class DiagnosticResultSchemaMigration implements ApplicationRunner {
    private final DataSource dataSource;
    private final JdbcTemplate jdbc;

    public DiagnosticResultSchemaMigration(DataSource dataSource, JdbcTemplate jdbc) {
        this.dataSource = dataSource;
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        boolean totalScoreIsNullable;
        String databaseProduct;
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metadata = connection.getMetaData();
            databaseProduct = metadata.getDatabaseProductName();
            String tableName = findTable(metadata);
            if (tableName == null) return;
            try (ResultSet columns = metadata.getColumns(connection.getCatalog(), null, tableName, "%")) {
                boolean found = false;
                totalScoreIsNullable = false;
                while (columns.next()) {
                    if ("total_score".equalsIgnoreCase(columns.getString("COLUMN_NAME"))) {
                        found = true;
                        totalScoreIsNullable = columns.getInt("NULLABLE") != DatabaseMetaData.columnNoNulls;
                        break;
                    }
                }
                if (!found || totalScoreIsNullable) return;
            }
        }

        if (databaseProduct.toLowerCase(java.util.Locale.ROOT).contains("h2")) {
            jdbc.execute("ALTER TABLE diagnostic_results ALTER COLUMN total_score DROP NOT NULL");
        } else if (databaseProduct.toLowerCase(java.util.Locale.ROOT).contains("mysql")) {
            jdbc.execute("ALTER TABLE diagnostic_results MODIFY COLUMN total_score DECIMAL(38,2) NULL");
        } else {
            throw new IllegalStateException("No diagnostic result score migration is defined for " + databaseProduct);
        }
    }

    private String findTable(DatabaseMetaData metadata) throws Exception {
        try (ResultSet tables = metadata.getTables(null, null, "%", new String[] { "TABLE" })) {
            while (tables.next()) {
                String name = tables.getString("TABLE_NAME");
                if ("diagnostic_results".equalsIgnoreCase(name)) return name;
            }
        }
        return null;
    }
}
