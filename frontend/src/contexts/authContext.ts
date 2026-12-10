import { createContext, useContext } from 'react';
import type { CurrentUserResponse, LoginRequest, Role } from '../types/api';

export interface AuthContextValue {
  user: CurrentUserResponse | null;
  loading: boolean;
  login: (payload: LoginRequest) => Promise<CurrentUserResponse>;
  logout: () => Promise<void>;
  refreshUser: () => Promise<void>;
  openChangePassword: () => void;
}

export const AuthContext = createContext<AuthContextValue | null>(null);

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return ctx;
}

export function getHomePathForRole(role: Role): string {
  switch (role) {
    case 'EMPLOYER':
      return '/employer/jobs';
    case 'ADMIN':
      return '/admin/jobs';
    case 'CANDIDATE':
    default:
      return '/';
  }
}

