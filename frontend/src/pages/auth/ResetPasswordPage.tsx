import { useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { ArrowLeft, KeyRound } from 'lucide-react';
import { ApiClientError, apiClient } from '../../lib/apiClient';
import { useToast } from '../../contexts/toastContext';
import { AuthSplitLayout, PasswordInput } from '../../components/AuthSplitLayout';
import type { MessageResponse } from '../../types/api';

export function ResetPasswordPage() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const { showToast } = useToast();

  const [token, setToken] = useState(searchParams.get('token') ?? '');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setError(null);

    if (newPassword.length < 8) {
      setError('Mật khẩu mới phải có ít nhất 8 ký tự.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setError('Mật khẩu nhập lại không khớp.');
      return;
    }

    setSubmitting(true);
    try {
      const response = await apiClient.post<MessageResponse>(
        '/api/v1/auth/reset-password',
        { token: token.trim(), newPassword, confirmPassword },
        true
      );
      showToast('success', response.message || 'Đặt lại mật khẩu thành công.');
      navigate('/login');
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError(err.userMessage);
      } else {
        setError('Không thể đặt lại mật khẩu. Vui lòng thử lại.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthSplitLayout badgeText="Bảo mật tài khoản">
      <div>
        <div className="mb-4 flex h-12 w-12 items-center justify-center rounded-2xl bg-[#F4F1FF] text-[#6D4AFF]">
          <KeyRound className="h-6 w-6" />
        </div>
        <h1 className="text-2xl font-extrabold tracking-tight text-[#17112B]">Đặt lại mật khẩu</h1>
        <p className="mt-1.5 text-sm text-[#6E6887]">
          Nhập mã xác nhận từ email và mật khẩu mới cho tài khoản của bạn.
        </p>

        <form onSubmit={handleSubmit} className="mt-6 space-y-4">
          {error && (
            <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
              {error}
            </div>
          )}

          <div>
            <label htmlFor="reset-token" className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
              Mã đặt lại (token)
            </label>
            <input
              id="reset-token"
              type="text"
              required
              placeholder="Dán mã từ email..."
              value={token}
              onChange={(e) => setToken(e.target.value)}
              className="ui-input px-3.5 py-2.5 text-sm"
            />
          </div>

          <div>
            <label htmlFor="reset-password" className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
              Mật khẩu mới
            </label>
            <PasswordInput
              id="reset-password"
              required
              minLength={8}
              placeholder="Tối thiểu 8 ký tự"
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
            />
          </div>

          <div>
            <label htmlFor="reset-confirm" className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
              Xác nhận mật khẩu mới
            </label>
            <PasswordInput
              id="reset-confirm"
              required
              minLength={8}
              placeholder="Nhập lại mật khẩu mới"
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
            />
          </div>

          <button
            type="submit"
            disabled={submitting}
            className="ui-btn-primary w-full rounded-xl px-4 py-3 text-sm font-bold disabled:opacity-60"
          >
            {submitting ? 'Đang đặt lại...' : 'Xác nhận đặt lại mật khẩu'}
          </button>

          <div className="pt-1 text-center text-sm">
            <Link
              to="/login"
              className="inline-flex items-center gap-1.5 font-semibold text-[#6D4AFF] hover:text-[#4A28CC] hover:underline"
            >
              <ArrowLeft className="h-3.5 w-3.5" />
              Quay lại Đăng nhập
            </Link>
          </div>
        </form>
      </div>
    </AuthSplitLayout>
  );
}
