export type SourceMode = "file" | "youtube";

export type TrackStatus = "QUEUED" | "PROCESSING" | "READY" | "FAILED";

export interface Track {
  id: string;
  sourceType: "YOUTUBE" | "UPLOAD";
  youtubeId: string | null;
  originalFilename: string | null;
  title: string | null;
  artist: string | null;
  durationSeconds: number | null;
  status: TrackStatus;
  error: string | null;
  // 1-based position among queued tracks, only set while QUEUED
  queuePosition: number | null;
  createdAt: string;
}

export interface User {
  id: number;
  username: string;
}

export interface AuthResponse {
  token: string;
  user: User;
}

export interface SeparationResult {
  url: string;
  filename: string;
}
