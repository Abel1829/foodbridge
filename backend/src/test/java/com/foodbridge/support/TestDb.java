package com.foodbridge.support;

import org.springframework.jdbc.core.JdbcTemplate;

/** Helpers for the test database. */
public final class TestDb {

    private TestDb() {
    }

    /** Empties the data tables (not food_categories and not Flyway's history). */
    public static void clean(JdbcTemplate jdbc) {
        jdbc.execute("TRUNCATE TABLE donation_requests, food_donations, users RESTART IDENTITY CASCADE");
    }

    /**
     * Puts the index of migration V1 back if a test dropped it. Same definition as in V1__init.sql.
     * Call it after clean(), because the index cannot be built while two APPROVED rows exist.
     */
    public static void restoreApprovalIndex(JdbcTemplate jdbc) {
        jdbc.execute("""
                CREATE UNIQUE INDEX IF NOT EXISTS one_approval_per_donation
                    ON donation_requests (donation_id)
                    WHERE status IN ('APPROVED', 'COMPLETED')
                """);
    }
}
