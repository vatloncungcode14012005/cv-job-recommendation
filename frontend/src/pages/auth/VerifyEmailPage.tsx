import { useCallback, useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { CheckCircle2, MailCheck, RefreshCw } from 'lucide-react';
import { ApiClientError, apiClient } from '../../lib/apiClient';
import { useToast } from '../../contexts/toastContext';
import { AuthSplitLayout } from '../../components/AuthSplitLayout';
import type { MessageResponse, VerifyEmailResponse } from '../../types/api';

export function VerifyEmailPage() {
  const [searchParams] = useSearchParams();
  const { showToast } = useToast();
  const initialToken = searchParams.get('token') ?? '';

  const [token, setToken] = useState(initialToken);
  const [verifying, setVerifying] = useState(false);
  const [verified, setVerified] = useState<VerifyEmailResponse | null>(null);
  const [error, setError] = useState<string | null>(null);

  const [resendEmail, setResendEmail] = useState('');
  const [resending, setResending] = useState(false);

  const runVerify = useCallback(
    async (rawToken: string) => {
      const trimmed = rawToken.trim();
      if (!trimmed) {
        setError('Vui lòng nhập mã xác thực.');
        return;
      }
      setError(null);
      setVerifying(true);
      try {
        const response = await apiClient.post<VerifyEmailResponse>(
          '/api/v1/auth/verify-email',
          { token: trimmed },
          true
        );
        setVerified(response);
        showToast('success', response.message || 'Xác thực email thành công.');
      } catch (err) {
        if (err instanceof ApiClientError) {
          setError(err.userMessage);
        } else {
          setError('Không thể xác thực email. Vui lòng thử lại.');
        }
      } finally {
        setVerifying(false);
      }
    },
    [showToast]
  );

  useEffect(() => {
    if (initialToken) {
      void runVerify(initialToken);
    }
  }, [initialToken, runVerify]);

  const handleManualSubmit = (event: FormEvent) => {
    event.preventDefault();
    void runVerify(token);
  };

  const handleResend = async (event: FormEvent) => {
    event.preventDefault();
    if (!resendEmail.trim()) return;
    setResending(true);
    try {
      const res = await apiClient.post<MessageResponse>(
        '/api/v1/auth/resend-verification',
        { email: resendEmail.trim() },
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
    <AuthSplitLayout badgeText="Kích hoạt tài khoản">
      <div className="space-y-6">
        <div>
          <div className="mb-4 flex h-12 w-12 items-center justify-center rounded-2xl bg-[#F4F1FF] text-[#6D4AFF]">
            <MailCheck className="h-6 w-6" />
          </div>
          <h1 className="text-2xl font-extrabold tracking-tight text-[#17112B]">
            Xác thực địa chỉ email
          </h1>
          <p className="mt-1 text-sm text-[#6E6887]">
            Nhập mã xác thực trong email để kích hoạt tài khoản của bạn.
          </p>

          {verified ? (
            <div className="mt-5 space-y-4">
              <div className="flex items-start gap-2.5 rounded-2xl border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-800">
                <CheckCircle2 className="mt-0.5 h-5 w-5 shrink-0" />
                <div>
                  <p className="font-bold">Tài khoản {verified.email} đã được kích hoạt!</p>
                  <p className="mt-1">{verified.message}</p>
                </div>
              </div>
              <Link
                to="/login"
                className="ui-btn-primary block w-full rounded-xl px-4 py-3 text-center text-sm font-bold"
              >
                Đăng nhập ngay
              </Link>
            </div>
          ) : (
            <form onSubmit={handleManualSubmit} className="mt-5 space-y-4">
              {error && (
                <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                  {error}
                </div>
              )}
              <div>
                <label htmlFor="verify-token" className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
                  Mã xác thực (token từ email)
                </label>
                <input
                  id="verify-token"
                  type="text"
                  required
                  placeholder="Dán token xác thực..."
                  value={token}
                  onChange={(e) => setToken(e.target.value)}
                  className="ui-input px-3.5 py-2.5 text-sm"
                />
              </div>
              <button
                type="submit"
                disabled={verifying}
                className="ui-btn-primary w-full rounded-xl px-4 py-3 text-sm font-bold disabled:opacity-60"
              >
                {verifying ? 'Đang xác thực...' : 'Xác thực tài khoản'}
              </button>
            </form>
          )}
        </div>

        {!verified && (
          <div className="rounded-2xl border border-[#EAE6F7] bg-[#F8F7FC] p-4">
            <h2 className="flex items-center gap-2 text-sm font-bold text-[#17112B]">
              <RefreshCw className="h-4 w-4 text-[#6D4AFF]" />
              Gửi lại liên kết xác thực
            </h2>
            <p className="mt-1 text-xs text-[#6E6887]">
              Nếu mã đã hết hạn hoặc chưa nhận được email, nhập email đã đăng ký bên dưới.
            </p>
            <form onSubmit={handleResend} className="mt-3 flex gap-2">
              <input
                type="email"
                required
                placeholder="ban@example.com"
                value={resendEmail}
                onChange={(e) => setResendEmail(e.target.value)}
                className="ui-input flex-1 px-3 py-2 text-sm"
              />
              <button
                type="submit"
                disabled={resending}
                className="rounded-xl border border-[#D7CCFF] bg-[#F4F1FF] px-3.5 py-2 text-sm font-semibold text-[#5B35F5] hover:bg-[#EAE4FF] disabled:opacity-60"
              >
                {resending ? 'Đang gửi...' : 'Gửi lại'}
              </button>
            </form>
          </div>
        )}
      </div>
    </AuthSplitLayout>
  );
}
