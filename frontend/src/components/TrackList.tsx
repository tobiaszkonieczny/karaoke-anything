import { trackLabel } from "../lib/tracks";
import type { Track } from "../types";

interface TrackListProps {
  tracks: Track[];
  selectedId: string | null;
  onSelect: (track: Track) => void;
}

function StatusBadge({ track }: { track: Track }) {
  switch (track.status) {
    case "QUEUED":
      return (
        <span className="text-xs text-zinc-400">
          {track.queuePosition ? `#${track.queuePosition} in queue` : "Queued"}
        </span>
      );
    case "PROCESSING":
      return <span className="animate-pulse text-xs text-fuchsia-400">Processing...</span>;
    case "READY":
      return <span className="text-xs text-emerald-400">Ready</span>;
    case "FAILED":
      return <span className="text-xs text-red-400">Failed</span>;
  }
}

export function TrackList({ tracks, selectedId, onSelect }: TrackListProps) {
  if (tracks.length === 0) {
    return <p className="text-center text-sm text-zinc-500">No tracks yet. Add the first one above.</p>;
  }

  return (
    <ul className="divide-y divide-zinc-800 rounded-xl border border-zinc-800 bg-zinc-900">
      {tracks.map((track) => {
        const ready = track.status === "READY";
        return (
          <li key={track.id}>
            <button
              disabled={!ready}
              onClick={() => onSelect(track)}
              className={`flex w-full items-center justify-between gap-3 px-4 py-3 text-left ${
                ready ? "hover:bg-zinc-800" : "cursor-default"
              } ${track.id === selectedId ? "bg-zinc-800" : ""}`}
            >
              <span className="min-w-0">
                <span className="block truncate text-sm font-medium">{trackLabel(track)}</span>
                {track.status === "FAILED" && track.error && (
                  <span className="block truncate text-xs text-zinc-500" title={track.error}>
                    {track.error}
                  </span>
                )}
              </span>
              <span className="shrink-0">
                <StatusBadge track={track} />
              </span>
            </button>
          </li>
        );
      })}
    </ul>
  );
}
