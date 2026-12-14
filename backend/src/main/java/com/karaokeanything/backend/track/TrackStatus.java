package com.karaokeanything.backend.track;

/** Lifecycle of a track in the processing queue. */
public enum TrackStatus {
	QUEUED,
	PROCESSING,
	READY,
	FAILED
}
