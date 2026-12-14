package com.karaokeanything.backend;

import java.util.stream.Stream;
import org.springframework.boot.SpringApplication;

/**
 * Runs the app against a throwaway Postgres container: ./gradlew bootTestRun
 * Expects the separator on localhost:8000 (docker compose up separator).
 */
public class TestBackendApplication {

	public static void main(String[] args) {
		String[] withDevSecret = Stream.concat(
				Stream.of("--app.jwt.secret=local-dev-secret-not-for-production"),
				Stream.of(args)).toArray(String[]::new);
		SpringApplication.from(BackendApplication::main).with(TestcontainersConfiguration.class).run(withDevSecret);
	}

}
