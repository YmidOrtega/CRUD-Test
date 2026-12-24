# CRUD-Test

**My first solo backend project: a user API on MySQL with JWT authentication, written without AI.** I
came back to it later and found that the sign-up token unlocked the whole API. This README is the API as it
works today, the flaws I found, and the test that proves each one is gone.

> A learning project. The business logic is simple on purpose: the goal was to see how a real database,
> versioned migrations and token authentication fit together.

## What I found, and how I know it is fixed

Revisiting it with more experience, comparing what the API promised with what it did:

| Flaw | Fix |
|---|---|
| The partial (sign-up) token and the access token were the same JWT: same signature, issuer and user, only the expiry differed. The sign-up token opened the whole API for 15 minutes | Every token carries its type in a `typ` claim (`access` or `partial`), and checking it is part of validating the token. The security filter only accepts access tokens |
| A `PENDING` account could log in without finishing its sign-up | Only an `ACTIVE` account authenticates, at login and on every request with an earlier token |
| Any signed-in user could deactivate or rename another account by changing the id | Renaming or deactivating an account requires being its owner or an admin |
| The signing secret was written in the code, in a public repository | It comes from `JWT_SECRET`, and the application does not start without it (32 characters or more) |
| On a fresh database, sign-up always failed: no migration created the default plan every user gets | A migration creates it |
| Token expiry assumed the -05:00 zone; on a server elsewhere, tokens lived hours too long | Expiry is computed in UTC |

[`SecurityFlowIntegrationTest`](src/test/java/com/crudtest/test/module/auth/SecurityFlowIntegrationTest.java)
walks the whole flow against a real MySQL (sign-up, activation, login, deactivation) with one case per
guarantee. To check that it catches the flaws, I also ran it against the original code: **5 of its 6 cases
failed**. With the fixes, all 6 pass.

What was already right: consuming a partial token uses optimistic locking (`@Version`), so two concurrent
requests with the same token cannot activate an account twice; a monthly job deletes used and expired
partial tokens; and the schema evolved through 18 Flyway migrations.

### The second look

The first round fixed who gets in. A later audit, attacking the running API, asked what one account can learn
about another:

| Flaw | Fix |
|---|---|
| `GET /` showed every user's email and role to anyone signed in: `getUsername()` returns the email, because that is the login name for Spring Security | The list returns the uuid and the profile name, nothing else |
| `GET /?sort=phoneNumber` sorted by a hidden field, so comparing positions revealed another user's phone in about 31 steps | The order is fixed; the client only picks the page |
| Unlimited login attempts, and one-letter passwords | 5 failures per account and address in 15 minutes, then `429` with `Retry-After`; passwords from 10 characters to 72 bytes, all that BCrypt reads |
| A login took 65 ms for a real account and 5 ms for a missing one | The same hashing work either way: 66 and 63 ms |
| Renaming accepted an empty name or `<script>` | The rule was already written; nothing was running it |
| `HEAD /{id}` skipped the admin rule written for `GET`, and an admin could deactivate a super admin | The rule sits on the method, not on the verb, and rank is checked |
| A repeated email, broken JSON and any unexpected error all answered 404 | 409, 400 and 500, and the last one reaches the log |
| Hibernate edited the schema next to Flyway, and had turned the plan price into a `double` | Flyway owns the schema, Hibernate only validates it, and the price is a `DECIMAL` again |

[`AccountPrivacyIntegrationTest`](src/test/java/com/crudtest/test/module/user/AccountPrivacyIntegrationTest.java)
covers the first seven. On the code before this round, **all 11 of its cases failed**.

**Still open:** there is no email verification, so sign-up reveals whether an address is taken (at most 20 tries
an hour per address), and anyone can reserve an email that is not theirs. The attempt counters live in memory: they
serve one instance and reset with it.

## How sign-up works

1. `POST /register` with email and password creates the account as `PENDING` and returns a partial token
   that lives 15 minutes and is good for one thing: completing the profile.
2. `POST /complete-registration` with that token fills in the profile, consumes the token and moves the
   account to `ACTIVE`.
3. `POST /login` returns an access token that lives one hour.

Account states follow a five-state machine (`PENDING`, `ACTIVE`, `INACTIVE`, `SUSPENDED`, `DELETED`) that
allows only certain transitions; a deleted account never comes back.

| Endpoint | Who |
|---|---|
| `POST /register` | anyone; returns the partial token |
| `POST /complete-registration` | holder of a partial token |
| `POST /login` | an `ACTIVE` account |
| `GET /` | signed in; lists active users by name |
| `PUT /` | the account's owner or an admin; renames it |
| `GET /{id}` | admin |
| `DELETE /{id}` | the account's owner or an admin; deactivates it |

## Run it

Java 21 and a MySQL server:

```bash
git clone https://github.com/YmidOrtega/CRUD-Test.git
cd CRUD-Test
export DB_HOST=localhost:3306
export DB_MSQL_USERNAME=...
export DB_MSQL_PASSWORD=...
export JWT_SECRET=...        # 32 characters or more, or the app refuses to start
./mvnw spring-boot:run
```

Flyway builds the schema in the `YmidDB` database.

## Testing

```bash
./mvnw test
```

The tests run on the `test` profile against a separate `YmidDB_Test` database on the same `DB_HOST`, with
a test-only signing secret. Besides the two security suites, they cover the partial token repository and the
user controller.

## Project layout

```
src/main/java/com/crudtest/test/
├── module/auth/     JWT issuing and validation, partial tokens, login and its attempt limit
├── module/user/     Sign-up, profile, state machine, user endpoints
├── module/plan/     The plan every user is assigned
└── infra/           Security filter chain, error handling, OpenAPI
src/main/resources/db/migration/   Flyway migrations
```

Spring Boot 4.2, Spring Security, Spring Data JPA, MapStruct, Auth0 java-jwt, MySQL and Flyway.

---

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/img/seal-dark.svg" />
  <img src="docs/img/seal-light.svg" alt="Seal: CRUD-Test, handbuilt by Ymid, Spring Boot 4.2, MySQL and Flyway, JWT, since 2025. Its serial number lists the six guarantees of SecurityFlowIntegrationTest, five of which failed on the original code" width="880" />
</picture>

<sub>The serial number is the six guarantees of
[`SecurityFlowIntegrationTest`](src/test/java/com/crudtest/test/module/auth/SecurityFlowIntegrationTest.java),
one test each. Five of them failed on the code I first wrote.
Each long tick of the ring is one of them. By [Ymid Ortega](https://github.com/YmidOrtega).</sub>
