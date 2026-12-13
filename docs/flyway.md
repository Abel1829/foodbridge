# Flyway: how the database schema is managed

## 1. The problem Flyway solves

The code lives in Git, so every change is recorded, reviewable and repeatable.
The database is different: if you create a table by clicking in a tool or by
letting Hibernate guess, nothing records what you did. Then:

- Your laptop and a teammate's laptop end up with different tables.
- You cannot say which version of the database matches which version of the code.
- You cannot rebuild the database from scratch with confidence.
- A constraint you added by hand (such as our one-approval index) can silently
  disappear on a fresh install.

**Flyway is version control for the database.** You write each change as a small
SQL file. Flyway applies the files in order, remembers which ones it already
applied, and refuses to continue if something looks wrong.

## 2. The idea in one picture

```
backend/src/main/resources/db/migration/
    V1__init.sql                  <- creates the first tables
    V2__add_pickup_notes.sql      <- a later change

              |  app starts
              v
   Flyway reads the folder, compares it with the table
   "flyway_schema_history" inside PostgreSQL
              |
              +-- file already applied?  -> skip it (and check it was not edited)
              +-- file new?              -> run it, then record it in the history table
```

## 3. The vocabulary

| Term | Meaning |
|------|---------|
| **Migration** | One SQL file that changes the schema (create a table, add a column, add an index). |
| **Version** | The number in the file name (`V1`, `V2`, `V10`). Numbers are ordered numerically, so `V10` runs after `V2`. |
| **flyway_schema_history** | A table Flyway creates inside your database. One row per applied migration: version, description, checksum, time, success. |
| **Checksum** | A fingerprint of the file's content, stored when the file is applied. |
| **migrate** | Apply all new migrations. Spring Boot does this automatically at startup. |
| **validate** | Check that the applied migrations still match the files. Runs before migrate. |

## 4. File naming rules (a wrong name means the file is ignored or rejected)

```
V1__init.sql
^ ^  ^ ^
| |  | +-- .sql
| |  +---- description (words joined with single underscores)
| +------- TWO underscores, always
+--------- capital V, then the version number
```

Good: `V1__init.sql`, `V2__add_donor_type.sql`
Bad: `v1_init.sql` (lowercase, one underscore), `V1_init.sql` (one underscore), `init.sql` (no version).

## 5. What happens at startup (and what you saw in your log)

In your first successful run the log said:

| Log line | What it means |
|----------|---------------|
| `Database: jdbc:postgresql://localhost:5435/... (PostgreSQL 17.12)` | Flyway connected to your container. |
| `Creating Schema History table "public"."flyway_schema_history"` | The database was brand new, so Flyway created its bookkeeping table. This proves your `docker compose down -v` reset worked. |
| `Successfully validated 0 migrations` | Validation passed, but there were no files yet. |
| `WARN No migrations found. Are your locations set up correctly?` | Expected today: the folder only contains `.gitkeep`. The warning disappears when `V1__init.sql` exists. |
| `Schema "public" is up to date. No migration necessary.` | Nothing to apply. |

On Day 2 the same startup will say something like `Migrating schema "public" to version "1 - init"`.

## 6. The most important rule

> **Never edit a migration that has already been applied. Add a new one.**

Why: Flyway stored a checksum of `V1__init.sql` when it ran it. If you change the
file later, the checksum differs and Flyway stops the application with
`Migration checksum mismatch for migration version 1`. This is deliberate: it
protects you from a database that no longer matches its recorded history.

| I want to... | Do this |
|--------------|---------|
| Add a column | New file `V2__add_column.sql` with `ALTER TABLE ... ADD COLUMN ...` |
| Fix a typo in a table I already created | New file with the correction |
| Undo a change | New file that reverses it (the free edition has no automatic undo) |
| Fix a mistake in a migration that has **not** been applied anywhere except my own machine | Edit it, then reset the local database with `docker compose down -v` and `docker compose up -d` |

The last row is only safe because the database is local and disposable. Once a
migration is on GitHub and someone else (or a deployed database) has applied it,
treat it as permanent.

## 7. How it fits with Hibernate in this project

Two tools both "know" the schema, so each has one job:

