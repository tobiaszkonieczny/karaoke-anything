package com.karaokeanything.backend.track;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.karaokeanything.backend.IntegrationTest;
import com.karaokeanything.backend.processing.ProcessingWorker;
import com.karaokeanything.backend.processing.SeparationException;
import com.karaokeanything.backend.processing.SeparationResult;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

class TrackIntegrationTest extends IntegrationTest {

	private static final byte[] MP3 = "fake-mp3-bytes".getBytes(StandardCharsets.UTF_8);

	@Autowired
	private ProcessingWorker worker;

	private String auth;

	@BeforeEach
	void login() throws Exception {
		auth = bearer("alice");
	}

	private String submitYoutube(String url) throws Exception {
		String body = mvc.perform(post("/api/tracks/youtube")
						.header(HttpHeaders.AUTHORIZATION, auth)
						.contentType(MediaType.APPLICATION_JSON)
						.content(json("url", url)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.id");
	}

	private String trackStatus(String id) throws Exception {
		String body = mvc.perform(get("/api/tracks/" + id).header(HttpHeaders.AUTHORIZATION, auth))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.status");
	}

	@Test
	void youtubeTrackIsQueuedProcessedAndServed() throws Exception {
		when(separator.separateYoutube("dQw4w9WgXcQ")).thenReturn(new SeparationResult(
				MP3, "Rick Astley - Never Gonna Give You Up (Official Video)", null, null, "Rick Astley", 213));

		String id = submitYoutube("https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=RD123");
		mvc.perform(get("/api/tracks/" + id).header(HttpHeaders.AUTHORIZATION, auth))
				.andExpect(jsonPath("$.status").value("QUEUED"))
				.andExpect(jsonPath("$.queuePosition").value(1));

		assertThat(worker.processQueue()).isEqualTo(1);

		mvc.perform(get("/api/tracks/" + id).header(HttpHeaders.AUTHORIZATION, auth))
				.andExpect(jsonPath("$.status").value("READY"))
				.andExpect(jsonPath("$.artist").value("Rick Astley"))
				.andExpect(jsonPath("$.title").value("Never Gonna Give You Up"))
				.andExpect(jsonPath("$.durationSeconds").value(213))
				.andExpect(jsonPath("$.queuePosition").doesNotExist());
		mvc.perform(get("/api/tracks/" + id + "/audio").header(HttpHeaders.AUTHORIZATION, auth))
				.andExpect(status().isOk())
				.andExpect(content().contentType("audio/mpeg"))
				.andExpect(content().bytes(MP3));
	}

	@Test
	void audioSupportsRangeRequestsForSeeking() throws Exception {
		when(separator.separateYoutube(anyString()))
				.thenReturn(new SeparationResult(MP3, "Song", null, null, null, 10));
		String id = submitYoutube("https://youtu.be/dQw4w9WgXcQ");
		worker.processQueue();

		mvc.perform(get("/api/tracks/" + id + "/audio")
						.header(HttpHeaders.AUTHORIZATION, auth)
						.header(HttpHeaders.RANGE, "bytes=0-3"))
				.andExpect(status().isPartialContent())
				.andExpect(content().bytes("fake".getBytes(StandardCharsets.UTF_8)));
	}

	@Test
	void sameVideoIsProcessedOnlyOnceWhateverTheLinkForm() throws Exception {
		when(separator.separateYoutube("dQw4w9WgXcQ"))
				.thenReturn(new SeparationResult(MP3, "Song", null, null, null, 10));

		String first = submitYoutube("https://www.youtube.com/watch?v=dQw4w9WgXcQ");
		String second = submitYoutube("https://youtu.be/dQw4w9WgXcQ?si=abc");
		assertThat(second).isEqualTo(first);

		worker.processQueue();
		String afterReady = submitYoutube("https://music.youtube.com/watch?v=dQw4w9WgXcQ");
		assertThat(afterReady).isEqualTo(first);
		assertThat(trackStatus(afterReady)).isEqualTo("READY");

		assertThat(worker.processQueue()).isZero();
		verify(separator, times(1)).separateYoutube("dQw4w9WgXcQ");
	}

	@Test
	void rejectedInputFailsAndCanBeSubmittedAgain() throws Exception {
		when(separator.separateYoutube(anyString()))
				.thenThrow(new SeparationException("Video is too long (max 20 minutes)", false));

		String id = submitYoutube("https://www.youtube.com/watch?v=dQw4w9WgXcQ");
		worker.processQueue();
		mvc.perform(get("/api/tracks/" + id).header(HttpHeaders.AUTHORIZATION, auth))
				.andExpect(jsonPath("$.status").value("FAILED"))
				.andExpect(jsonPath("$.error").value("Video is too long (max 20 minutes)"));

		assertThat(submitYoutube("https://www.youtube.com/watch?v=dQw4w9WgXcQ")).isEqualTo(id);
		assertThat(trackStatus(id)).isEqualTo("QUEUED");
	}

	@Test
	void temporaryFailureIsRetriedLater() throws Exception {
		when(separator.separateYoutube(anyString()))
				.thenThrow(new SeparationException("The separator service is unavailable", true));

		String id = submitYoutube("https://www.youtube.com/watch?v=dQw4w9WgXcQ");
		assertThat(worker.processQueue()).isEqualTo(1);

		// Back in the queue, but with a delay, so it is not picked up again right away
		assertThat(trackStatus(id)).isEqualTo("QUEUED");
		assertThat(worker.processQueue()).isZero();
	}

	@Test
	void givesUpAfterMaxAttempts() throws Exception {
		when(separator.separateYoutube(anyString()))
				.thenThrow(new SeparationException("The separator service is unavailable", true));
		String id = submitYoutube("https://www.youtube.com/watch?v=dQw4w9WgXcQ");

		for (int i = 0; i < 3; i++) {
			// Skip the back-off delay
			jdbc.update("UPDATE tracks SET queued_at = now() - interval '1 minute'");
			worker.processQueue();
		}

		assertThat(trackStatus(id)).isEqualTo("FAILED");
		verify(separator, times(3)).separateYoutube(anyString());
	}

	@Test
	void uploadedFileIsDeduplicatedByContent() throws Exception {
		when(separator.separateUpload(eq("Queen - Bohemian Rhapsody.mp3"), any()))
				.thenReturn(new SeparationResult(MP3, null, null, null, null, 355));
		byte[] song = "same-audio-content".getBytes(StandardCharsets.UTF_8);

		String first = upload(new MockMultipartFile("file", "Queen - Bohemian Rhapsody.mp3", "audio/mpeg", song));
		String second = upload(new MockMultipartFile("file", "renamed.mp3", "audio/mpeg", song));
		assertThat(second).isEqualTo(first);

		mvc.perform(get("/api/tracks/" + first).header(HttpHeaders.AUTHORIZATION, auth))
				.andExpect(jsonPath("$.artist").value("Queen"))
				.andExpect(jsonPath("$.title").value("Bohemian Rhapsody"));

		worker.processQueue();
		assertThat(trackStatus(first)).isEqualTo("READY");
		verify(separator).separateUpload(eq("Queen - Bohemian Rhapsody.mp3"), eq(song));
		// The original upload is not kept once the instrumental exists
		assertThat(jdbc.queryForObject("SELECT count(*) FROM track_source", Integer.class)).isZero();
	}

	private String upload(MockMultipartFile file) throws Exception {
		String body = mvc.perform(multipart("/api/tracks/upload").file(file).header(HttpHeaders.AUTHORIZATION, auth))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.id");
	}

	@Test
	void queuePositionsFollowSubmissionOrder() throws Exception {
		submitYoutube("https://www.youtube.com/watch?v=aaaaaaaaaaa");
		submitYoutube("https://www.youtube.com/watch?v=bbbbbbbbbbb");

		mvc.perform(get("/api/tracks").header(HttpHeaders.AUTHORIZATION, auth))
				.andExpect(jsonPath("$[0].youtubeId").value("bbbbbbbbbbb"))
				.andExpect(jsonPath("$[0].queuePosition").value(2))
				.andExpect(jsonPath("$[1].queuePosition").value(1));
	}

	@Test
	void trackInterruptedByRestartIsQueuedAgain() throws Exception {
		String id = submitYoutube("https://www.youtube.com/watch?v=dQw4w9WgXcQ");
		jdbc.update("UPDATE tracks SET status = 'PROCESSING'");

		worker.requeueInterrupted();

		assertThat(trackStatus(id)).isEqualTo("QUEUED");
	}

	@Test
	void invalidLinkIsRejectedWithoutQueueing() throws Exception {
		mvc.perform(post("/api/tracks/youtube")
						.header(HttpHeaders.AUTHORIZATION, auth)
						.contentType(MediaType.APPLICATION_JSON)
						.content(json("url", "https://vimeo.com/123")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value("Only YouTube links are supported"));

		assertThat(jdbc.queryForObject("SELECT count(*) FROM tracks", Integer.class)).isZero();
		verify(separator, never()).separateYoutube(anyString());
	}

	@Test
	void audioOfUnfinishedTrackIsAConflict() throws Exception {
		String id = submitYoutube("https://www.youtube.com/watch?v=dQw4w9WgXcQ");

		mvc.perform(get("/api/tracks/" + id + "/audio").header(HttpHeaders.AUTHORIZATION, auth))
				.andExpect(status().isConflict());
	}
}
