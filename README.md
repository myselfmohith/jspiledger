# jspiledger

Double-entry ledger service with idempotent transfers, reversals and CSV reconciliation.

## Tech Stack

- Java, Spring Boot 4
- PostgreSQL
- Flyway (migrations)
- Spring Data JPA

## Run

1. Create the database:
   ```sql
   CREATE DATABASE jsiledger;
   ```
2. Set credentials in `src/main/resources/application.properties`:
   ```properties
   spring.datasource.url=jdbc:postgresql://localhost:5432/jspiledger
   spring.datasource.username=postgres
   spring.datasource.password=
   ```
3. Start (Flyway creates the tables on startup):
   ```bash
   mvn spring-boot:run
   ```

Server runs on `http://localhost:9090`.

## API

Transfer and reverse require the `X-APP-IDEM-KEY` header.

### Users

| Method | Path | Params |
|---|---|---|
| POST | `/user` | JSON body (user) |
| GET | `/user` | `id` |
| GET | `/user/balance` | `id` |

### Transactions

| Method | Path | Params |
|---|---|---|
| POST | `/transaction/transfer` | JSON body, `X-APP-IDEM-KEY` |
| POST | `/transaction/reverse` | `transactionId`, `X-APP-IDEM-KEY` |
| GET | `/transaction/list` | `userId`, `pageNum` (default 0) |
| POST | `/transaction/reconcile` | `csvFile` (multipart), `startTime`, `endTime` |

**Transfer**
```bash
curl -X POST 'http://localhost:9090/transaction/transfer' \
  -H 'Content-Type: application/json' \
  -H 'X-APP-IDEM-KEY: 7f3c2a1e-0001' \
  -d '{"payerID": 1001, "receiverID": 1002, "amount": 500.00, "currency": "INR", "transactionNote": "Rent"}'
```

**Reverse**
```bash
curl -X POST 'http://localhost:9090/transaction/reverse?transactionId=1000' \
  -H 'X-APP-IDEM-KEY: 7f3c2a1e-0002'
```

**Reconcile**
```bash
curl -X POST 'http://localhost:9090/transaction/reconcile?startTime=2026-11-01T00:00:00Z&endTime=2026-11-30T00:00:00Z' \
  -F 'csvFile=@transactions.csv'
```
Returns matched, missing, extra and mismatched transactions.

## Design

- **Double entry:** each transfer writes two rows (debit + credit) that share one `TID` from a DB sequence. Legs must sum to zero.
- **Idempotency:** `INSERT ... ON CONFLICT DO NOTHING` on the key, plus a request hash. Same key + same request replays the stored response; same key + different request is rejected.
- **No deadlocks:** both users are locked (`FOR UPDATE`) in a fixed ID order.
- **Reversal:** a new opposite transfer pointing to the original via `PARENT_ID`. Unique `(UID, PARENT_ID)` blocks double reversal.
- **Money:** `NUMERIC(20,4)` in DB, `BigDecimal` in Java, compared with `compareTo`.
- **Validation:** positive amount, same currency, payer ≠ receiver, non-negative balance (DB `CHECK`).

## Schema

- `USERS`: `UID`, `F_NAME_EAR`, `CURRENCY`, `BALANCE`, `IS_REVOKED`
- `TRANSACTIONS`: `ID`, `TID`, `UID`, `TYPE`, `AMOUNT`, `DESCRIPTION_EAR`, `PARENT_ID`, `TIME`
- `IDEMPOTENCY`: `KEY`, `REQUEST_HASH`, `STATUS`, `RESPONSE`, `TIME`

Full DDL: `src/main/resources/db/migration/V1__initial.sql`

## TODO

- [ ] Publish to Kafka
  - [ ] Balance fetcher service
  - [ ] Transactions service
  - [ ] Notification service
- [ ] Encryption for `_EAR` fields
- [ ] Currency conversions
