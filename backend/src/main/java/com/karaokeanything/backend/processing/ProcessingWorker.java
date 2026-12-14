package com.karaokeanything.backend.processing;

import com.karaokeanything.backend.config.AppProperties;
import com.karaokeanything.backend.track.SourceType;
import com.karaokeanything.backend.track.Track;
import com.karaokeanything.backend.track.TrackAudio;
import com.karaokeanything.backend.track.TrackAudioRepository;
import com.karaokeanything.backend.track.TrackNames;
import com.karaokeanything.backend.track.TrackRepository;
import com.karaokeanything.backend.track.TrackSource;
import com.karaokeanything.backend.track.TrackSourceRepository;
import com.karaokeanything.backend.track.TrackStatus;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Takes queued tracks one at a time and sends them to the separator.
 * The slow HTTP call happens outside any transaction, so no DB connection or row lock
 * is held for the minutes it takes.
 */
@Component
public class ProcessingWorker {

	private static final Logger log = LoggerFactory.getLogger(ProcessingWorker.class);

	private final TrackRepository tracks;
	private final TrackSourceRepository sources;
	private final TrackAudioRepository audios;
	private final SeparatorClient separator;
	private final TransactionTemplate tx;
	private final AppProperties.Processing config;

	public ProcessingWorker(TrackRepository tracks, TrackSourceRepository sources, TrackAudioRepository audios,
			SeparatorClient separator, TransactionTemplate tx, AppProperties props) {
		this.tracks = tracks;
		this.sources = sources;
		this.audios = audios;
		this.separator = separator;
		this.tx = tx;
		this.config = props.processing();
	}

	private record Job(UUID trackId, SourceType type, String youtubeId, String filename, byte[] data,
			int attempts) {
	}

	/** A track left PROCESSING by a crash or restart would otherwise never finish. */
	@EventListener(ApplicationReadyEvent.class)
	public void requeueInterrupted() {
		Integer count = tx.execute(s -> tracks.changeStatus(TrackStatus.PROCESSING, TrackStatus.QUEUED));
		if (count != null && count > 0) {
			log.info("Re-queued {} track(s) interrupted by a restart", count);
		}
	}

	/** Processes due tracks until the queue is empty. Returns how many were handled. */
	public int processQueue() {
		int handled = 0;
		while (processNext()) {
			handled++;
		}
		return handled;
	}

	/** Processes one due track. Returns false when there was nothing to do. */
	public boolean processNext() {
		Job job = tx.execute(s -> claimNext());
		if (job == null) {
			return false;
		}
		log.info("Processing track {} (attempt {})", job.trackId(), job.attempts());
		try {
			SeparationResult result = job.type() == SourceType.YOUTUBE
					? separator.separateYoutube(job.youtubeId())
					: separator.separateUpload(job.filename(), job.data());
			tx.executeWithoutResult(s -> complete(job, result));
			log.info("Track {} is ready", job.trackId());
		} catch (SeparationException e) {
			log.warn("Track {} failed: {}", job.trackId(), e.getMessage());
			tx.executeWithoutResult(s -> fail(job, e.getMessage(), e.isRetryable()));
		} catch (RuntimeException e) {
			log.error("Unexpected error while processing track {}", job.trackId(), e);
			tx.executeWithoutResult(s -> fail(job, "Unexpected error while processing", false));
		}
		return true;
	}

	private Job claimNext() {
		while (true) {
			Track track = tracks.lockNextQueued().orElse(null);
			if (track == null) {
				return null;
			}
			track.startProcessing();
			if (track.getSourceType() == SourceType.YOUTUBE) {
				return new Job(track.getId(), SourceType.YOUTUBE, track.getYoutubeId(), null, null,
						track.getAttempts());
			}
			TrackSource source = sources.findById(track.getId()).orElse(null);
			if (source != null) {
				return new Job(track.getId(), SourceType.UPLOAD, null, source.getFilename(), source.getData(),
						track.getAttempts());
			}
			// Cannot be processed without its file; skip it and look at the next one
			track.markFailed("The uploaded file is missing, please upload it again");
		}
	}

	private void complete(Job job, SeparationResult result) {
		Track track = tracks.findById(job.trackId()).orElseThrow();
		if (job.type() == SourceType.YOUTUBE) {
			TrackNames.Name name = TrackNames.fromYoutube(
					result.title(), result.artist(), result.track(), result.uploader());
			track.markReady(name.artist(), name.title(), result.durationSeconds());
		} else {
			// Artist and title were already guessed from the file name on upload
			track.markReady(null, null, result.durationSeconds());
		}
		audios.save(new TrackAudio(track.getId(), "audio/mpeg", result.mp3()));
		sources.deleteById(track.getId());
	}

	private void fail(Job job, String message, boolean retryable) {
		Track track = tracks.findById(job.trackId()).orElseThrow();
		if (retryable && job.attempts() < config.maxAttempts()) {
			// Wait longer after each failed attempt
			Instant notBefore = Instant.now().plus(config.retryDelay().multipliedBy(job.attempts()));
			track.retryAt(notBefore, message);
		} else {
			track.markFailed(message);
		}
	}
}
