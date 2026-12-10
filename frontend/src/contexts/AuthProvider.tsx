import { useCallback, useEffect, useState } from 'react';
import type { ReactNode } from 'react';
import {
  apiClient,
  clearStoredTokens,
  getStoredTokens,
  saveStoredTokens,
  subscribeAuthFailure,
} from '../lib/apiClient';
import type { CurrentUserResponse, LoginRequest, TokenResponse } from '../types/api';
import { AuthContext } from './authContext';
import { ChangePasswordModal } from '../components/ChangePasswordModal';

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<CurrentUserResponse | null>(null);
  const [loading, setLoading] = useState<boolean>(() => getStoredTokens() !== null);
  const [passwordModalOpen, setPasswordModalOpen] = useState(false);

  const refreshUser = useCallback(async () => {
    const tokens = getStoredTokens();
    if (!tokens) {
      setUser(null);
      setLoading(false);
      return;
    }
    try {
      const me = await apiClient.get<CurrentUserResponse>('/api/v1/auth/me');
      setUser(me);
    } catch {
      clearStoredTokens();
      setUser(null);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void refreshUser();
    return subscribeAuthFailure(() => {
      setUser(null);
    });
  }, [refreshUser]);

  const login = useCallback(async (payload: LoginRequest): Promise<CurrentUserResponse> => {
    const data = await apiClient.post<TokenResponse>('/api/v1/auth/login', payload, true);
    saveStoredTokens({
      accessToken: data.accessToken,
      refreshToken: data.refreshToken,
    });
    const currentUser: CurrentUserResponse = {
      accountId: data.accountId,
      email: data.email,
      role: data.role,
      status: data.status,
    };
    setUser(currentUser);
    return currentUser;
  }, []);

  const logout = useCallback(async () => {
    const tokens = getStoredTokens();
    try {
      if (tokens?.refreshToken) {
        await apiClient.post('/api/v1/auth/logout', { refreshToken: tokens.refreshToken }, true);
      }
    } catch {
      // ignore network failure during logout
    } finally {
      clearStoredTokens();
      setUser(null);
    }
  }, []);

  return (
    <AuthContext.Provider
      value={{
        user,
        loading,
        login,
        logout,
        refreshUser,
        openChangePassword: () => setPasswordModalOpen(true),
      }}
    >
      {children}
      {user && (
        <ChangePasswordModal
          open={passwordModalOpen}
          onClose={() => setPasswordModalOpen(false)}
        />
      )}
    </AuthContext.Provider>
  );
}

