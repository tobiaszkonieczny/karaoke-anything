package com.karaokeanything.backend.track;

import com.karaokeanything.backend.auth.AuthService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/tracks")
public class TrackController {

	private final TrackService trackService;
	private final AuthService authService;

	public TrackController(TrackService trackService, AuthService authService) {
		this.trackService = trackService;
		this.authService = authService;
	}

	public record YoutubeRequest(@NotBlank String url) {
	}

	@PostMapping("/youtube")
	public TrackResponse submitYoutube(@Valid @RequestBody YoutubeRequest req, @AuthenticationPrincipal Jwt jwt) {
		return trackService.submitYoutube(req.url(), authService.currentUser(jwt).getId());
	}

	@PostMapping(path = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public TrackResponse submitUpload(@RequestPart("file") MultipartFile file, @AuthenticationPrincipal Jwt jwt) {
		return trackService.submitUpload(file, authService.currentUser(jwt).getId());
	}

	/** Newest tracks first, including the ones still in the processing queue. */
	@GetMapping
	public List<TrackResponse> list(@RequestParam(required = false) String q) {
		return trackService.list(q);
	}

	@GetMapping("/{id}")
	public TrackResponse get(@PathVariable UUID id) {
		return trackService.get(id);
	}

	/** Returning a Resource lets Spring answer Range requests (seeking in the player) on its own. */
	@GetMapping("/{id}/audio")
	public ResponseEntity<Resource> audio(@PathVariable UUID id) {
		TrackService.AudioFile audio = trackService.audio(id);
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(audio.contentType()))
				.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
						.filename(audio.filename(), StandardCharsets.UTF_8)
						.build()
						.toString())
				.body(new ByteArrayResource(audio.data()));
	}
}
