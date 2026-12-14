import { useCallback, useEffect, useState } from "react";
import * as api from "../api";
import type { AuthResponse, User } from "../types";

// Logged-in user, restored from the stored token on page load
export function useAuth() {
  const [user, setUser] = useState<User | null>(null);
  const [checking, setChecking] = useState(() => api.tokenStore.get() !== null);

  useEffect(() => {
    if (!api.tokenStore.get()) return;
    api
      .me()
      .then(setUser)
      .catch(() => api.tokenStore.clear())
      .finally(() => setChecking(false));
  }, []);

  useEffect(() => {
    const onLogout = () => setUser(null);
    window.addEventListener(api.LOGOUT_EVENT, onLogout);
    return () => window.removeEventListener(api.LOGOUT_EVENT, onLogout);
  }, []);

  const signIn = useCallback((auth: AuthResponse) => {
    api.tokenStore.set(auth.token);
    setUser(auth.user);
  }, []);

  const signOut = useCallback(() => {
    api.tokenStore.clear();
    setUser(null);
  }, []);

  return { user, checking, signIn, signOut };
}
