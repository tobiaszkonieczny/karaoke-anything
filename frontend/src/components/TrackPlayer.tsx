import { useEffect, useState } from "react";
import { fetchAudio } from "../api";
import { downloadName, trackLabel } from "../lib/tracks";
import type { SeparationResult, Track } from "../types";
import { ErrorMessage } from "./ErrorMessage";
import { ResultCard } from "./ResultCard";

interface TrackPlayerProps {
  track: Track;
}

export function TrackPlayer({ track }: TrackPlayerProps) {
  const [result, setResult] = useState<SeparationResult | null>(null);
  const [error, setError] = useState("");

  useEffect(() => {
    const controller = new AbortController();
    let url: string | null = null;
    setResult(null);
    setError("");

    fetchAudio(track.id, controller.signal)
      .then((blob) => {
        url = URL.createObjectURL(blob);
        setResult({ url, filename: downloadName(track) });
      })
      .catch((e: unknown) => {
        if (e instanceof DOMException && e.name === "AbortError") return;
        setError(e instanceof Error ? e.message : "Could not load the instrumental.");
      });

    // Stop the download and free the blob when another track is selected
    return () => {
      controller.abort();
      if (url) URL.revokeObjectURL(url);
    };
  }, [track]);

  if (error) return <ErrorMessage message={error} />;
  if (!result) {
    return <p className="text-center text-sm text-zinc-500">Loading {trackLabel(track)}...</p>;
  }
  return <ResultCard result={result} />;
}
