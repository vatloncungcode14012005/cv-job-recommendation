import { useState } from 'react';
import type { FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, Mail } from 'lucide-react';
import { ApiClientError, apiClient } from '../../lib/apiClient';
import { AuthSplitLayout } from '../../components/AuthSplitLayout';
import type { MessageResponse } from '../../types/api';

export function ForgotPasswordPage() {
  const [email, setEmail] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [sentMessage, setSentMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      const response = await apiClient.post<MessageResponse>(
        '/api/v1/auth/forgot-password',
        { email: email.trim() },
        true
      );
      setSentMessage(
        response.message ||
          'Nếu email đã đăng ký, chúng tôi đã gửi liên kết đặt lại mật khẩu vào hộp thư của bạn.'
      );
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError(err.userMessage);
      } else {
        setError('Không thể gửi yêu cầu. Vui lòng thử lại.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthSplitLayout badgeText="Khôi phục tài khoản">
      <div>
        <div className="mb-4 flex h-12 w-12 items-center justify-center rounded-2xl bg-[#F4F1FF] text-[#6D4AFF]">
          <Mail className="h-6 w-6" />
        </div>
        <h1 className="text-2xl font-extrabold tracking-tight text-[#17112B]">Quên mật khẩu</h1>
        <p className="mt-1.5 text-sm text-[#6E6887]">
          Nhập email của bạn để nhận liên kết đặt lại mật khẩu mới.
        </p>

        {sentMessage ? (
          <div className="mt-6 space-y-4">
            <div className="rounded-2xl border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-800">
              {sentMessage}
            </div>
            <div className="flex flex-col gap-2.5">
              <Link
                to="/reset-password"
                className="ui-btn-primary rounded-xl px-4 py-2.5 text-center text-sm font-bold"
              >
                Đã có mã đặt lại? Nhập mật khẩu mới
              </Link>
              <Link
                to="/login"
                className="rounded-xl border border-[#E2DDF4] bg-white px-4 py-2.5 text-center text-sm font-semibold text-[#4E4866] hover:bg-[#F4F1FF] hover:text-[#5B35F5]"
              >
                Quay lại Đăng nhập
              </Link>
            </div>
          </div>
        ) : (
          <form onSubmit={handleSubmit} className="mt-6 space-y-4">
            {error && (
              <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                {error}
              </div>
            )}
            <div>
              <label htmlFor="forgot-email" className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
                Email đã đăng ký
              </label>
              <input
                id="forgot-email"
                type="email"
                required
                placeholder="ban@example.com"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                className="ui-input px-3.5 py-2.5 text-sm"
              />
            </div>
            <button
              type="submit"
              disabled={submitting}
              className="ui-btn-primary w-full rounded-xl px-4 py-3 text-sm font-bold disabled:opacity-60"
            >
              {submitting ? 'Đang gửi...' : 'Gửi liên kết đặt lại'}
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
        )}
      </div>
    </AuthSplitLayout>
  );
}
