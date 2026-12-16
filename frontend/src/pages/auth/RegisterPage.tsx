import { useState } from 'react';
import type { FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { Briefcase, CheckCircle2, Mail, ShieldCheck, UserCheck } from 'lucide-react';
import { ApiClientError, apiClient } from '../../lib/apiClient';
import { UI_MESSAGES } from '../../lib/messages';
import { useToast } from '../../contexts/toastContext';
import { AuthSplitLayout, PasswordInput } from '../../components/AuthSplitLayout';
import type { MessageResponse, RegisterResponse } from '../../types/api';

export function RegisterPage() {
  const { showToast } = useToast();
  const [role, setRole] = useState<'CANDIDATE' | 'EMPLOYER'>('CANDIDATE');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [consent, setConsent] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [registered, setRegistered] = useState<RegisterResponse | null>(null);
  const [resending, setResending] = useState(false);

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setError(null);

    if (!consent) {
      setError(UI_MESSAGES.MSG_14);
      return;
    }
    if (password.length < 8) {
      setError('Mật khẩu phải có ít nhất 8 ký tự.');
      return;
    }
    if (password !== confirmPassword) {
      setError('Mật khẩu nhập lại không khớp.');
      return;
    }

    setSubmitting(true);
    try {
      const response = await apiClient.post<RegisterResponse>(
        '/api/v1/auth/register',
        { email: email.trim(), password, confirmPassword, role, consent },
        true
      );
      setRegistered(response);
      showToast('success', 'Đăng ký thành công. Vui lòng kiểm tra email để xác thực.');
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError(err.userMessage);
      } else {
        setError('Không thể đăng ký tài khoản. Vui lòng thử lại.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleResend = async () => {
    if (!registered?.email) return;
    setResending(true);
    try {
      const res = await apiClient.post<MessageResponse>(
        '/api/v1/auth/resend-verification',
        { email: registered.email },
        true
      );
      showToast('success', res.message || 'Đã gửi lại liên kết xác thực.');
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không thể gửi lại email xác thực.'
      );
    } finally {
      setResending(false);
    }
  };

  if (registered) {
    return (
      <AuthSplitLayout badgeText="Xác thực tài khoản">
        <div>
          <div className="mb-4 flex h-12 w-12 items-center justify-center rounded-2xl bg-emerald-50 text-emerald-600 ring-1 ring-emerald-200">
            <Mail className="h-6 w-6" />
          </div>
          <h1 className="text-2xl font-extrabold tracking-tight text-[#17112B]">
            Kiểm tra hộp thư của bạn
          </h1>
          <p className="mt-2 text-sm leading-relaxed text-[#5E5878]">
            Tài khoản <strong className="text-[#17112B]">{registered.email}</strong> đã được tạo ở
            trạng thái <span className="font-semibold text-amber-700">chưa xác thực</span>. Vui lòng
            mở liên kết xác thực được gửi qua email trước khi đăng nhập.
          </p>

          <div className="mt-6 flex flex-col gap-2.5">
            <Link
              to="/login"
              className="ui-btn-primary rounded-xl px-4 py-2.5 text-center text-sm font-bold"
            >
              Đi tới Đăng nhập
            </Link>
            <Link
              to="/verify-email"
              className="rounded-xl border border-[#E2DDF4] bg-white px-4 py-2.5 text-center text-sm font-semibold text-[#4E4866] hover:bg-[#F4F1FF] hover:text-[#5B35F5]"
            >
              Nhập mã xác thực thủ công
            </Link>
            <button
              type="button"
              disabled={resending}
              onClick={handleResend}
              className="rounded-xl px-4 py-2 text-sm font-semibold text-[#6D4AFF] hover:bg-[#F4F1FF] disabled:opacity-60"
            >
              {resending ? 'Đang gửi lại...' : 'Chưa nhận được email? Gửi lại'}
            </button>
          </div>
        </div>
      </AuthSplitLayout>
    );
  }

  return (
    <AuthSplitLayout badgeText="Bắt đầu hành trình mới">
      <div>
        <h1 className="text-2xl font-extrabold tracking-tight text-[#17112B] sm:text-3xl">
          Tạo tài khoản mới
        </h1>
        <p className="mt-1.5 text-sm text-[#6E6887]">
          Chọn vai trò phù hợp để bắt đầu tìm việc hoặc đăng tin tuyển dụng.
        </p>

        <form onSubmit={handleSubmit} className="mt-6 space-y-4">
          {error && (
            <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
              {error}
            </div>
          )}

          <div>
            <span className="mb-2 block text-sm font-semibold text-[#3C3554]">Vai trò của bạn</span>
            <div className="grid grid-cols-2 gap-3">
              <button
                type="button"
                onClick={() => setRole('CANDIDATE')}
                className={`flex items-center gap-2.5 rounded-2xl border p-3.5 text-left transition ${
                  role === 'CANDIDATE'
                    ? 'border-[#6D4AFF] bg-[#F4F1FF] text-[#2A166B] ring-2 ring-[#6D4AFF]/20'
                    : 'border-[#E2DDF4] bg-white hover:border-[#C9B9FF]'
                }`}
              >
                <span
                  className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-xl ${
                    role === 'CANDIDATE'
                      ? 'bg-[#6D4AFF] text-white'
                      : 'bg-[#F4F1FF] text-[#6D4AFF]'
                  }`}
                >
                  <UserCheck className="h-4 w-4" />
                </span>
                <div className="min-w-0">
                  <div className="text-sm font-bold">Ứng viên</div>
                  <div className="truncate text-[11px] text-[#7F7996]">Tải CV &amp; nhận gợi ý</div>
                </div>
              </button>

              <button
                type="button"
                onClick={() => setRole('EMPLOYER')}
                className={`flex items-center gap-2.5 rounded-2xl border p-3.5 text-left transition ${
                  role === 'EMPLOYER'
                    ? 'border-[#6D4AFF] bg-[#F4F1FF] text-[#2A166B] ring-2 ring-[#6D4AFF]/20'
                    : 'border-[#E2DDF4] bg-white hover:border-[#C9B9FF]'
                }`}
              >
                <span
                  className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-xl ${
                    role === 'EMPLOYER'
                      ? 'bg-[#6D4AFF] text-white'
                      : 'bg-[#F4F1FF] text-[#6D4AFF]'
                  }`}
                >
                  <Briefcase className="h-4 w-4" />
                </span>
                <div className="min-w-0">
                  <div className="text-sm font-bold">Nhà tuyển dụng</div>
                  <div className="truncate text-[11px] text-[#7F7996]">Đăng tin &amp; tìm nhân sự</div>
                </div>
              </button>
            </div>
          </div>

          <div>
            <label htmlFor="reg-email" className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
              Email
            </label>
            <input
              id="reg-email"
              type="email"
              required
              autoComplete="email"
              placeholder="ban@example.com"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="ui-input px-3.5 py-2.5 text-sm"
            />
          </div>

          <div className="grid gap-3.5 sm:grid-cols-2">
            <div>
              <label htmlFor="reg-password" className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
                Mật khẩu
              </label>
              <PasswordInput
                id="reg-password"
                required
                minLength={8}
                autoComplete="new-password"
                placeholder="Tối thiểu 8 ký tự"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
              />
            </div>

            <div>
              <label htmlFor="reg-confirm" className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
                Nhập lại mật khẩu
              </label>
              <PasswordInput
                id="reg-confirm"
                required
                minLength={8}
                autoComplete="new-password"
                placeholder="Nhập lại mật khẩu"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
              />
            </div>
          </div>

          <label className="flex cursor-pointer items-start gap-3 rounded-2xl border border-[#EAE6F7] bg-[#F8F7FC] p-3.5 text-xs leading-relaxed text-[#4E4866]">
            <input
              type="checkbox"
              checked={consent}
              onChange={(e) => setConsent(e.target.checked)}
              className="mt-0.5 h-4 w-4 rounded border-[#C9B9FF] accent-[#6D4AFF]"
            />
            <span className="flex-1">
              <span className="inline-flex items-center gap-1 font-bold text-[#17112B]">
                <ShieldCheck className="h-3.5 w-3.5 text-[#6D4AFF]" />
                Đồng ý xử lý dữ liệu cá nhân (Nghị định 13/2023/NĐ-CP)
              </span>
              <span className="mt-0.5 block text-[#6E6887]">
                Tôi đồng ý cho phép hệ thống lưu trữ và phân tích CV/hồ sơ để gợi ý việc làm phù
                hợp. Tôi có thể rút đồng ý và xóa dữ liệu bất kỳ lúc nào.
              </span>
            </span>
          </label>

          <button
            type="submit"
            disabled={submitting}
            className="ui-btn-primary flex w-full items-center justify-center gap-2 rounded-xl px-4 py-3 text-sm font-bold disabled:opacity-60"
          >
            <CheckCircle2 className="h-4 w-4" />
            {submitting ? 'Đang tạo tài khoản...' : 'Đăng ký tài khoản'}
          </button>
        </form>

        <p className="mt-6 text-center text-sm text-[#6E6887]">
          Đã có tài khoản?{' '}
          <Link to="/login" className="font-bold text-[#6D4AFF] hover:text-[#4A28CC] hover:underline">
            Đăng nhập ngay
          </Link>
        </p>
      </div>
    </AuthSplitLayout>
  );
}
