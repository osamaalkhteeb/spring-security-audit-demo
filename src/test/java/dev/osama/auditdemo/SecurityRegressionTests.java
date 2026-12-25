package dev.osama.auditdemo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import dev.osama.auditdemo.user.AppUserRepository;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.util.DigestUtils;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MvcResult;

/**
 * One test per finding. At the `vulnerable` tag each test asserted that the attack WORKS. Each fix commit turned
 * its test around, so the same attack is now checked to FAIL on every build.
 */
class SecurityRegressionTests extends ApiTest {

	@Autowired
	AppUserRepository users;

	/** 1. Broken object-level authorization (IDOR): any logged-in user could read anyone's order by id. FIXED. */
	@Test
	void idor_bobCannotReadAlicesOrder() throws Exception {
		Account alice = registerAndLogin();
		Account bob = registerAndLogin();
		long aliceOrder = createOrder(alice, "Gold watch", "deliver to 12 Rose St");

		mockMvc.perform(get("/api/orders/" + aliceOrder).header("Authorization", bob.bearer()))
				.andExpect(status().isNotFound());
		mockMvc.perform(get("/api/orders/" + aliceOrder).header("Authorization", alice.bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.note").value("deliver to 12 Rose St"));
	}

	/** 2. SQL injection in the search box: one request dumped the user table, password hashes included. FIXED. */
	@Test
	void sqlInjection_searchIsParameterised() throws Exception {
		Account victim = registerAndLogin();
		Account attacker = registerAndLogin();
		String payload = "zzz' UNION SELECT id, id, email, 0, password FROM app_user -- ";

		MvcResult result = mockMvc.perform(get("/api/orders/search").param("q", payload)
						.header("Authorization", attacker.bearer()))
				.andExpect(status().isOk())
				.andReturn();

		String hash = users.findByEmail(victim.email()).orElseThrow().getPassword();
		assertThat(result.getResponse().getContentAsString())
				.isEqualTo("[]")
				.doesNotContain(victim.email())
				.doesNotContain(hash);

		// A normal search still finds the caller's own orders.
		createOrder(attacker, "Gold watch", "mine");
		mockMvc.perform(get("/api/orders/search").param("q", "watch").header("Authorization", attacker.bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].item").value("Gold watch"));
	}

	/** 3. Mass assignment: the register body was bound onto the user entity, so a caller picked their role. FIXED. */
	@Test
	void massAssignment_roleInRegisterBodyIsIgnored() throws Exception {
		String withRole = "{\"email\": \"%s\", \"password\": \"%s\", \"role\": \"ADMIN\"}";
		Account sneaky = registerAndLogin(withRole);

		mockMvc.perform(get("/api/admin/users").header("Authorization", sneaky.bearer()))
				.andExpect(status().isForbidden());

		// The response never shows a password hash, and the role is USER whatever was asked for.
		mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
						.content(withRole.formatted(uniqueEmail(), PASSWORD)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.role").value("USER"))
				.andExpect(jsonPath("$.password").doesNotExist());
	}

	/** The signing secret the vulnerable baseline kept in its source code. Anyone who read the repo had it. */
	private static final String LEAKED_SECRET = "changeme-changeme-changeme-12345";

	/** 4. The JWT secret was a constant in the source code and tokens never expired. FIXED. */
	@Test
	void jwtSecret_forgedTokenRejectedAndTokensExpire() throws Exception {
		SecretKeySpec leakedKey = new SecretKeySpec(LEAKED_SECRET.getBytes(), "HmacSHA256");
		NimbusJwtEncoder attackerEncoder = new NimbusJwtEncoder(new ImmutableSecret<>(leakedKey));
		JwtClaimsSet claims = JwtClaimsSet.builder().subject("1").claim("role", "ADMIN")
				.issuedAt(Instant.now()).build();
		String forged = attackerEncoder
				.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
				.getTokenValue();

		mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + forged))
				.andExpect(status().isUnauthorized());

		String payload = new String(java.util.Base64.getUrlDecoder().decode(registerAndLogin().bearer().split("\\.")[1]));
		long lifetime = JsonPath.<Number>read(payload, "$.exp").longValue() - JsonPath.<Number>read(payload, "$.iat").longValue();
		assertThat(lifetime).as("tokens now live 15 minutes").isEqualTo(900L);
	}

	/** 5. Passwords were stored as plain unsalted MD5: equal passwords gave equal hashes that crack fast. FIXED. */
	@Test
	void passwordHashing_isSaltedBcrypt() throws Exception {
		Account first = registerAndLogin();
		Account second = registerAndLogin();

		String firstHash = users.findByEmail(first.email()).orElseThrow().getPassword();
		String secondHash = users.findByEmail(second.email()).orElseThrow().getPassword();
		assertThat(firstHash).startsWith("$2").isNotEqualTo(DigestUtils.md5DigestAsHex(PASSWORD.getBytes()));
		assertThat(secondHash).as("same password, different salt").isNotEqualTo(firstHash);
	}

	/** 3 again: "id" must not be bindable either, or anyone could overwrite an existing account. */
	@Test
	void massAssignment_idInRegisterBodyCannotOverwriteAnAccount() throws Exception {
		Account victim = registerAndLogin();
		long victimId = users.findByEmail(victim.email()).orElseThrow().getId();
		mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
						.content("{\"id\": %d, \"email\": \"%s\", \"password\": \"%s\"}"
								.formatted(victimId, uniqueEmail(), PASSWORD)))
				.andExpect(status().isCreated());
		assertThat(users.findById(victimId).orElseThrow().getEmail()).isEqualTo(victim.email());
	}

	/** 4 again: a new hard-coded key would not pass, because tokens must verify with the configured one. */
	@Test
	void jwtSecret_tokensAreSignedWithTheConfiguredKey() throws Exception {
		byte[] configured = java.util.Base64.getDecoder()
				.decode("dGVzdC1vbmx5LXNlY3JldC1ub3QtdXNlZC1hbnl3aGVyZS0xMjM=");
		String token = registerAndLogin().bearer().substring("Bearer ".length());
		org.springframework.security.oauth2.jwt.NimbusJwtDecoder
				.withSecretKey(new SecretKeySpec(configured, "HmacSHA256")).build().decode(token);
	}

	/** 4 again: a default secret in application.yml would bring the flaw back. */
	@Test
	void jwtSecret_hasNoDefaultInApplicationYml() throws Exception {
		var yml = new org.springframework.boot.env.YamlPropertySourceLoader()
				.load("app", new org.springframework.core.io.ClassPathResource("application.yml")).get(0);
		assertThat(String.valueOf(yml.getProperty("app.jwt.secret"))).isEqualTo("${JWT_SECRET}");
	}
}
