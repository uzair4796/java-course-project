-- FCC Banking Management System - database schema (SQLite)
-- Money is stored as integer cents to avoid floating-point errors.
-- Statements are separated by semicolons. Do not use semicolons inside comments.

CREATE TABLE IF NOT EXISTS customers (
    customer_id  INTEGER PRIMARY KEY AUTOINCREMENT,
    full_name    TEXT NOT NULL CHECK (length(trim(full_name)) BETWEEN 2 AND 60),
    national_id  TEXT NOT NULL UNIQUE,
    email        TEXT NOT NULL UNIQUE,
    phone        TEXT NOT NULL,
    address      TEXT NOT NULL,
    created_at   TEXT NOT NULL DEFAULT (datetime('now','localtime'))
);

CREATE TABLE IF NOT EXISTS users (
    user_id        INTEGER PRIMARY KEY AUTOINCREMENT,
    username       TEXT NOT NULL UNIQUE COLLATE NOCASE,
    password_hash  TEXT NOT NULL,
    salt           TEXT NOT NULL,
    role           TEXT NOT NULL CHECK (role IN ('ADMIN','CUSTOMER')),
    customer_id    INTEGER UNIQUE REFERENCES customers(customer_id),
    CHECK ((role = 'CUSTOMER' AND customer_id IS NOT NULL) OR (role = 'ADMIN' AND customer_id IS NULL))
);

CREATE TABLE IF NOT EXISTS accounts (
    account_id             INTEGER PRIMARY KEY AUTOINCREMENT,
    account_number         TEXT NOT NULL UNIQUE,
    customer_id            INTEGER NOT NULL REFERENCES customers(customer_id),
    account_type           TEXT NOT NULL CHECK (account_type IN ('SAVINGS','CHECKING')),
    balance_cents          INTEGER NOT NULL,
    status                 TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','FROZEN','CLOSED')),
    interest_rate          REAL,
    min_balance_cents      INTEGER,
    overdraft_limit_cents  INTEGER,
    overdraft_fee_cents    INTEGER,
    created_at             TEXT NOT NULL DEFAULT (datetime('now','localtime')),
    CHECK (account_type <> 'SAVINGS'  OR (interest_rate IS NOT NULL AND min_balance_cents IS NOT NULL)),
    CHECK (account_type <> 'CHECKING' OR (overdraft_limit_cents IS NOT NULL AND overdraft_fee_cents IS NOT NULL))
);

CREATE TABLE IF NOT EXISTS transactions (
    txn_id               INTEGER PRIMARY KEY AUTOINCREMENT,
    account_number       TEXT NOT NULL REFERENCES accounts(account_number),
    txn_type             TEXT NOT NULL CHECK (txn_type IN ('DEPOSIT','WITHDRAWAL','TRANSFER_OUT','TRANSFER_IN','OVERDRAFT_FEE')),
    amount_cents         INTEGER NOT NULL CHECK (amount_cents > 0),
    balance_after_cents  INTEGER NOT NULL,
    related_account      TEXT,
    description          TEXT,
    created_at           TEXT NOT NULL DEFAULT (datetime('now','localtime'))
);

CREATE INDEX IF NOT EXISTS idx_txn_account ON transactions(account_number, txn_id);
CREATE INDEX IF NOT EXISTS idx_accounts_customer ON accounts(customer_id);
