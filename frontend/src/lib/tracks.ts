import type { Track } from "../types";

export function trackLabel(track: Track): string {
  if (track.artist && track.title) return `${track.artist} - ${track.title}`;
  if (track.title) return track.title;
  if (track.originalFilename) return track.originalFilename;
  if (track.youtubeId) return `YouTube video ${track.youtubeId}`;
  return "Unknown track";
}

export function downloadName(track: Track): string {
  const safe = trackLabel(track).replace(/[\\/:*?"<>|]/g, "").trim() || "track";
  return `${safe} - instrumental.mp3`;
}

export function isPending(track: Track): boolean {
  return track.status === "QUEUED" || track.status === "PROCESSING";
}
