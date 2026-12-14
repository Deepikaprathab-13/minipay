# 💸 MiniPay — Digital Wallet with Safe Money Transfers

A full-stack wallet app: add money, **send money to other users by email**, and see your transaction history.
The focus is on doing money **correctly**: every transfer is all-or-nothing, balances can never go negative, and a double-click or network retry never pays twice.

> Built with Spring Boot + React. JWT security, ACID transactions, row locking, idempotent API.

## ✨ Features
- Sign up → a wallet is created automatically
- Add money (demo top-up, no real payment gateway)
- Send money to another user by email, with an optional note
- Transaction history with filter (All / Transfers / Top-ups) and pagination
- Input validation, clear error messages (insufficient balance, unknown receiver, sending to yourself)

## 🔒 How money safety works
| Problem | How it is handled |
|---|---|
| Debit happens but credit fails | `@Transactional` — debit, credit and ledger row commit together or roll back together |
| Two transfers read the same old balance (lost update) | Both wallets are locked with `SELECT ... FOR UPDATE` (pessimistic locking) |
| A→B and B→A at the same time cause a deadlock | Wallets are always locked in ascending id order |
| Balance goes negative | Balance is checked **after** locking, against the real current value |
| User double-clicks / request is retried | `Idempotency-Key` header + unique `(from_wallet, key)` constraint — same key moves money only once |
| Rounding errors | `BigDecimal` with 2 decimals, never `double` |
| Someone moves another user's money | The wallet is found from the **JWT**, never from a request field |

## 🛠 Tech stack
| Layer | Tech |
|---|---|
| Backend | Java 17, Spring Boot 3.3, Spring Security, JWT, JPA/Hibernate, BCrypt |
| Database | H2 (default, zero setup) · MySQL (profile `mysql`) |
| Frontend | React 19, Vite, React Router |
| API docs | Swagger UI (springdoc) |
| Testing | JUnit 5, MockMvc, multi-threaded concurrency tests |
| DevOps | Docker Compose, nginx, GitHub Actions CI |

## 🚀 Run locally
**Backend** (port 8080)
```bash
cd backend
mvn spring-boot:run
```
**Frontend** (port 5173) — second terminal
```bash
cd frontend
npm install
npm run dev
```
Open http://localhost:5173

**Or with Docker:** `docker compose up --build` → http://localhost:3000

## 🔑 Demo accounts
| User | Email | Password |
|---|---|---|
| Alice | alice@minipay.dev | Alice@123 |
| Bob | bob@minipay.dev | Bob@123 |

## 📚 API (Swagger: http://localhost:8080/swagger-ui/index.html)
| Method | Endpoint | Notes |
|---|---|---|
| POST | `/api/auth/register`, `/api/auth/login` | Public |
| GET | `/api/wallet` | My balance |
| POST | `/api/wallet/topup` | `{ amount, note }` |
| POST | `/api/wallet/transfer` | `{ toEmail, amount, note }` + header `Idempotency-Key` |
| GET | `/api/wallet/transactions?type=&page=&size=` | My history, newest first |

## ✅ Tests
```bash
cd backend && mvn verify
```
- Transfer moves money and writes a ledger row
- Insufficient balance → rejected, balances unchanged (rollback)
- Cannot send to yourself / unknown receiver
- Same idempotency key → money moves once
- **8 parallel transfers in both directions** → total money constant, no deadlock
- **8 parallel spends from a 500 balance** → exactly 5 succeed, balance never negative
- HTTP flow: register → top-up → transfer → history, 401 without token, validation errors

## 📸 Screenshots
**Wallet: send money and see recent activity**

![Wallet](docs/wallet.png)

**Safe by design: insufficient balance is rejected, balance unchanged**

![Insufficient balance](docs/error.png)

**Transaction history**

![History](docs/history.png)

