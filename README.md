# Spring Security Audit Demo

[![CI](https://github.com/osamaalkhteeb/spring-security-audit-demo/actions/workflows/ci.yml/badge.svg)](https://github.com/osamaalkhteeb/spring-security-audit-demo/actions/workflows/ci.yml)

A small Spring Boot orders API that I built with **five real, common security flaws**, then attacked, fixed one by one, and locked in with tests. It shows how I review a backend, and what a finished review looks like.

This is a lab app I wrote for the purpose. It is not a client's code.

| # | Finding | Severity | Attack proven | Fix commit |
|---|---------|----------|---------------|------------|
| 1 | Broken object-level authorization (IDOR) | High | Any user reads any order by id | [fd485d2](https://github.com/osamaalkhteeb/spring-security-audit-demo/commit/fd485d2) |
| 2 | SQL injection in order search | Critical | One request dumps every user and password hash | [07bdc8e](https://github.com/osamaalkhteeb/spring-security-audit-demo/commit/07bdc8e) |
| 3 | Mass assignment on register | Critical | A caller registers as ADMIN, or overwrites the administrator | [57997ac](https://github.com/osamaalkhteeb/spring-security-audit-demo/commit/57997ac) |
| 4 | JWT secret in source code, tokens never expire | Critical | Forge an admin token offline | [642a65b](https://github.com/osamaalkhteeb/spring-security-audit-demo/commit/642a65b) |
| 5 | Unsalted MD5 password hashes | Medium | Equal passwords give equal, quickly cracked hashes | [781a3a9](https://github.com/osamaalkhteeb/spring-security-audit-demo/commit/781a3a9) |

Read **[AUDIT-REPORT.md](AUDIT-REPORT.md)** for the full write-up: how each flaw was found, the exact request that exploits it, the fix, and what I did not cover.

## How the repo is laid out
- Tag [`vulnerable`](https://github.com/osamaalkhteeb/spring-security-audit-demo/tree/vulnerable): the app before any fix. Its tests assert that each attack **works**.
- One commit per fix. Each commit changes the code and turns that finding's test around, so the same attack is checked to **fail**.
- Tag [`fixed`](https://github.com/osamaalkhteeb/spring-security-audit-demo/tree/fixed): all five fixed, the tests are now regression tests. `main` adds the report, CI and more tests.
- See the whole fix for one finding: `git show 07bdc8e`.

## Run it
Java 21. No database to install (in-memory H2).

```bash
# the vulnerable version, to try the attacks yourself
git checkout vulnerable
sh mvnw spring-boot:run

# the fixed version needs a signing key, and refuses to start without one
git checkout main
export JWT_SECRET=$(openssl rand -base64 48)
./mvnw spring-boot:run

./mvnw test        # 10 tests on main; the 5 at the vulnerable tag prove the attacks
```

## Stack
Spring Boot 4.2, Spring Security with the OAuth2 resource server (HS256 JWT), Spring Data JPA, H2, JUnit 6 and MockMvc.

Need this kind of review on your own Spring Boot or AI-generated backend? Fiverr: [osama_alkhteeb](https://www.fiverr.com/osama_alkhteeb).
