import { createContext, useContext, useEffect, useState, type ReactNode } from "react";
import { api, refreshAccessToken, setAccessToken } from "../api/client";
import type { AuthResponse, UserDto } from "../api/types";

interface AuthContextValue {
  user: UserDto | null;
  booting: boolean;
  login: (email: string, password: string) => Promise<void>;
  register: (email: string, password: string, displayName: string) => Promise<void>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserDto | null>(null);
  const [booting, setBooting] = useState(true);

  // On boot, the refresh cookie (if present) silently restores the session.
  useEffect(() => {
    refreshAccessToken()
      .then((response) => setUser(response?.user ?? null))
      .finally(() => setBooting(false));
  }, []);

  async function login(email: string, password: string) {
    const response = await api<AuthResponse>("/auth/login", {
      method: "POST",
      body: JSON.stringify({ email, password }),
    });
    setAccessToken(response.accessToken);
    setUser(response.user);
  }

  async function register(email: string, password: string, displayName: string) {
    const response = await api<AuthResponse>("/auth/register", {
      method: "POST",
      body: JSON.stringify({ email, password, displayName }),
    });
    setAccessToken(response.accessToken);
    setUser(response.user);
  }

  async function logout() {
    await api<void>("/auth/logout", { method: "POST" });
    setAccessToken(null);
    setUser(null);
  }

  return (
    <AuthContext.Provider value={{ user, booting, login, register, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const value = useContext(AuthContext);
  if (!value) throw new Error("useAuth must be used inside AuthProvider");
  return value;
}
