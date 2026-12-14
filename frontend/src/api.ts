import type { AuthResponse, Track, User } from "./types";

const TOKEN_KEY = "karaoke.token";

// Fired when the server rejects the stored token, so the app can show the login screen
export const LOGOUT_EVENT = "karaoke:logout";

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (token: string) => localStorage.setItem(TOKEN_KEY, token),
  clear: () => localStorage.removeItem(TOKEN_KEY),
};

// The backend sends errors as ProblemDetail: {"title": "...", "detail": "..."}
async function errorFromResponse(res: Response): Promise<string> {
  const text = await res.text().catch(() => "");
  try {
    const body: { detail?: unknown; title?: unknown } = JSON.parse(text);
    if (typeof body.detail === "string" && body.detail) return body.detail;
    if (typeof body.title === "string" && body.title) return body.title;
  } catch {
    // not JSON
  }
  return text || `Server responded with ${res.status}`;
}

async function request(path: string, init: RequestInit = {}): Promise<Response> {
  const token = tokenStore.get();
  const headers = new Headers(init.headers);
  if (token) headers.set("Authorization", `Bearer ${token}`);

  const res = await fetch(`/api${path}`, { ...init, headers });
  if (res.status === 401 && token) {
    // Expired or invalid token: drop it and go back to the login screen
    tokenStore.clear();
    window.dispatchEvent(new Event(LOGOUT_EVENT));
    throw new Error("Your session has expired, please log in again.");
  }
  if (!res.ok) throw new Error(await errorFromResponse(res));
  return res;
}

async function requestJson<T>(path: string, init: RequestInit = {}): Promise<T> {
  const res = await request(path, init);
  return (await res.json()) as T;
}

function postJson<T>(path: string, body: unknown): Promise<T> {
  return requestJson<T>(path, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
  });
}

export function register(username: string, password: string): Promise<AuthResponse> {
  return postJson("/auth/register", { username, password });
}

export function login(username: string, password: string): Promise<AuthResponse> {
  return postJson("/auth/login", { username, password });
}

export function me(): Promise<User> {
  return requestJson("/auth/me");
}

export function submitYoutube(url: string): Promise<Track> {
  return postJson("/tracks/youtube", { url: url.trim() });
}

export function submitFile(file: File): Promise<Track> {
  const body = new FormData();
  body.append("file", file);
  return requestJson("/tracks/upload", { method: "POST", body });
}

export function listTracks(): Promise<Track[]> {
  return requestJson("/tracks");
}

// <audio src> cannot send the Authorization header, so the file is fetched as a blob
export async function fetchAudio(trackId: string, signal: AbortSignal): Promise<Blob> {
  const res = await request(`/tracks/${trackId}/audio`, { signal });
  return res.blob();
}
