package dev.osama.auditdemo.auth;

/** Only the fields a caller may set. Anything else in the JSON body (role, id, ...) is ignored. */
public record RegisterRequest(String email, String password) {
}
