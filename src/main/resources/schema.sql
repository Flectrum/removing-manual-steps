CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY,
    username TEXT NOT NULL UNIQUE,
    password TEXT NOT NULL,
    created_at TEXT DEFAULT (datetime('now', 'localtime'))
);


CREATE TABLE IF NOT EXISTS listed_items (
    item_id INTEGER PRIMARY KEY,
    owner_id INTEGER NOT NULL,
    item_name TEXT NOT NULL,
    description TEXT NOT NULL,
    cost_per_day INTEGER NOT NULL,
    status TEXT NOT NULL DEFAULT 'available'   CHECK (status IN ('available', 'rented', 'unlisted')),
    created_at TEXT DEFAULT (datetime('now', 'localtime')),
    FOREIGN KEY (owner_id) REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS rentals (
    rental_id INTEGER PRIMARY KEY,
    start_time TEXT NOT NULL DEFAULT (datetime('now', 'localtime')),
    item_id INTEGER NOT NULL,
    renter_id INTEGER NOT NULL,
    status TEXT NOT NULL DEFAULT 'active'  CHECK (status IN ( 'active', 'closed')),
    returned_at TEXT,
    end_time TEXT NOT NULL,
    FOREIGN KEY (item_id) REFERENCES listed_items (item_id),
    FOREIGN KEY (renter_id) REFERENCES users (id)
);
