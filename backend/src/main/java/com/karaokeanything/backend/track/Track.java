package com.karaokeanything.backend.track;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tracks")
public class Track {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Enumerated(EnumType.STRING)
	@Column(name = "source_type", nullable = false)
	private SourceType sourceType;

	/** "yt:VIDEO_ID" or "sha256:HEX", unique, so each song is processed only once. */
	@Column(name = "source_key", nullable = false, unique = true)
	private String sourceKey;

	@Column(name = "youtube_id")
	private String youtubeId;

	@Column(name = "original_filename")
	private String originalFilename;

	private String title;

	private String artist;

	@Column(name = "duration_seconds")
	private Integer durationSeconds;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private TrackStatus status;

	private String error;

	@Column(nullable = false)
	private int attempts;

	@Column(name = "queued_at", nullable = false)
	private Instant queuedAt;

	@Column(name = "created_by")
	private Long createdBy;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected Track() {
	}

	private Track(SourceType sourceType, String sourceKey, Long createdBy) {
		Instant now = Instant.now();
		this.sourceType = sourceType;
		this.sourceKey = sourceKey;
		this.createdBy = createdBy;
		this.status = TrackStatus.QUEUED;
		this.queuedAt = now;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public static Track youtube(String videoId, Long createdBy) {
		Track track = new Track(SourceType.YOUTUBE, youtubeKey(videoId), createdBy);
		track.youtubeId = videoId;
		return track;
	}

	public static Track upload(String sha256Hex, String filename, Long createdBy) {
		Track track = new Track(SourceType.UPLOAD, uploadKey(sha256Hex), createdBy);
		track.originalFilename = filename;
		TrackNames.Name name = TrackNames.fromFilename(filename);
		track.artist = name.artist();
		track.title = name.title();
		return track;
	}

	public static String youtubeKey(String videoId) {
		return "yt:" + videoId;
	}

	public static String uploadKey(String sha256Hex) {
		return "sha256:" + sha256Hex;
	}

	/** Puts a failed track back at the end of the queue with a fresh retry budget. */
	public void requeue() {
		status = TrackStatus.QUEUED;
		error = null;
		attempts = 0;
		queuedAt = Instant.now();
	}

	public void startProcessing() {
		status = TrackStatus.PROCESSING;
		attempts++;
	}

	public void markReady(String artist, String title, Integer durationSeconds) {
		status = TrackStatus.READY;
		error = null;
		if (artist != null) this.artist = artist;
		if (title != null) this.title = title;
		if (durationSeconds != null) this.durationSeconds = durationSeconds;
	}

	public void markFailed(String error) {
		status = TrackStatus.FAILED;
		this.error = error;
	}

	/** Back in the queue, but not picked up before the given time. */
	public void retryAt(Instant notBefore, String error) {
		status = TrackStatus.QUEUED;
		this.error = error;
		queuedAt = notBefore;
	}

	@PreUpdate
	void touch() {
		updatedAt = Instant.now();
	}

	public UUID getId() {
		return id;
	}

	public SourceType getSourceType() {
		return sourceType;
	}

	public String getSourceKey() {
		return sourceKey;
	}

	public String getYoutubeId() {
		return youtubeId;
	}

	public String getOriginalFilename() {
		return originalFilename;
	}

	public String getTitle() {
		return title;
	}

	public String getArtist() {
		return artist;
	}

	public Integer getDurationSeconds() {
		return durationSeconds;
	}

	public TrackStatus getStatus() {
		return status;
	}

	public String getError() {
		return error;
	}

	public int getAttempts() {
		return attempts;
	}

	public Instant getQueuedAt() {
		return queuedAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
