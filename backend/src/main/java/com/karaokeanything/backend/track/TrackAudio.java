package com.karaokeanything.backend.track;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** The finished instrumental of a track. */
@Entity
@Table(name = "track_audio")
public class TrackAudio {

	@Id
	@Column(name = "track_id")
	private UUID trackId;

	@Column(name = "content_type", nullable = false)
	private String contentType;

	@Column(name = "size_bytes", nullable = false)
	private long sizeBytes;

	// A plain byte[] maps to bytea. Do not add @Lob: on PostgreSQL Hibernate would map it to an oid large object.
	@Column(nullable = false)
	private byte[] data;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	protected TrackAudio() {
	}

	public TrackAudio(UUID trackId, String contentType, byte[] data) {
		this.trackId = trackId;
		this.contentType = contentType;
		this.sizeBytes = data.length;
		this.data = data;
		this.createdAt = Instant.now();
	}

	public String getContentType() {
		return contentType;
	}

	public long getSizeBytes() {
		return sizeBytes;
	}

	public byte[] getData() {
		return data;
	}
}
