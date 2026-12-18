package dev.osama.auditdemo.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Base64;

import org.junit.jupiter.api.Test;

class JwtSecretKeyTests {

	private final SecurityConfig config = new SecurityConfig();

	@Test
	void refusesASecretShorterThan32Bytes() {
		String tooShort = Base64.getEncoder().encodeToString("short-secret".getBytes());

		assertThatThrownBy(() -> config.jwtSecretKey(new JwtProperties(tooShort, Duration.ofMinutes(15))))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("at least 32 bytes");
	}

	@Test
	void acceptsA32ByteSecret() {
		String ok = Base64.getEncoder().encodeToString(new byte[32]);

		assertThat(config.jwtSecretKey(new JwtProperties(ok, Duration.ofMinutes(15))).getEncoded()).hasSize(32);
	}
}
