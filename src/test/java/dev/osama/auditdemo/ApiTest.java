package dev.osama.auditdemo;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** Boots the whole app (in-memory H2) and gives each test small helpers to act as a user. */
@SpringBootTest
@AutoConfigureMockMvc
// A throwaway signing key that exists only for the tests.
@TestPropertySource(properties = "app.jwt.secret=dGVzdC1vbmx5LXNlY3JldC1ub3QtdXNlZC1hbnl3aGVyZS0xMjM=")
abstract class ApiTest {

	protected static final String PASSWORD = "correct-horse-battery";

	@Autowired
	protected MockMvc mockMvc;

	protected static String uniqueEmail() {
		return "user-" + UUID.randomUUID() + "@example.com";
	}

	/** A registered user: the email, and a ready-to-use Authorization header value. */
	record Account(String email, String bearer) {
	}

	protected Account registerAndLogin() throws Exception {
		return registerAndLogin("{\"email\": \"%s\", \"password\": \"%s\"}");
	}

	/** The template takes the email and password, in that order. */
	protected Account registerAndLogin(String registerJsonTemplate) throws Exception {
		String email = uniqueEmail();
		mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
				.content(registerJsonTemplate.formatted(email, PASSWORD)))
				.andExpect(status().isCreated());
		String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, PASSWORD)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return new Account(email, "Bearer " + JsonPath.<String>read(body, "$.accessToken"));
	}

	protected long createOrder(Account owner, String item, String note) throws Exception {
		String body = mockMvc.perform(post("/api/orders").header("Authorization", owner.bearer())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"item\": \"%s\", \"amount\": 4200, \"note\": \"%s\"}".formatted(item, note)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.<Number>read(body, "$.id").longValue();
	}
}
