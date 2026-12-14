package com.karaokeanything.backend.processing;

import com.karaokeanything.backend.config.AppProperties;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/** HTTP client for the Python separator service (separator/app.py). */
@Component
public class SeparatorClient {

	private final RestClient rest;

	public SeparatorClient(AppProperties props) {
		JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
		factory.setReadTimeout(props.separator().readTimeout());
		this.rest = RestClient.builder()
				.baseUrl(props.separator().url().toString())
				.requestFactory(factory)
				.build();
	}

	public SeparationResult separateYoutube(String videoId) {
		return call(() -> rest.post()
				.uri("/separate/instrumental/youtube")
				.contentType(MediaType.APPLICATION_JSON)
				.body(Map.of("url", "https://www.youtube.com/watch?v=" + videoId))
				.retrieve()
				.toEntity(byte[].class));
	}

	public SeparationResult separateUpload(String filename, byte[] data) {
		MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
		parts.add("file", new ByteArrayResource(data) {
			@Override
			public String getFilename() {
				return filename;
			}
		});
		return call(() -> rest.post()
				.uri("/separate/instrumental")
				.contentType(MediaType.MULTIPART_FORM_DATA)
				.body(parts)
				.retrieve()
				.toEntity(byte[].class));
	}

	private interface Request {
		ResponseEntity<byte[]> send();
	}

	private SeparationResult call(Request request) {
		ResponseEntity<byte[]> res;
		try {
			res = request.send();
		} catch (RestClientResponseException e) {
			// 4xx means the separator rejected this input, trying again will not help
			throw new SeparationException(detail(e), e.getStatusCode().is5xxServerError());
		} catch (ResourceAccessException e) {
			throw new SeparationException("The separator service is unavailable", true);
		}
		byte[] body = res.getBody();
		if (body == null || body.length == 0) {
			throw new SeparationException("The separator returned an empty file", true);
		}
		HttpHeaders h = res.getHeaders();
		return new SeparationResult(
				body,
				header(h, "X-Track-Title"),
				header(h, "X-Track-Artist"),
				header(h, "X-Track-Name"),
				header(h, "X-Track-Uploader"),
				durationHeader(h));
	}

	// FastAPI errors look like {"detail": "..."} or {"detail": [{"msg": "..."}]}
	private static String detail(RestClientResponseException e) {
		try {
			Map<?, ?> body = e.getResponseBodyAs(Map.class);
			Object detail = body == null ? null : body.get("detail");
			if (detail instanceof String s && !s.isBlank()) return s;
			if (detail instanceof List<?> list && !list.isEmpty()) {
				return list.stream()
						.map(d -> d instanceof Map<?, ?> m ? String.valueOf(m.get("msg")) : String.valueOf(d))
						.collect(Collectors.joining(", "));
			}
		} catch (RuntimeException ignored) {
			// not JSON, fall back to the status below
		}
		return "The separator responded with " + e.getStatusCode().value();
	}

	// The separator percent-encodes these headers because HTTP headers cannot carry arbitrary Unicode
	private static String header(HttpHeaders headers, String name) {
		String value = headers.getFirst(name);
		if (value == null || value.isBlank()) return null;
		String decoded = URLDecoder.decode(value, StandardCharsets.UTF_8).strip();
		return decoded.isEmpty() ? null : decoded;
	}

	private static Integer durationHeader(HttpHeaders headers) {
		String value = header(headers, "X-Track-Duration");
		if (value == null) return null;
		try {
			return (int) Math.round(Double.parseDouble(value));
		} catch (NumberFormatException e) {
			return null;
		}
	}
}
