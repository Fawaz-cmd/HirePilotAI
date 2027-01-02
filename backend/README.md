# HirePilot AI backend

## MariaDB database configuration

The backend uses MariaDB Connector/J 4.0; Hibernate detects the dialect from
the connected database.
For Layerbase, set `DB_URL` to the JDBC URL shown in the database dashboard,
using the assigned database host and port and `sslMode=verify-full`. Include
`connectTimeout=30000` for databases that may wake from hibernation. Set
`DB_USERNAME` and `DB_PASSWORD` from the provider's connection details.
`DB_URL` is required; the application has no insecure local URL fallback.

Spring Boot does not load `.env` files automatically. Use `.env.example` as a
template, keep actual credentials in the process environment or deployment
secret settings, and do not commit them.

## Initialize a new database

From the repository root, run `database/production_mariadb_11_8.sql` against
the selected, empty production database before starting the backend. It creates
the application tables in foreign-key order using `CREATE TABLE IF NOT EXISTS`.
It does not drop or alter existing tables; an existing database with a
different schema must be reviewed and migrated separately.

## Schema validation

Hibernate is configured with `spring.jpa.hibernate.ddl-auto=validate`. It
checks the database schema at startup and does not create or modify tables.
