# Security audit report: orders API (lab app)

**Scope:** the `vulnerable` tag of this repository: a Spring Boot REST API with registration, login (JWT), orders, an order search, and an admin user list.
**Method:** read the code, then attacked each finding with a real request against the running app and wrote a test for it. Every request below was run against the vulnerable build, and the same request was run again against the fixed build.
**Result:** 5 findings, all fixed, all covered by a test that fails if the flaw comes back.

| # | Finding | Severity |
|---|---------|----------|
| 1 | Broken object-level authorization (IDOR) | High |
| 2 | SQL injection in order search | Critical |
| 3 | Mass assignment on register | Critical |
| 4 | Hard-coded JWT secret and tokens that never expire | Critical |
| 5 | Unsalted MD5 password hashes | Medium |

Severity is my judgement of impact and ease of exploit for an API like this, not a scored CVSS value.

Setup for the examples (vulnerable build on port 8080): register two users, `alice@x.com` and `bob@x.com`, log in as each, and let `A` and `B` be their tokens. Alice creates an order (id 2).

---

## 1. Broken object-level authorization (IDOR) — High
**Where:** `OrderController.get`. The order is loaded with `findById(id)` and the caller is never compared to the owner.
**Attack:** Bob asks for Alice's order.
```bash
curl localhost:8080/api/orders/2 -H "Authorization: Bearer $B"
# 200 {"id":2,"item":"Gold watch","note":"deliver to 12 Rose St","ownerId":2,...}
```
**Impact:** every order, with delivery notes, is readable by any account, and ids are sequential.
**Fix** ([fd485d2](https://github.com/osamaalkhteeb/spring-security-audit-demo/commit/fd485d2)): look the order up by id **and** owner (`findByIdAndOwnerId`). Someone else's order now returns 404, the same as a missing one, so ids can't be probed.
**After:** Bob gets 404, Alice still gets 200.

## 2. SQL injection in order search — Critical
**Where:** `OrderController.search`. The `q` parameter is concatenated into the SQL text.
**Attack:** a UNION query reads a different table through the search box.
```bash
curl -G localhost:8080/api/orders/search -H "Authorization: Bearer $B" \
  --data-urlencode "q=zzz' UNION SELECT id, id, email, 0, password FROM app_user -- "
# 200 [{"item":"admin@example.com","note":"33607891a04dd1e842a6a2fef827eb94"}, {"item":"alice@x.com",...}, ...]
```
**Impact:** any logged-in user dumps all accounts and password hashes. With finding 5, those hashes crack fast.
**Fix** ([07bdc8e](https://github.com/osamaalkhteeb/spring-security-audit-demo/commit/07bdc8e)): bound parameters (`... owner_id = ? AND item LIKE ?`). The input is data and can never become SQL.
**After:** the same request returns `[]`, and a normal search still finds the caller's own orders.

## 3. Mass assignment on register — Critical
**Where:** `AuthController.register` took the `AppUser` entity as the request body, so every field, including `role` and `id`, was settable by the caller. The response also returned the password hash.
**Worst case:** one request with no token and `"id":1` replaces the administrator's email, password and role, and the real administrator is gone.
**Attack:**
```bash
curl -X POST localhost:8080/api/auth/register -H "Content-Type: application/json" \
  -d '{"email":"mallory@x.com","password":"pw-12345","role":"ADMIN"}'
# 201 {"id":4,"email":"mallory@x.com","password":"ec1cc982...","role":"ADMIN"}
# log in as mallory and let M be the token
curl localhost:8080/api/admin/users -H "Authorization: Bearer $M"     # 200
```
**Impact:** anyone becomes an administrator, or takes over an existing account, in one request.
**Fix** ([57997ac](https://github.com/osamaalkhteeb/spring-security-audit-demo/commit/57997ac)): a dedicated `RegisterRequest(email, password)` and a `UserResponse(id, email, role)`. The role is set on the server to `USER`; the hash is never returned.
**After:** the `role` and `id` fields are ignored, the admin endpoint returns 403.

## 4. Hard-coded JWT secret and tokens that never expire — Critical
**Where:** `SecurityConfig` held the signing key as a string constant (`changeme-changeme-changeme-12345`), and login issued tokens with no `exp` claim.
**Attack:** anyone who can read the repository signs their own token offline. No account is needed.
```bash
# a token with {"sub":"1","role":"ADMIN"} signed HS256 with the constant from the source
curl localhost:8080/api/admin/users -H "Authorization: Bearer $FORGED"    # 200
```
**Impact:** full admin access, and a stolen token works forever.
**Fix** ([642a65b](https://github.com/osamaalkhteeb/spring-security-audit-demo/commit/642a65b)): the secret comes from `JWT_SECRET` (Base64, at least 32 bytes). There is no default, and the app refuses to start without a valid one. Tokens now expire after 15 minutes (`JWT_TTL` to change it).
**After:** the forged token returns 401, and a normal token's `exp - iat` is 900 seconds. A unit test checks the short-secret refusal.
**Still open:** the decoder does not yet require an `exp` claim, and the role is trusted from the token until it expires.
**Note:** because the old secret was public, a real system would also rotate it and invalidate every token issued with it.

## 5. Unsalted MD5 password hashes — Medium
**Where:** `Md5.hex(password)` was the only protection.
**Proof:** two users with the same password had the identical hash `ec1cc982a96d8cfe0ceef5782b953009`, which is `md5("pw-12345")`.
**Impact:** after any leak (see finding 2), identical passwords stand out and common ones are cracked with a lookup table in seconds.
**Fix** ([781a3a9](https://github.com/osamaalkhteeb/spring-security-audit-demo/commit/781a3a9)): `BCryptPasswordEncoder`, which salts each hash and is deliberately slow.
**After:** hashes start with `$2`, and the same password gives a different hash for each user.
**Note:** BCrypt reads at most 72 bytes. This build does not check the length first, so a longer password is rejected with a 401 instead of a clear 400.
**Note:** the demo database is in memory, so there is nothing to migrate. On a real database I would keep verifying old MD5 hashes once at login and rewrite them as BCrypt, so users don't have to reset passwords.

---

## Verification
- `./mvnw test`: 10 tests pass on `main`. At the `vulnerable` tag the five finding tests asserted that each attack succeeded, and they passed there too.
- All five attacks were also run by hand with `curl` against the running vulnerable build (all succeeded) and the running fixed build (all blocked).

## Not covered
This is a small app, so these were out of scope and I did not test them: rate limiting and brute-force protection on login, account enumeration (an unknown email answers faster than a known one, and registering a taken email answers differently), input validation (email format, password length, order fields), CORS, HTTPS and security headers in deployment, dependency vulnerability scanning, logging of sensitive data, refresh-token and logout design, and any business-logic rules beyond ownership.
