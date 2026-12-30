# Rental Tracker

A CLI app for tracking items you rent out: list items, view your inventory,
record rentals and confirm returns. Data is stored in SQLite and survives between runs.

## Requirements

- Java version 21
- Maven

## How to run

### From terminal

Run from the project root:

```bash
mvn compile exec:java
```

### From IDE

Open `src/main/java/tech/kood/rentaltracker/Main.java` and click **Run**

### First launch & sample data

`app.db` in the project root is seeded with 6 listed items, but the users table is empty.
On first launch the app asks for your username — your account gets id 1 and becomes
the owner of all the seeded items, so "View my inventory" is filled right away.

## How to run tests

```bash
mvn clean test
```

Coverage report: open [docs/coverage/index.html](docs/coverage/index.html) in a browser after cloning (Gitea shows HTML files as source code).

![Coverage](docs/coverage.png)

## Architecture

The code is split into five layers:

- **Transport** (`Menu`) — menus, prompts, lists
- **Service** — business rules and the item status state machine
- **Repository** — the only layer that talks to the database
- **Domain** (`model`) — `User`, `Item`, `Rental`
- **Infrastructure** — database connection and schema setup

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

| Exception | When it is thrown | Where |
| --- | --- | --- |
| `PersistenceException` | The database can't be opened, the schema can't be read or applied, or another database error happens | `DatabaseConnection`, `DatabaseExceptionHandler` |
| `ConstraintViolationException` | A write breaks a database rule: NOT NULL, UNIQUE, CHECK or foreign key | `DatabaseExceptionHandler` |
| `EntityNotFoundException` | A query expects a row and finds none (e.g. item or rental id doesn't exist) | repositories, services |
| `MappingException` | A database row can't be turned into a domain object (wrong type, unexpected NULL, unknown status) | `mapRow` in repositories |
| `ValidationException` | A business rule is broken (item already unlisted, relist with an active rental, duration ≤ 0, username already exists) | services |

Repositories catch every `SQLException` and pass it to `DatabaseExceptionHandler`,
which checks the SQLite error code and turns it into the right typed exception,
so the service layer never deals with raw SQL errors.

## Team - who did what

- Maria Kessewaa Ahenkora - Database foundation, user accounts and related tests
- Daniil Mihhailov - Item management and related tests
- Aleksandr Berdnikov - Rental management, Error handling and related tests
