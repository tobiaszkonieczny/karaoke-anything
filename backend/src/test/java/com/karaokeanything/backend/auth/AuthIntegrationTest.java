package com.karaokeanything.backend.auth;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.karaokeanything.backend.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class AuthIntegrationTest extends IntegrationTest {

	@Test
	void registeredUserCanCallProtectedEndpoints() throws Exception {
		String auth = bearer("alice");

		mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, auth))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("alice"));
	}

	@Test
	void loginReturnsTokenForCorrectPassword() throws Exception {
		bearer("alice");

		mvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(json("username", "ALICE", "password", "secret-password")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.token").isNotEmpty())
				.andExpect(jsonPath("$.user.username").value("alice"));
	}

	@Test
	void loginRejectsWrongPasswordAndUnknownUserTheSameWay() throws Exception {
		bearer("alice");

		mvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(json("username", "alice", "password", "wrong-password")))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.detail").value("Wrong username or password"));
		mvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(json("username", "nobody", "password", "secret-password")))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.detail").value("Wrong username or password"));
	}

	@Test
	void usernameIsUniqueIgnoringCase() throws Exception {
		bearer("alice");

		mvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(json("username", "Alice", "password", "another-password")))
				.andExpect(status().isConflict());
	}

	@Test
	void registrationValidatesInput() throws Exception {
		mvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(json("username", "bob", "password", "short")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail", containsString("password")));
	}

	@Test
	void protectedEndpointsNeedAValidToken() throws Exception {
		mvc.perform(get("/api/tracks")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/tracks").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
				.andExpect(status().isUnauthorized());
	}
}
