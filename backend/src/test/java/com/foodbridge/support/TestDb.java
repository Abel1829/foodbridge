package com.foodbridge.support;

import org.springframework.jdbc.core.JdbcTemplate;

/** Empties the test database's data tables (not food_categories and not Flyway's history). */
public final class TestDb{

    private TestDb(){
    }

    public static void clean(JdbcTemplate jdbc){
        jdbc.execute("TRUNCATE TABLE donation_requests, food_donations, users RESTART IDENTITY CASCADE");
    }
}
