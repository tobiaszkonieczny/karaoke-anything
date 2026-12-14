import { useState } from "react";
import { login, register } from "../api";
import type { AuthResponse } from "../types";
import { ErrorMessage } from "./ErrorMessage";

interface AuthFormProps {
  onAuthenticated: (auth: AuthResponse) => void;
}

const inputClass =
  "w-full rounded-lg border border-zinc-700 bg-zinc-900 px-3 py-2.5 text-sm placeholder:text-zinc-600 focus:border-fuchsia-400 focus:outline-none";

export function AuthForm({ onAuthenticated }: AuthFormProps) {
  const [mode, setMode] = useState<"login" | "register">("login");
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  async function submit(e: React.FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError("");
    try {
      const auth = mode === "login" ? await login(username, password) : await register(username, password);
      onAuthenticated(auth);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Something went wrong.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <form onSubmit={submit} className="space-y-3">
      <input
        className={inputClass}
        placeholder="Username"
        autoComplete="username"
        value={username}
        onChange={(e) => setUsername(e.target.value)}
        required
      />
      <input
        className={inputClass}
        type="password"
        placeholder={mode === "register" ? "Password (at least 8 characters)" : "Password"}
        autoComplete={mode === "login" ? "current-password" : "new-password"}
        value={password}
        onChange={(e) => setPassword(e.target.value)}
        required
      />
      <button
        type="submit"
        disabled={busy}
        className="w-full rounded-lg bg-fuchsia-600 px-4 py-2.5 font-medium transition-colors hover:bg-fuchsia-500 disabled:cursor-not-allowed disabled:bg-zinc-800 disabled:text-zinc-500"
      >
        {mode === "login" ? "Log in" : "Create account"}
      </button>
      {error && <ErrorMessage message={error} />}
      <p className="text-center text-sm text-zinc-400">
        {mode === "login" ? "No account yet? " : "Already have an account? "}
        <button
          type="button"
          className="text-fuchsia-400 hover:underline"
          onClick={() => {
            setMode(mode === "login" ? "register" : "login");
            setError("");
          }}
        >
          {mode === "login" ? "Register" : "Log in"}
        </button>
      </p>
    </form>
  );
}
