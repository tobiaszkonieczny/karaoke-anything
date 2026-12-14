package com.karaokeanything.backend.track;

import java.time.Instant;
import java.util.UUID;

/**
 * @param queuePosition 1-based position among queued tracks, null unless status is QUEUED
 */
public record TrackResponse(
		UUID id,
		SourceType sourceType,
		String youtubeId,
		String originalFilename,
		String title,
		String artist,
		Integer durationSeconds,
		TrackStatus status,
		String error,
		Integer queuePosition,
		Instant createdAt) {

	static TrackResponse of(Track t, Integer queuePosition) {
		return new TrackResponse(t.getId(), t.getSourceType(), t.getYoutubeId(), t.getOriginalFilename(),
				t.getTitle(), t.getArtist(), t.getDurationSeconds(), t.getStatus(), t.getError(),
				queuePosition, t.getCreatedAt());
	}
}
