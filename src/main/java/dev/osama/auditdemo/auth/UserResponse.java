package dev.osama.auditdemo.auth;

/** What the API says about a user: never the password hash. */
public record UserResponse(Long id, String email, String role) {
}
