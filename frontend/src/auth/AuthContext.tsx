import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { getMe, logout as logoutApi } from '../api/authApi';
import { clearStoredToken, getStoredToken, setStoredToken } from '../api/client';
import type { AuthResponse, UserProfile } from '../types/auth';

interface AuthContextValue {
  user: UserProfile | null;
  loading: boolean;
  loginWithSession: (session: AuthResponse) => void;
  refreshUser: () => Promise<UserProfile | null>;
  signOut: (onComplete?: () => void) => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function getDefaultRouteForUser(user: UserProfile): string {
  if (user.orgStatus !== 'APPROVED') {
    return '/pending-verification';
  }
  if (user.role === 'ADMIN') {
    return '/admin';
  }
  if (user.role === 'SUPPLIER') {
    return '/supplier';
  }
  return '/buyer';
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [loading, setLoading] = useState<boolean>(() => Boolean(getStoredToken()));

  const refreshUser = useCallback(async (): Promise<UserProfile | null> => {
    const token = getStoredToken();
    if (!token) {
      setUser(null);
      return null;
    }
    try {
      const profile = await getMe();
      setUser(profile);
      return profile;
    } catch {
      clearStoredToken();
      setUser(null);
      return null;
    }
  }, []);

  useEffect(() => {
    let active = true;
    const token = getStoredToken();
    if (!token) {
      setLoading(false);
      return;
    }
    getMe()
      .then((profile) => {
        if (active) {
          setUser(profile);
        }
      })
      .catch(() => {
        clearStoredToken();
        if (active) {
          setUser(null);
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, []);

  const loginWithSession = useCallback((session: AuthResponse) => {
    setStoredToken(session.accessToken);
    setUser(session.user);
    setLoading(false);
  }, []);

  const signOut = useCallback(async (onComplete?: () => void) => {
    try {
      if (getStoredToken()) {
        await logoutApi();
      }
    } catch {
      // Clear local session even if the server token is already expired or invalid.
    } finally {
      clearStoredToken();
      onComplete?.();
      setUser(null);
    }
  }, []);

  return (
    <AuthContext.Provider value={{ user, loading, loginWithSession, refreshUser, signOut }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth phải được dùng bên trong AuthProvider');
  }
  return ctx;
}
