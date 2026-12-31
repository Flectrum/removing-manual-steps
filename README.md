# Rental Tracker

A multi-user CLI app for lending things: register, list your items, browse and rent
other users' items, and confirm returns. Data is stored in SQLite and survives between runs.

## Requirements

- Java 21
- Maven
- Docker (optional, to run in a container)

## How to run

### From terminal

Run from the project root:

```bash
mvn compile exec:java
```

### With Docker

```bash
docker build -t rental-tracker .
docker run -it -v rental-data:/data rental-tracker
```

The database and the log live in the `rental-data` volume (`/data` inside the container),
so they survive stopping, rebuilding or restarting the container.

See the log:

```bash
docker run --rm -v rental-data:/data alpine cat /data/app.log
```

Reset to the seeded database:

```bash
docker volume rm rental-data
```

On Windows Git Bash, add `MSYS_NO_PATHCONV=1` before docker commands
(Git Bash rewrites paths like `/data`), or use PowerShell.

### From IDE

Open `src/main/java/tech/kood/rentaltracker/Main.java` and click **Run**.

### Configuration

| Variable   | Default   | What it is                  |
|------------|-----------|-----------------------------|
| `DB_PATH`  | `app.db`  | Path to the SQLite database |
| `LOG_PATH` | `app.log` | Path to the log file        |

The Docker image sets them to `/data/app.db` and `/data/app.log`.

## Accounts and login

On launch the app asks whether you have an account:

```text
=== Rental tracker ===
Do you have an account?
1) Log in
2) Register
```

After logging in you are the session user: items you list are yours, and items you rent
are rented by you. Exit logs you out and closes the app, so the next launch starts at
the login prompt again.

### Sample data

`app.db` is seeded with at least 2 users and 6 listed items. Test accounts:

| Username | Password |
|----------|----------|
| TODO     | TODO     |
| TODO     | TODO     |

Log in as one user, list or browse items, then log in as the other user to rent them.

## Passwords

TODO: how passwords are hashed and checked at login.

## Ownership checks

The service layer verifies item ownership by comparing the logged-in user's ID with the item's owner ID before allowing
operations such as delisting or relisting. The same ownership check is performed before confirming a rental return,
preventing users from modifying items they do not own. Ownership violations are logged and handled through a
ValidationException.

## Validation

Every input comes from the user, so each entity (`User`, `Item`, `Rental`) has its own
validator in `model.validator`. Validators run in the service layer before anything
reaches the repository. They reject:

- empty or whitespace-only required fields
- out of range values (negative cost, rental duration less than 1 day)
- bad references (renting an item that doesn't exist or that you own)

A rejected input throws a `ValidationException` with a readable message
and writes a `validation.failed` entry to the log.

## Logging

The app writes a structured log to `app.log` (`/data/app.log` in Docker).
Every entry has a time (UTC), a level, an event and context fields:

```text
2026-03-15T02:14:08Z | INFO  | rental.created    | rental_id=42 item_id=7 renter_id=3
2026-03-15T02:14:33Z | WARN  | validation.failed | entity=Item field=cost reason=negative
2026-03-15T02:14:38Z | ERROR | db.query          | op=rental.create error=constraint_violation constraint=foreign_key reason=...
```

| Level   | Used for                                                                             |
|---------|--------------------------------------------------------------------------------------|
| `INFO`  | normal events: database opened/closed, item listed, rental created, return confirmed |
| `WARN`  | recoverable problems: validation failed                                              |
| `ERROR` | database errors and unexpected exceptions                                            |

Logging is done with `AppLogger` (static methods `info`, `warn`, `error`).
Passwords are never logged, neither plain nor hashed. There is a test that checks this.

## What the user sees vs what goes to the log

- **The user** gets a short, readable message (for example
  "Cost per day cannot be negative") and returns to the menu.
- **The log** gets the details: which operation failed, the type of error,
  which database rule was broken and the original SQLite message.

The user never sees SQLite error codes or stack traces.

Recoverable errors (bad input, constraint violations, missing records) show a message
and return to the menu. If the database can't be opened at startup, the error is logged
and the app exits. Any unexpected error is logged as `app.unexpected_error`
and the user sees a short message instead of a stack trace.

## How to run tests

```bash
mvn clean test
```

Tests run against a real temporary SQLite file (no mocks) and write their logs
to a temporary file, not to `app.log`.

Coverage report: open [docs/coverage/index.html](docs/coverage/index.html) in a browser
after cloning (Gitea shows HTML files as source code).

![Coverage](docs/coverage.png)

## Architecture

The code is split into five layers:

- **Transport** (`Menu`) - login, menus, prompts, lists
- **Service** - business rules, validation, ownership checks and the item status state machine
- **Repository** - the only layer that talks to the database
- **Domain** (`model`) - `User`, `Item`, `Rental` and their validators
- **Infrastructure** - database connection, schema setup and the logger (`AppLogger`)

The Dockerfile and the volume sit outside the app's layers.

### Item status state machine

- available → rented, unlisted
- rented → available, unlisted
- unlisted → available (only if there is no active rental)

## Database

ER diagram:

![ER_diagram](./docs/ER_diagram.png)

## Error handling

All custom exceptions extend `RentalTrackerException`, so the menu can catch any app error
in one place, show the message and return to the main menu instead of crashing.

| Exception                      | When it is thrown                                                                                                       | Where                                            |
|--------------------------------|-------------------------------------------------------------------------------------------------------------------------|--------------------------------------------------|
| `PersistenceException`         | The database can't be opened, the schema can't be read or applied, or another database error happens                    | `DatabaseConnection`, `DatabaseExceptionHandler` |
| `ConstraintViolationException` | A write breaks a database rule: NOT NULL, UNIQUE, CHECK or foreign key                                                  | `DatabaseExceptionHandler`                       |
| `EntityNotFoundException`      | A query expects a row and finds none (e.g. item or rental id doesn't exist)                                             | repositories, services                           |
| `MappingException`             | A database row can't be turned into a domain object (wrong type, unexpected NULL, unknown status)                       | `mapRow` in repositories                         |
| `ValidationException`          | Bad input or a broken business rule (empty field, negative cost, relist with an active rental, username already exists) | validators, services                             |

Repositories catch every `SQLException` and pass it to `DatabaseExceptionHandler`,
which checks the SQLite error code, logs the details and turns it into the right
typed exception, so the service layer never deals with raw SQL errors.

## Team - who did what

- Maria Kessewaa Ahenkora - user authentication and management, including registration, login, password security,
  validation, logging, database preparation and testing.
- Aleksandr Berdnikov - browse listings, ownership checks, item and rental validation, business logic and related tests
- Daniil Mihhailov - structured logging, error handling (user message & log), Docker, startup/shutdown and related tests
