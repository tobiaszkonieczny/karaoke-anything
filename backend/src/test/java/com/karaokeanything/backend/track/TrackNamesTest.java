package com.karaokeanything.backend.track;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TrackNamesTest {

	@Test
	void prefersYoutubeMusicMetadata() {
		assertThat(TrackNames.fromYoutube("whatever", "Queen", "Bohemian Rhapsody", "QueenVEVO"))
				.isEqualTo(new TrackNames.Name("Queen", "Bohemian Rhapsody"));
	}

	@Test
	void splitsArtistAndTitleAndDropsNoise() {
		assertThat(TrackNames.fromYoutube("Queen - Bohemian Rhapsody (Official Video Remastered)", null, null, null))
				.isEqualTo(new TrackNames.Name("Queen", "Bohemian Rhapsody"));
		assertThat(TrackNames.fromYoutube("Dawid Podsiadło – Małomiasteczkowy [Lyrics]", null, null, null))
				.isEqualTo(new TrackNames.Name("Dawid Podsiadło", "Małomiasteczkowy"));
	}

	@Test
	void keepsFeaturingInTitle() {
		assertThat(TrackNames.fromYoutube("Artist - Song (feat. Someone) [Official Audio]", null, null, null))
				.isEqualTo(new TrackNames.Name("Artist", "Song (feat. Someone)"));
	}

	@Test
	void fallsBackToChannelName() {
		assertThat(TrackNames.fromYoutube("Bohemian Rhapsody", null, null, "Queen - Topic"))
				.isEqualTo(new TrackNames.Name("Queen", "Bohemian Rhapsody"));
		assertThat(TrackNames.fromYoutube("Bohemian Rhapsody (Official Video)", null, null, "QueenVEVO"))
				.isEqualTo(new TrackNames.Name("Queen", "Bohemian Rhapsody"));
	}

	@Test
	void parsesFileNames() {
		assertThat(TrackNames.fromFilename("Queen - Bohemian Rhapsody.mp3"))
				.isEqualTo(new TrackNames.Name("Queen", "Bohemian Rhapsody"));
		assertThat(TrackNames.fromFilename("track01.flac"))
				.isEqualTo(new TrackNames.Name(null, "track01"));
	}
}
