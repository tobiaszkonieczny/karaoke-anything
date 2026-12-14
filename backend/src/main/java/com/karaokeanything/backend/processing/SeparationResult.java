package com.karaokeanything.backend.processing;

/**
 * The instrumental MP3 and the metadata the separator found. Metadata fields are null when unknown;
 * artist, track and uploader are only sent for YouTube sources.
 */
public record SeparationResult(
		byte[] mp3,
		String title,
		String artist,
		String track,
		String uploader,
		Integer durationSeconds) {
}
