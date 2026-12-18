package dev.osama.auditdemo.auth;

import java.time.Instant;

import dev.osama.auditdemo.config.JwtProperties;
import dev.osama.auditdemo.user.AppUser;
import dev.osama.auditdemo.user.AppUserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
class AuthController {

	private final AppUserRepository users;
	private final JwtEncoder encoder;
	private final JwtProperties jwtProperties;
	private final PasswordEncoder passwordEncoder;

	AuthController(AppUserRepository users, JwtEncoder encoder, JwtProperties jwtProperties,
			PasswordEncoder passwordEncoder) {
		this.users = users;
		this.encoder = encoder;
		this.jwtProperties = jwtProperties;
		this.passwordEncoder = passwordEncoder;
	}

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	UserResponse register(@RequestBody RegisterRequest request) {
		AppUser user = new AppUser();
		user.setEmail(request.email());
		user.setPassword(passwordEncoder.encode(request.password()));
		user.setRole("USER"); // the only way to get an admin is to change it in the database
		AppUser saved = users.save(user);
		return new UserResponse(saved.getId(), saved.getEmail(), saved.getRole());
	}

	@PostMapping("/login")
	TokenResponse login(@RequestBody LoginRequest request) {
		AppUser user = users.findByEmail(request.email())
				.filter(u -> passwordEncoder.matches(request.password(), u.getPassword()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Bad credentials"));
		Instant now = Instant.now();
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.subject(user.getId().toString())
				.claim("role", user.getRole())
				.issuedAt(now)
				.expiresAt(now.plus(jwtProperties.ttl()))
				.build();
		String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
				.getTokenValue();
		return new TokenResponse(token);
	}
}
