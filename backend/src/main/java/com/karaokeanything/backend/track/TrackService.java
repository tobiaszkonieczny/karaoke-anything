package com.karaokeanything.backend.track;

import com.karaokeanything.backend.common.ApiException;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

@Service
public class TrackService {

	private static final Limit LIST_LIMIT = Limit.of(100);

	private final TrackRepository tracks;
	private final TrackSourceRepository sources;
	private final TrackAudioRepository audios;
	private final TransactionTemplate tx;

	public TrackService(TrackRepository tracks, TrackSourceRepository sources, TrackAudioRepository audios,
			TransactionTemplate tx) {
		this.tracks = tracks;
		this.sources = sources;
		this.audios = audios;
		this.tx = tx;
	}

	public record AudioFile(byte[] data, String contentType, String filename) {
	}

	/** Queues a YouTube video, or returns the existing track if that video was already submitted. */
	public TrackResponse submitYoutube(String url, Long userId) {
		String videoId = YoutubeIds.extract(url);
		Track track = submit(Track.youtubeKey(videoId), () -> Track.youtube(videoId, userId), null);
		return withQueuePosition(track);
	}

	/** Queues an uploaded file, or returns the existing track if the same file was already submitted. */
	public TrackResponse submitUpload(MultipartFile file, Long userId) {
		byte[] data;
		try {
			data = file.getBytes();
		} catch (IOException e) {
			throw ApiException.badRequest("Could not read the uploaded file");
		}
		if (data.length == 0) {
			throw ApiException.badRequest("The audio file is empty");
		}
		String filename = safeFilename(file.getOriginalFilename());
		String hash = sha256(data);
		Track track = submit(Track.uploadKey(hash), () -> Track.upload(hash, filename, userId),
				new Upload(filename, data));
		return withQueuePosition(track);
	}

	private record Upload(String filename, byte[] data) {
	}

	private Track submit(String sourceKey, Supplier<Track> create, Upload upload) {
		try {
			return tx.execute(s -> findOrCreate(sourceKey, create, upload));
		} catch (DataIntegrityViolationException e) {
			// Somebody submitted the same song at the same moment and their insert won; use their track
			return tx.execute(s -> findOrCreate(sourceKey, create, upload));
		}
	}

	private Track findOrCreate(String sourceKey, Supplier<Track> create, Upload upload) {
		Track existing = tracks.findBySourceKey(sourceKey).orElse(null);
		if (existing != null) {
			// Cache hit. Only a failed track is worth another try.
			if (existing.getStatus() == TrackStatus.FAILED) {
				if (upload != null) {
					sources.save(new TrackSource(existing.getId(), upload.filename(), upload.data()));
				}
				existing.requeue();
			}
			return existing;
		}
		Track track = tracks.saveAndFlush(create.get());
		if (upload != null) {
			sources.save(new TrackSource(track.getId(), upload.filename(), upload.data()));
		}
		return track;
	}

	@Transactional(readOnly = true)
	public List<TrackResponse> list(String query) {
		List<Track> found = query == null || query.isBlank()
				? tracks.findAllByOrderByCreatedAtDesc(LIST_LIMIT)
				: tracks.search(query.strip(), LIST_LIMIT);
		Map<UUID, Integer> positions = queuePositions();
		return found.stream().map(t -> TrackResponse.of(t, positions.get(t.getId()))).toList();
	}

	@Transactional(readOnly = true)
	public TrackResponse get(UUID id) {
		return withQueuePosition(find(id));
	}

	@Transactional(readOnly = true)
	public AudioFile audio(UUID id) {
		Track track = find(id);
		if (track.getStatus() != TrackStatus.READY) {
			throw new ApiException(HttpStatus.CONFLICT, "The instrumental is not ready yet");
		}
		TrackAudio audio = audios.findById(id)
				.orElseThrow(() -> ApiException.notFound("The instrumental is missing"));
		return new AudioFile(audio.getData(), audio.getContentType(), downloadName(track));
	}

	private Track find(UUID id) {
		return tracks.findById(id).orElseThrow(() -> ApiException.notFound("Track not found"));
	}

	private TrackResponse withQueuePosition(Track track) {
		Integer position = track.getStatus() == TrackStatus.QUEUED ? queuePositions().get(track.getId()) : null;
		return TrackResponse.of(track, position);
	}

	private Map<UUID, Integer> queuePositions() {
		List<UUID> ids = tracks.findIdsByStatusInQueueOrder(TrackStatus.QUEUED);
		Map<UUID, Integer> positions = new HashMap<>();
		for (int i = 0; i < ids.size(); i++) {
			positions.put(ids.get(i), i + 1);
		}
		return positions;
	}

	private static String downloadName(Track track) {
		String name;
		if (track.getArtist() != null && track.getTitle() != null) {
			name = track.getArtist() + " - " + track.getTitle();
		} else if (track.getTitle() != null) {
			name = track.getTitle();
		} else {
			name = "track";
		}
		return name.replaceAll("[\\\\/:*?\"<>|]", "").strip() + " - instrumental.mp3";
	}

	private static String safeFilename(String original) {
		if (original == null || original.isBlank()) return "upload";
		// Browsers may send a full path; keep only the last segment
		String name = original.replaceAll("^.*[/\\\\]", "").strip();
		if (name.isEmpty()) return "upload";
		return name.length() > 255 ? name.substring(name.length() - 255) : name;
	}

	private static String sha256(byte[] data) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 is always available", e);
		}
	}
}