| Tool | Job | Setting |
|------|-----|---------|
| **Flyway** | Creates and changes tables, constraints and indexes | `spring.flyway.enabled: true` |
| **Hibernate** | Maps Java classes to existing tables | `spring.jpa.hibernate.ddl-auto: validate` |

`validate` means Hibernate does not change anything. It only checks at startup
that every entity matches a real table and column. If you write a Java entity with
a field that has no column, the app stops with `Schema-validation: missing column`.
That is useful: it catches mismatches between code and database immediately.

The tempting alternative, `ddl-auto: update`, lets Hibernate alter tables by itself.
We do not use it, because Hibernate cannot create the partial unique index that
protects our invariant, and its changes are not recorded anywhere.

## 8. Why this matters for the course

| Course idea | How Flyway supports it |
|-------------|------------------------|
| **Reproducibility (L17):** another person can run the project from declared inputs | `docker compose up` plus starting the app builds the identical schema from the files. |
| **Invariant and atomic boundary (L01)** | The rule "at most one approved request per donation" is a database constraint written in a migration, so it exists on every install. |
| **Evidence and limits (L04, L12)** | The migration file is an artifact you can show, and the history table shows exactly what was applied. |
| **Review (L11)** | Schema changes appear as small SQL diffs in pull requests. |
| **Recovery (L20)** | A broken change is repaired by a new forward migration, which is a documented recovery route. |

**Limit:** Flyway guarantees the schema is built the same way. It does not guarantee the
SQL is correct, and it does not protect existing data from a destructive migration.

## 9. PostgreSQL detail: failed migrations roll back

PostgreSQL supports transactional DDL. Flyway runs each migration in a transaction,
so if one statement fails, the whole file is rolled back and nothing is half-applied.
Fix the SQL and restart. (This is not true for all databases, which is one reason
we use PostgreSQL.)

## 10. Dependencies in `pom.xml`

```xml
<dependency><groupId>org.flywaydb</groupId><artifactId>flyway-core</artifactId></dependency>
<dependency><groupId>org.flywaydb</groupId><artifactId>flyway-database-postgresql</artifactId></dependency>
```

Recent Flyway versions put each database's support in a separate module. Without
`flyway-database-postgresql`, startup fails with `Unsupported Database: PostgreSQL`.

## 11. Common errors

| Message | Cause | Fix |
|---------|-------|-----|
| `Unsupported Database: PostgreSQL 17` | Missing `flyway-database-postgresql` | Add the dependency and reload Maven |
| `Migration checksum mismatch for migration version 1` | An applied file was edited | Revert the edit and add a new migration, or reset the local database |
| `Detected resolved migration not applied to database` | A file with a lower version appeared after a higher one was applied | Renumber to the next free version; reset locally if it is only on your machine |
| `Found more than one migration with version 2` | Two files share a version number | Rename one |
| `Schema-validation: missing table [...]` | An entity has no matching table | Add the table in a new migration |
| `Unable to find migrations location` or the `No migrations found` warning | Folder missing or in the wrong place | The folder must be `src/main/resources/db/migration` |
| `password authentication failed` | The app password does not match the container's | Check `.env`; `docker compose down -v` after changing it |

## 12. Day-to-day workflow

1. Decide the change (for example, add a table).
2. Create the next file, `V<next>__description.sql`, in `db/migration`.
3. Write the SQL.
4. Start the app. Read the log: `Migrating schema "public" to version ...`.
5. Look in the history table to confirm:
   ```sql
   SELECT installed_rank, version, description, success FROM flyway_schema_history;
   ```
   (In IntelliJ's Database tool, or `docker exec -it foodbridge-postgres psql -U foodbridge_user -d foodbridge_db`.)
6. Commit the migration together with the code that depends on it, in one pull request.

## 13. What comes next (Day 2)

`V1__init.sql` will create `users`, `food_categories`, `food_donations` and
`donation_requests`, with foreign keys, `CHECK` constraints on status and quantity,
and the partial unique index:

```sql
CREATE UNIQUE INDEX one_approval_per_donation
    ON donation_requests (donation_id)
    WHERE status IN ('APPROVED', 'COMPLETED');
```

That index is the database-level backstop for the project's central claim.
