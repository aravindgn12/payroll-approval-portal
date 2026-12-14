![Payroll Approval Portal · Batch entry   /   Approval rules   /   Account statements](docs/header.svg)

![Java 17](https://img.shields.io/badge/Java%2017-1354a8?style=flat-square) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-076880?style=flat-square) ![React](https://img.shields.io/badge/React-623bac?style=flat-square) ![PostgreSQL](https://img.shields.io/badge/PostgreSQL-1354a8?style=flat-square)

# Payroll Approval Portal

A local simulation of a payroll review. An operator enters payments manually or imports a spreadsheet. The API calculates the total and the number of distinct approvals required. Approvers review individual batches and confirm decisions with their own passwords.

[Run locally](#run-locally) · [Try the API](#try-the-api) · [Approval service](backend/src/main/java/com/payrollbackend/service/US5_ApprovalService.java) · [Tests](backend/src/test/java/com/payrollbackend/WorkflowTest.java)

![Payroll sandbox landing page with a three-step guide](docs/preview.png)

## How a batch moves

```mermaid
flowchart LR
  A[React operator form] --> B[Spring Security]
  B --> C[Compute totals and thresholds]
  C --> D[(PostgreSQL)]
  E[React approver view] --> B
  B --> F[Password confirmation]
  F --> G{Decision}
  G -->|Reject| H[Rejected]
  G -->|Approve| I{Enough distinct approvals?}
  I -->|No| J[Pending]
  I -->|Yes| K[Approved and simulated debit]
  H --> D
  J --> D
  K --> D
```

For INR batches the first threshold is ₹1,000,000 inclusive for one approval. Amounts above that and below ₹2,500,000 require two. At ₹2,500,000 or more, three are required. The [creation service](backend/src/main/java/com/payrollbackend/service/US3_PayrollCreationService.java) uses fixed demonstration rates for USD and EUR.

## Run locally

### Quick start with Docker Compose

From the repository root, use Bash, OpenSSL and Docker Compose v2. Each session generates fresh demo credentials. The frontend proxies API calls to Spring Boot and only the web port is bound to loopback.

```bash
source scripts/demo-env.sh
docker compose up --build --wait
python3 scripts/check_demo.py
```

The optional Python check submits a synthetic ₹125 batch, approves it and verifies the simulated debit in PostgreSQL. Visit [the portal](http://localhost:3000) and sign in as `operator` or `approver`. In a private terminal, use `echo "$OPERATOR_PASSWORD"` or `echo "$APPROVER_PASSWORD"` to view the corresponding temporary password. Two additional logins use `APPROVER2_PASSWORD` and `APPROVER3_PASSWORD`.

Keep the same terminal open for `docker compose down`. The database is disposable and loses all data on stop. The API examples below use port `8080` for local development. In Compose use port `3000`.

### Local development

Use JDK 17, Maven 3.9, Node.js 22 with npm, OpenSSL and PostgreSQL. Create a dedicated local role named `payroll` and a fresh database it owns. In a Bash terminal with PostgreSQL administration access, run the following once.

```bash
createuser --pwprompt payroll
createdb --owner=payroll payroll
```

From the repository root, supply the role password and generate a fresh signing key. Choose four different temporary passwords at the prompts. Keep them for the browser session.

```bash
read -rsp "Database password: " DB_PASSWORD && echo
export DB_PASSWORD JWT_SECRET="$(openssl rand -base64 32)"
for name in OPERATOR_PASSWORD APPROVER_PASSWORD APPROVER2_PASSWORD APPROVER3_PASSWORD; do
  read -rsp "Choose $name: " "$name" && echo
  export "$name"
done
export DDL_MODE=update DEMO_SEED=true
mvn -f backend/pom.xml spring-boot:run
```

The default JDBC URL is `jdbc:postgresql://localhost:5432/payroll`. Override it with `DB_URL` and set `DB_USER` for a different role. Only use `update` with a disposable database. Seeding inserts synthetic accounts when the account table is empty. In a second terminal, run `cd frontend && npm ci && npm start`. Visit [localhost:3000](http://localhost:3000). Use `operator` for entry and `approver`, `approver2` or `approver3` for review.

## Try the API

With the backend running, use another Bash terminal with curl and jq. The login response contains `token`, `username` and `roles`.

```bash
api=http://localhost:8080/api
read -rsp "Operator password: " password && echo
token=$(printf '%s' "$password" | jq -Rs '{username:"operator",password:.}' |
  curl -fsS -H 'Content-Type: application/json' --data-binary @- "$api/auth/login" |
  jq -er .token)
unset password
curl -fsS -H "Authorization: Bearer $token" "$api/accounts"
curl -fsS -H "Authorization: Bearer $token" "$api/us3/batch/grid"
unset token
```

<details>
<summary>Route guide and verification</summary>

| Task | Endpoint | Role |
| --- | --- | --- |
| Submit payments | `POST /api/us3/batch` | Operator |
| Inspect batch | `GET /api/us4/batch/{reference}` | Both |
| List pending | `GET /api/us5/approval/pending` | Approver |
| Confirm a decision | `POST /api/us5/approval/approve` or `/reject` | Approver |
| Inspect a statement | `GET /api/account-statement/{accountNumber}/statement` | Both |

[OpenAPI UI](http://localhost:8080/swagger-ui/index.html) is available when the API runs. The UI defaults to `http://localhost:8080`. Set `REACT_APP_API_ORIGIN` before starting React if you change `PORT`.

Run `mvn -f backend/pom.xml test` for MockMvc tests against H2. In `frontend` run `npm ci`, `CI=true npm test -- --watchAll=false --runInBand` and `npm run build`.

</details>

## Scope

Use invented records only. This demo has in-memory users, browser local storage, floating-point payment amounts and fixed exchange rates. It does not transfer money. Production payroll would require decimal accounting, concurrency controls, an audit trail and independent security review. Do not use real payroll files or account details.
