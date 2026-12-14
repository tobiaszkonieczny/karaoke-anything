import { useCallback, useEffect, useState } from "react";
import { listTracks } from "../api";
import { isPending } from "../lib/tracks";
import type { Track } from "../types";

const POLL_MS = 3000;

// Track list, refreshed every few seconds while something is still in the processing queue
export function useTracks() {
  const [tracks, setTracks] = useState<Track[]>([]);
  const [error, setError] = useState("");

  const refresh = useCallback(async () => {
    try {
      setTracks(await listTracks());
      setError("");
    } catch (e) {
      setError(e instanceof Error ? e.message : "Could not load tracks.");
    }
  }, []);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const anyPending = tracks.some(isPending);
  useEffect(() => {
    if (!anyPending) return;
    const id = window.setInterval(() => void refresh(), POLL_MS);
    return () => window.clearInterval(id);
  }, [anyPending, refresh]);

  return { tracks, error, refresh };
}
