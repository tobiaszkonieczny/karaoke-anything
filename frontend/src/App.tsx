import { useState } from "react";
import { submitFile, submitYoutube } from "./api";
import { AuthForm } from "./components/AuthForm";
import { ErrorMessage } from "./components/ErrorMessage";
import { FileDropzone } from "./components/FileDropzone";
import { SourceTabs } from "./components/SourceTabs";
import { TrackList } from "./components/TrackList";
import { TrackPlayer } from "./components/TrackPlayer";
import { YoutubeUrlInput } from "./components/YoutubeUrlInput";
import { useAuth } from "./hooks/useAuth";
import { useTracks } from "./hooks/useTracks";
import { isYoutubeUrl } from "./lib/youtube";
import type { SourceMode, Track } from "./types";

export default function App() {
  const { user, checking, signIn, signOut } = useAuth();

  return (
    <main className="min-h-screen bg-zinc-950 text-zinc-100 flex justify-center p-4">
      <div className="w-full max-w-md space-y-6 py-8">
        <header className="text-center">
          <h1 className="text-3xl font-bold tracking-tight">Karaoke Anything</h1>
          <p className="mt-2 text-sm text-zinc-400">
            Upload a song or paste a YouTube link and get the instrumental version.
          </p>
          {user && (
            <p className="mt-3 text-xs text-zinc-500">
              Logged in as <span className="text-zinc-300">{user.username}</span> -{" "}
              <button onClick={signOut} className="text-fuchsia-400 hover:underline">
                log out
              </button>
            </p>
          )}
        </header>

        {checking ? null : user ? <Library /> : <AuthForm onAuthenticated={signIn} />}
      </div>
    </main>
  );
}

function Library() {
  const [mode, setMode] = useState<SourceMode>("youtube");
  const [file, setFile] = useState<File | null>(null);
  const [url, setUrl] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState("");
  const [selected, setSelected] = useState<Track | null>(null);
  const { tracks, error: listError, refresh } = useTracks();

  const canSubmit = !submitting && (mode === "file" ? file !== null : isYoutubeUrl(url));

  async function submit() {
    if (!canSubmit) return;
    setSubmitting(true);
    setError("");
    try {
      const track = mode === "file" && file ? await submitFile(file) : await submitYoutube(url);
      setFile(null);
      setUrl("");
      await refresh();
      // A song processed before comes straight from the cache, ready to play
      if (track.status === "READY") setSelected(track);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Something went wrong.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <>
      <SourceTabs
        mode={mode}
        disabled={submitting}
        onChange={(next) => {
          setMode(next);
          setError("");
        }}
      />

      {mode === "file" ? (
        <FileDropzone
          file={file}
          disabled={submitting}
          onFileSelected={(f) => {
            setFile(f);
            setError("");
          }}
          onInvalidFile={setError}
        />
      ) : (
        <YoutubeUrlInput
          value={url}
          disabled={submitting}
          onChange={(value) => {
            setUrl(value);
            setError("");
          }}
          onSubmit={submit}
        />
      )}

      <button
        onClick={submit}
        disabled={!canSubmit}
        className="w-full rounded-lg bg-fuchsia-600 px-4 py-2.5 font-medium transition-colors hover:bg-fuchsia-500 disabled:cursor-not-allowed disabled:bg-zinc-800 disabled:text-zinc-500"
      >
        {submitting ? (mode === "file" ? "Uploading..." : "Adding...") : "Add to queue"}
      </button>

      {error && <ErrorMessage message={error} />}

      {selected && <TrackPlayer track={selected} />}

      <section className="space-y-2">
        <h2 className="text-sm font-medium text-zinc-400">Tracks</h2>
        {listError && <ErrorMessage message={listError} />}
        <TrackList tracks={tracks} selectedId={selected?.id ?? null} onSelect={setSelected} />
      </section>
    </>
  );
}
