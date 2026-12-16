import { useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { LogIn, Sparkles } from 'lucide-react';
import { ApiClientError, apiClient } from '../../lib/apiClient';
import { getHomePathForRole, useAuth } from '../../contexts/authContext';
import { useToast } from '../../contexts/toastContext';
import { AuthSplitLayout, PasswordInput } from '../../components/AuthSplitLayout';
import type { MessageResponse } from '../../types/api';

export function LoginPage() {
  const { login } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();
  const location = useLocation();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [needsVerify, setNeedsVerify] = useState(false);
  const [resending, setResending] = useState(false);

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setError(null);
    setNeedsVerify(false);
    setSubmitting(true);

    try {
      const user = await login({ email: email.trim(), password });
      showToast('success', 'Đăng nhập thành công.');
      const from = (location.state as { from?: string } | null)?.from;
      navigate(from && from !== '/login' ? from : getHomePathForRole(user.role), {
        replace: true,
      });
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError(err.userMessage);
        if (err.code === 'AUTH_EMAIL_NOT_VERIFIED') {
          setNeedsVerify(true);
        }
      } else {
        setError('Không thể đăng nhập. Vui lòng thử lại.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleResendVerification = async () => {
    if (!email.trim()) return;
    setResending(true);
    try {
      const res = await apiClient.post<MessageResponse>(
        '/api/v1/auth/resend-verification',
        { email: email.trim() },
        true
      );
      showToast('success', res.message || 'Đã gửi lại email xác thực.');
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không thể gửi lại email xác thực.'
      );
    } finally {
      setResending(false);
    }
  };

  return (
    <AuthSplitLayout badgeText="Chào mừng đến TuyểnDụngAI">
      <div>
        <div className="mb-3 inline-flex h-11 w-11 items-center justify-center rounded-2xl bg-[#F4F1FF] text-[#6D4AFF]">
          <Sparkles className="h-5 w-5" />
        </div>
        <h1 className="text-2xl font-extrabold tracking-tight text-[#17112B] sm:text-3xl">
          Chào mừng trở lại
        </h1>
        <p className="mt-1.5 text-sm text-[#6E6887]">
          Đăng nhập bằng tài khoản Ứng viên, Nhà tuyển dụng hoặc Quản trị viên.
        </p>

        <form onSubmit={handleSubmit} className="mt-7 space-y-4">
          {error && (
            <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
              <p>{error}</p>
              {needsVerify && (
                <button
                  type="button"
                  disabled={resending}
                  onClick={handleResendVerification}
                  className="mt-2 font-semibold text-[#5B35F5] underline hover:text-[#4A28CC]"
                >
                  {resending ? 'Đang gửi...' : 'Gửi lại email xác thực'}
                </button>
              )}
            </div>
          )}

          <div>
            <label htmlFor="login-email" className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
              Email
            </label>
            <input
              id="login-email"
              type="email"
              required
              autoComplete="email"
              placeholder="ban@example.com"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="ui-input px-3.5 py-2.5 text-sm"
            />
          </div>

          <div>
            <div className="mb-1.5 flex items-center justify-between">
              <label htmlFor="login-password" className="block text-sm font-semibold text-[#3C3554]">
                Mật khẩu
              </label>
              <Link
                to="/forgot-password"
                className="text-xs font-semibold text-[#6D4AFF] hover:text-[#4A28CC] hover:underline"
              >
                Quên mật khẩu?
              </Link>
            </div>
            <PasswordInput
              id="login-password"
              required
              autoComplete="current-password"
              placeholder="Nhập mật khẩu của bạn"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </div>

          <button
            type="submit"
            disabled={submitting}
            className="ui-btn-primary mt-2 flex w-full items-center justify-center gap-2 rounded-xl px-4 py-3 text-sm font-bold disabled:opacity-60"
          >
            <LogIn className="h-4 w-4" />
            {submitting ? 'Đang đăng nhập...' : 'Đăng nhập'}
          </button>
        </form>

        <p className="mt-6 text-center text-sm text-[#6E6887]">
          Chưa có tài khoản?{' '}
          <Link to="/register" className="font-bold text-[#6D4AFF] hover:text-[#4A28CC] hover:underline">
            Đăng ký ngay
          </Link>
        </p>
      </div>
    </AuthSplitLayout>
  );
}
