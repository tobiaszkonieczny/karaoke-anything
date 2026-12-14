package com.karaokeanything.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.karaokeanything.backend.processing.SeparatorClient;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Full application against a real Postgres in a container. The separator is mocked,
 * and the background poller is off so tests drive the worker themselves.
 */
@SpringBootTest(properties = {
		"app.jwt.secret=integration-test-secret-integration-test",
		"app.processing.enabled=false",
})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTest {

	@Autowired
	protected MockMvc mvc;

	@Autowired
	protected JdbcTemplate jdbc;

	@MockitoBean
	protected SeparatorClient separator;

	@BeforeEach
	void cleanDatabase() {
		jdbc.execute("TRUNCATE users, tracks CASCADE");
	}

	/** Registers a user and returns an Authorization header value for them. */
	protected String bearer(String username) throws Exception {
		String body = mvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(json("username", username, "password", "secret-password")))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return "Bearer " + JsonPath.read(body, "$.token");
	}

	/** Builds a flat JSON object from key/value pairs; enough for these tests. */
	protected static String json(String... keyValues) {
		StringBuilder sb = new StringBuilder("{");
		for (int i = 0; i < keyValues.length; i += 2) {
			if (i > 0) sb.append(',');
			sb.append('"').append(keyValues[i]).append("\":\"")
					.append(keyValues[i + 1].replace("\\", "\\\\").replace("\"", "\\\""))
					.append('"');
		}
		return sb.append('}').toString();
	}
}
