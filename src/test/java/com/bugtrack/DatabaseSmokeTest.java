package com.bugtrack;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import org.junit.jupiter.api.Test;

/**
 * Verifies that the build toolchain (Maven, JUnit 5 and H2) works end to end.
 */
class DatabaseSmokeTest {

    /**
     * Opens an in-memory H2 database and runs a trivial query.
     *
     * @throws Exception if the database cannot be reached
     */
    @Test
    void h2InMemoryDatabaseIsReachable() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:smoke");
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT 1")) {
            result.next();
            assertEquals(1, result.getInt(1));
        }
    }
}