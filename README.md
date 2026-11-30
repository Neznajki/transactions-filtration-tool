# transactions-filtration-tool

A small Java command-line tool that imports CSV files into PostgreSQL. It creates the database schema automatically with Flyway and stores each CSV data row as JSONB, so transaction columns do not need to be hard-coded.

## Requirements

- Java 17 or newer
- Maven 3.9 or newer
- Docker with the Compose plugin

## Start PostgreSQL

From the project directory, start the database:

```powershell
docker compose up -d
```

Compose creates a persistent PostgreSQL database named `transactions` and exposes it on `localhost:5432`. The local development defaults are user `transactions` and password `transactions`.

## Build and import

Build the executable JAR:

```powershell
mvn package
```

Pass one folder containing CSV files to the command. The importer examines only files directly in that folder; it does not recurse into subfolders.

```powershell
java -jar target/transactions-filtration-tool-1.0.0.jar C:\data\bank-csv
```

The first CSV row is treated as the header. Each row is stored in `transactions.data` as a JSON object; values are kept as text, including amounts and dates. CSV fields may use standard quoting, commas, and embedded newlines. Files must be UTF-8, may have a UTF-8 BOM, and must have non-empty unique column names and the same number of fields on every row.

Files are processed in filename order, with `.csv` extension matching case-insensitively. A repeated filename replaces that filename's prior rows. Since the database identifies an imported file by its filename (not its full path), importing a same-named file from another folder replaces the existing one. All files in one invocation are imported in a single transaction: if any file is invalid, the invocation makes no partial database changes.

If no CSV files are found, the command succeeds with zero files imported. Database connection settings can be overridden with `DATABASE_URL`, `DATABASE_USER`, and `DATABASE_PASSWORD` environment variables; defaults are `jdbc:postgresql://localhost:5432/transactions`, `transactions`, and `transactions`.

## Database tables

- `imported_files` contains the source filename, import timestamp, and row count.
- `transactions` contains one row per CSV data record, its source filename, one-based record number, and JSONB data.

For example, query the imported rows with `psql`:

```sql
SELECT filename, record_number, data
FROM transactions
ORDER BY filename, record_number;
```

To extract a CSV column stored as text from JSONB:

```sql
SELECT data ->> 'amount' AS amount
FROM transactions;
```

Flyway runs the SQL files in `src/main/resources/db/migration` automatically before imports.

## Tests

Run unit tests and the PostgreSQL integration test:

```powershell
mvn test
```

The integration test uses Testcontainers and is skipped automatically when Docker is unavailable.
