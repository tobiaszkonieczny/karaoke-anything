package com.karaokeanything.backend.track;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** An uploaded file waiting to be processed. */
@Entity
@Table(name = "track_source")
public class TrackSource {

	@Id
	@Column(name = "track_id")
	private UUID trackId;

	@Column(nullable = false)
	private String filename;

	// A plain byte[] maps to bytea. Do not add @Lob: on PostgreSQL Hibernate would map it to an oid large object.
	@Column(nullable = false)
	private byte[] data;

	protected TrackSource() {
	}

	public TrackSource(UUID trackId, String filename, byte[] data) {
		this.trackId = trackId;
		this.filename = filename;
		this.data = data;
	}

	public String getFilename() {
		return filename;
	}

	public byte[] getData() {
		return data;
	}
}
