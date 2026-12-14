package com.karaokeanything.backend.track;

import com.karaokeanything.backend.common.ApiException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Extracts the video ID from common YouTube link forms. Mirrors youtube_video_id()
 * in separator/app.py, so a link accepted here is also accepted by the separator.
 */
public final class YoutubeIds {

	private static final Set<String> HOSTS = Set.of(
			"youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be");

	private static final Set<String> PATH_PREFIXES = Set.of("shorts", "live", "embed");

	private static final Pattern VIDEO_ID = Pattern.compile("[A-Za-z0-9_-]{11}");

	private YoutubeIds() {
	}

	public static String extract(String url) {
		URI uri;
		try {
			uri = new URI(url.trim());
		} catch (URISyntaxException e) {
			throw ApiException.badRequest("Only YouTube links are supported");
		}
		String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
		if (!HOSTS.contains(host)) {
			throw ApiException.badRequest("Only YouTube links are supported");
		}

		String path = uri.getPath() == null ? "" : uri.getPath();
		String[] parts = stripSlashes(path).split("/");
		String candidate;
		if (host.equals("youtu.be")) {
			candidate = parts[0];
		} else if (PATH_PREFIXES.contains(parts[0]) && parts.length > 1) {
			candidate = parts[1];
		} else {
			candidate = queryParam(uri.getRawQuery(), "v");
		}

		if (candidate == null || !VIDEO_ID.matcher(candidate).matches()) {
			throw ApiException.badRequest("Could not find a video ID in the link");
		}
		return candidate;
	}

	private static String stripSlashes(String path) {
		int start = 0;
		int end = path.length();
		while (start < end && path.charAt(start) == '/') start++;
		while (end > start && path.charAt(end - 1) == '/') end--;
		return path.substring(start, end);
	}

	/** First value of the parameter, like parse_qs(...)[name][0] in Python. */
	private static String queryParam(String rawQuery, String name) {
		if (rawQuery == null) return null;
		for (String pair : rawQuery.split("&")) {
			int eq = pair.indexOf('=');
			if (eq < 0) continue;
			String key = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8);
			if (key.equals(name)) {
				return URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
			}
		}
		return null;
	}
}
