# transactions-filtration-tool

A small Java command-line tool that imports CSV files into PostgreSQL. It creates the database schema automatically with Flyway and stores transaction fields in dedicated columns.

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

The first CSV row is treated as the header. The required columns are `Datums`, `Saņēmējs / Maksātājs`, `Informācija saņēmējam`, and `Summa`; values are kept as text, including amounts and dates. Other columns are ignored. CSV fields may use standard quoting, commas, and embedded newlines. Files must be UTF-8, may have a UTF-8 BOM, and must have unique column names and the same number of fields on every row. The first header may be empty, as in the simplified files; other headers must not be empty.

Files are processed in filename order, with `.csv` extension matching case-insensitively. A repeated filename replaces that filename's prior rows. Since the database identifies an imported file by its filename (not its full path), importing a same-named file from another folder replaces the existing one. All files in one invocation are imported in a single transaction: if any file is invalid, the invocation makes no partial database changes.

If no CSV files are found, the command succeeds with zero files imported. Database defaults are configured in `src/main/resources/application.properties` and packaged in the JAR. Non-blank `DATABASE_URL`, `DATABASE_USER`, and `DATABASE_PASSWORD` environment variables override those defaults.

## Simplify a card account CSV

After building the JAR, provide an input file and a new output file:

```powershell
java -cp target/transactions-filtration-tool-1.0.0.jar com.example.transactionsimporter.CsvFileSimplifier "data\files\tabula-KARTES KREDITA KONTS.csv" "data\files\simplified.csv"
```

The output contains the date, the second and last pipe-separated details, and the sign followed by the amount. The first and balance columns are empty. If details contain no pipe, the recipient is empty and the full details become the information. Existing output files are not overwritten.

## Combine CSV files

After building the JAR, combine the files in a folder:

```powershell
java -cp target/transactions-filtration-tool-1.0.0.jar com.example.transactionsimporter.CsvFolderCombinator data\files\KreditKarteJauna data\files\KreditKarteJauna-combined.csv
```

The output must not already exist. Files are combined in filename order, keeping the first line once and removing subsequent identical lines. Other lines are retained, and line endings are normalized to LF. Different headers and column layouts are not normalized, so the combined file is not necessarily suitable for the importer.

## Database tables

- `files` contains an integer ID, unique `file_name`, and `last_import` timestamp.
- `records` contains an integer ID, `file_id`, one-based `row_num`, `datums`, `sanemejs`, `information`, and `summa`.

For example, query the imported rows with `psql`:

```sql
SELECT f.file_name, r.row_num, r.datums, r.sanemejs, r.information, r.summa
FROM records r JOIN files f ON f.id = r.file_id
ORDER BY f.file_name, r.row_num;
```

Flyway runs the SQL files in `src/main/resources/db/migration` automatically before imports. The upgrade copies the four named CSV fields from existing JSON rows; missing fields become NULL. The old `imported_files` and `transactions` tables remain as a snapshot to preserve other JSON fields, but new imports no longer update them.

## Tests

Run unit tests and the PostgreSQL integration test:

```powershell
mvn test
```

The integration test uses Testcontainers and is skipped automatically when Docker is unavailable.
