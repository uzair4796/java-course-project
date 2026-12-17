# FCC Banking Management System (BMS)

Java course project - Intro to Java Programming (CSCS 290-A), Forman Christian College.
Desktop banking application: **JavaFX + FXML** front end, **Java OOP** back end, **SQLite via JDBC** for persistence.

> The guidelines require the DBMS to be approved by the instructor. This project uses **SQLite**
> (zero-install, single file `bms.db`). Confirm it with your instructor. A MySQL port only needs
> `Database.java` (URL/driver) and `schema.sql` (`AUTOINCREMENT` -> `AUTO_INCREMENT`, `datetime('now')` -> `NOW()`).

## Software requirements
* JDK 17 or later
* Maven 3.8+ (downloads JavaFX 21 and the SQLite JDBC driver automatically)
* IntelliJ IDEA or VS Code (optional)

## Run
```bash
cd bms
mvn javafx:run
```
The database file `bms.db` is created in the working folder on first launch. Tables are created from
`src/main/resources/db/schema.sql` (a copy is in `database/schema.sql`) and a default administrator is seeded.
No manual database setup is needed. To start fresh, close the app and delete `bms.db`.

**IntelliJ:** File > Open > select `pom.xml` > "Open as Project", then run the Maven goal `javafx:run`
(Maven tool window > Plugins > javafx > javafx:run).

### Default administrator
| Username | Password |
|----------|----------|
| `admin`  | `admin123` (change it from the "Change password" button) |

Customers are created by the administrator (Customers tab), who also sets their username and initial PIN.
The login screen opens on **Customer login**; use the "Administrator login" link for the admin screen.

## Run the automated backend check
```bash
mvn test-compile org.codehaus.mojo:exec-maven-plugin:3.1.0:java \
    -Dexec.mainClass=com.fcc.bms.BackendSmokeTest -Dexec.classpathScope=test
```
Runs 47 checks (validation, savings/checking rules, atomic transfer rollback, frozen/closed accounts,
access control, statements, PIN change) against a temporary database.

## Project layout
```
src/main/java/com/fcc/bms
  Main.java                 JavaFX entry point
  config/AppConfig          DB URL, limits, default rule values
  model/                    BankAccount (abstract) <- SavingsAccount, CheckingAccount; Customer, Transaction, User, enums
  dao/                      CustomerDao, AccountDao, TransactionDao, UserDao  (all JDBC, PreparedStatement only)
  db/Database               the single place that creates connections + initialises the schema
  service/                  BankService (business rules), AuthService, Tx (JDBC transaction/commit/rollback), Session
  controller/               LoginController, AdminController, CustomerController  (UI only)
  util/                     Validator, Money, PasswordHasher, DateUtil, SceneManager, UiUtil
src/main/resources
  fxml/                     login.fxml, admin-dashboard.fxml, customer-dashboard.fxml  (SceneBuilder compatible)
  css/style.css
  db/schema.sql             database schema
```

## How the requirements are met
| Requirement | Where |
|---|---|
| Abstract superclass + inheritance + polymorphism | `BankAccount` defines `deposit/withdraw`; `SavingsAccount` / `CheckingAccount` override `checkWithdrawalRules` and `calculateWithdrawalFee` |
| Savings minimum balance | `SavingsAccount.checkWithdrawalRules` |
| Checking overdraft limit + fee | `CheckingAccount` (fee charged whenever a withdrawal leaves the balance below zero, recorded as its own `OVERDRAFT_FEE` ledger row) |
| ACTIVE / FROZEN / CLOSED enforced in backend | `BankAccount.requireActive()` is called by every deposit/withdrawal/transfer |
| Unique account numbers `ACC-0042` | `AccountDao.nextAccountNumber` + `UNIQUE` constraint |
| Atomic transfer (commit/rollback) | `BankService.transfer` runs inside `Tx.run`, which sets `autoCommit(false)`, commits on success and rolls back on any exception |
| Concurrent operations | `Tx` serialises every unit of work with a lock |
| BigDecimal money | all amounts are `BigDecimal`; stored as integer cents in the DB (`Money`) |
| PreparedStatement / try-with-resources | every DAO method |
| Hashed credentials | salted PBKDF2 (`PasswordHasher`) |
| Customer can only see own data | services take `ownerId`; foreign accounts report "not found" |
| Mini statement (latest 5) / full statement with running balance | `TransactionDao.findLatest/findAll`; `balance_after_cents` is stored with each ledger row, nothing is fabricated |
| No raw stack traces for users | `Tx.translate` + `UiUtil.run` convert exceptions to friendly messages (details go to the log) |

## Business rules (defaults in `AppConfig`)
* Savings: minimum balance 100.00 (set per account), interest rate 3.50% (informational)
* Checking: overdraft limit 500.00 (set per account), overdraft fee 5.00
* Max amount per transaction: 10,000,000.00; max 2 decimal places
* Customer PIN: 4-6 digits. Admin password: 6+ characters, no spaces
* National ID: 13 digits. Email, phone, username formats validated; National ID, email and username must be unique
* Closing an account pays out any positive balance (logged as a withdrawal); an overdrawn account cannot be closed. Closed accounts cannot be reopened.

## Demo script (matches section 11.2 of the guidelines)
1. Log in as `admin`; try a wrong password first (error shown).
2. Customers tab: create "Ali Khan" (try a bad PIN / duplicate National ID to show validation).
3. Accounts tab: open a Savings (deposit 1000) and a Checking (deposit 50) account for him.
4. Teller tab: deposit, withdraw below the savings minimum (rejected), overdraw checking (fee applied), over the limit (rejected).
5. Freeze an account; show that deposit/withdraw/transfer are rejected; unfreeze.
6. Log out, log in as the customer: view accounts, transfer between accounts, transfer to the same / a missing account (rejected).
7. Statements tab: mini statement (5 rows) and full statement with running balance.
8. Change PIN, log out, log in with the new PIN.
9. **Persistence:** close the application completely, start it again, log in - data, balances, statuses and history are still there.
10. Admin: close an account.

## Troubleshooting
* `JavaFX runtime components are missing` - run through Maven (`mvn javafx:run`) or add the JavaFX VM options in your IDE.
* "The database could not be opened" - the working folder must be writable.
* Reset everything: close the app, delete `bms.db`.
