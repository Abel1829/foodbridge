-- Evidence: what did Flyway build?
\echo === Applied migrations ===
SELECT installed_rank, version, description, success FROM flyway_schema_history;
\echo === Tables ===
\dt
\echo === Seed categories ===
SELECT id, name FROM food_categories;
\echo === donation_requests: columns, indexes, constraints ===
\d donation_requests
