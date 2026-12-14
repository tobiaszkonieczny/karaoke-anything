package com.karaokeanything.backend.track;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Best-effort artist/title detection from YouTube metadata or a file name.
 * Lyrics lookup later depends on these, and the user will be able to correct them.
 */
public final class TrackNames {

	public record Name(String artist, String title) {
	}

	// Bracketed parts that are not part of the song title, e.g. "(Official Video)", "[Lyrics]", "(HD)"
	private static final Pattern NOISE = Pattern.compile(
			"\\s*[(\\[][^)\\]]*\\b(official|video|audio|lyrics?|visuali[sz]er|hd|hq|4k|mv)\\b[^)\\]]*[)\\]]",
			Pattern.CASE_INSENSITIVE);

	// "Artist - Title", also with an en dash or em dash as YouTube titles often use
	private static final Pattern SEPARATOR = Pattern.compile("\\s+[-\u2013\u2014]\\s+");

	private TrackNames() {
	}

	/**
	 * @param title    video title
	 * @param artist   artist from YouTube Music metadata, often missing
	 * @param track    song name from YouTube Music metadata, often missing
	 * @param uploader channel name, used as the artist when nothing better is known
	 */
	public static Name fromYoutube(String title, String artist, String track, String uploader) {
		if (!isBlank(artist) && !isBlank(track)) {
			return new Name(artist.strip(), track.strip());
		}
		Name split = splitArtistTitle(title);
		if (split != null) {
			return split;
		}
		String fallbackArtist = !isBlank(artist) ? artist.strip() : channelAsArtist(uploader);
		String cleanTitle = isBlank(track) ? clean(title) : track.strip();
		return new Name(fallbackArtist, cleanTitle);
	}

	public static Name fromFilename(String filename) {
		String base = filename == null ? "" : filename.replaceFirst("\\.[^.]+$", "");
		Name split = splitArtistTitle(base);
		return split != null ? split : new Name(null, clean(base));
	}

	private static Name splitArtistTitle(String text) {
		String cleaned = clean(text);
		if (cleaned == null) return null;
		String[] parts = SEPARATOR.split(cleaned, 2);
		if (parts.length < 2 || parts[0].isBlank() || parts[1].isBlank()) return null;
		return new Name(parts[0].strip(), parts[1].strip());
	}

	private static String clean(String text) {
		if (isBlank(text)) return null;
		String cleaned = NOISE.matcher(text).replaceAll("").strip();
		return cleaned.isEmpty() ? text.strip() : cleaned;
	}

	// YouTube Music auto-generated channels are named "Artist - Topic"
	private static String channelAsArtist(String uploader) {
		if (isBlank(uploader)) return null;
		String name = uploader.strip().replaceFirst("\\s+-\\s+Topic$", "");
		if (name.toUpperCase(Locale.ROOT).endsWith("VEVO") && name.length() > 4) {
			name = name.substring(0, name.length() - 4);
		}
		return name.strip();
	}

	private static boolean isBlank(String s) {
		return s == null || s.isBlank();
	}
}
