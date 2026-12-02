"use client";

import React, { createContext, useCallback, useContext, useEffect, useState } from "react";
import {
  type ApiEnvelope,
  type AuthTokenResponse,
  type UserSummary,
  authFetch,
  clearInMemorySession,
  ensureCsrfToken,
  markSessionHintCookie,
  setAccessToken,
  silentRefresh,
} from "@/lib/auth-client";

interface AuthContextValue {
  user: UserSummary | null;
  isLoading: boolean;
  isAuthenticated: boolean;
  login: (email: string, password: string) => Promise<UserSummary>;
  register: (email: string, password: string, username?: string) => Promise<string>;
  logout: () => Promise<void>;
  logoutAll: () => Promise<void>;
  loginWithGoogleCode: (code: string, redirectUri?: string) => Promise<UserSummary>;
  updateProfile: (payload: {
    username?: string;
    displayName?: string;
    preferredLanguage?: string;
  }) => Promise<UserSummary>;
  refreshUser: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<UserSummary | null>(null);
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    let active = true;
    (async () => {
      const refreshed = await silentRefresh();
      if (active) {
        setUser(refreshed?.user ?? null);
        setIsLoading(false);
      }
    })();
    return () => {
      active = false;
    };
  }, []);

  const login = useCallback(async (email: string, password: string) => {
    const res = await authFetch<ApiEnvelope<AuthTokenResponse>>(
      "/api/v1/auth/login",
      {
        method: "POST",
        body: JSON.stringify({ email, password }),
      },
      false
    );
    setAccessToken(res.data.accessToken);
    markSessionHintCookie();
    setUser(res.data.user);
    return res.data.user;
  }, []);

  const register = useCallback(async (email: string, password: string, username?: string) => {
    const res = await authFetch<ApiEnvelope<{ message: string }>>(
      "/api/v1/auth/register",
      {
        method: "POST",
        body: JSON.stringify({
          email,
          password,
          ...(username ? { username } : {}),
        }),
      },
      false
    );
    return res.data.message;
  }, []);

  const logout = useCallback(async () => {
    try {
      const csrf = await ensureCsrfToken();
      await authFetch<ApiEnvelope<{ message: string }>>(
        "/api/v1/auth/logout",
        {
          method: "POST",
          headers: csrf ? { "X-XSRF-TOKEN": csrf } : {},
        },
        false
      );
    } finally {
      clearInMemorySession();
      setUser(null);
    }
  }, []);

  const logoutAll = useCallback(async () => {
    try {
      await authFetch<ApiEnvelope<{ message: string }>>("/api/v1/auth/logout-all", {
        method: "POST",
      });
    } finally {
      clearInMemorySession();
      setUser(null);
    }
  }, []);

  const loginWithGoogleCode = useCallback(async (code: string, redirectUri?: string) => {
    const res = await authFetch<ApiEnvelope<AuthTokenResponse>>(
      "/api/v1/auth/oauth2/google",
      {
        method: "POST",
        body: JSON.stringify({ code, ...(redirectUri ? { redirectUri } : {}) }),
      },
      false
    );
    setAccessToken(res.data.accessToken);
    markSessionHintCookie();
    setUser(res.data.user);
    return res.data.user;
  }, []);

  const updateProfile = useCallback(
    async (payload: { username?: string; displayName?: string; preferredLanguage?: string }) => {
      const res = await authFetch<ApiEnvelope<UserSummary>>("/api/v1/users/me", {
        method: "PATCH",
        body: JSON.stringify(payload),
      });
      setUser(res.data);
      return res.data;
    },
    []
  );

  const refreshUser = useCallback(async () => {
    const res = await authFetch<ApiEnvelope<UserSummary>>("/api/v1/users/me", {
      method: "GET",
    });
    setUser(res.data);
  }, []);

  return (
    <AuthContext.Provider
      value={{
        user,
        isLoading,
        isAuthenticated: user !== null,
        login,
        register,
        logout,
        logoutAll,
        loginWithGoogleCode,
        updateProfile,
        refreshUser,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error("useAuth must be used inside AuthProvider");
  }
  return ctx;
}
