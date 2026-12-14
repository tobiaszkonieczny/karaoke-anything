package com.karaokeanything.backend.track;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.karaokeanything.backend.common.ApiException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class YoutubeIdsTest {

	@ParameterizedTest
	@ValueSource(strings = {
			"https://www.youtube.com/watch?v=dQw4w9WgXcQ",
			"https://youtube.com/watch?feature=share&v=dQw4w9WgXcQ",
			"https://m.youtube.com/watch?v=dQw4w9WgXcQ&t=42",
			"https://music.youtube.com/watch?v=dQw4w9WgXcQ&list=RDAMVM",
			"https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=RD&start_radio=1",
			"https://youtu.be/dQw4w9WgXcQ",
			"https://youtu.be/dQw4w9WgXcQ?si=abc",
			"https://www.youtube.com/shorts/dQw4w9WgXcQ",
			"https://www.youtube.com/live/dQw4w9WgXcQ?feature=share",
			"https://www.youtube.com/embed/dQw4w9WgXcQ",
			"  https://WWW.YOUTUBE.COM/watch?v=dQw4w9WgXcQ  ",
	})
	void extractsVideoId(String url) {
		assertThat(YoutubeIds.extract(url)).isEqualTo("dQw4w9WgXcQ");
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"https://vimeo.com/123",
			"https://youtube.com.evil.example/watch?v=dQw4w9WgXcQ",
			"youtube.com/watch?v=dQw4w9WgXcQ",
			"not a url",
	})
	void rejectsOtherSites(String url) {
		assertThatThrownBy(() -> YoutubeIds.extract(url))
				.isInstanceOf(ApiException.class)
				.hasMessageContaining("Only YouTube links are supported");
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"https://www.youtube.com/watch?v=short",
			"https://www.youtube.com/playlist?list=PL123",
			"https://youtu.be/",
	})
	void rejectsLinksWithoutVideoId(String url) {
		assertThatThrownBy(() -> YoutubeIds.extract(url))
				.isInstanceOf(ApiException.class)
				.hasMessageContaining("Could not find a video ID");
	}
}
