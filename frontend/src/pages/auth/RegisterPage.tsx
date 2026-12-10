import { useState } from 'react';
import type { FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { Briefcase, CheckCircle2, Mail, ShieldCheck, UserCheck } from 'lucide-react';
import { ApiClientError, apiClient } from '../../lib/apiClient';
import { UI_MESSAGES } from '../../lib/messages';
import { useToast } from '../../contexts/toastContext';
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
      <div className="mx-auto max-w-md py-8">
        <div className="rounded-2xl border border-emerald-200 bg-white p-6 shadow-sm sm:p-8">
          <div className="mb-4 flex h-12 w-12 items-center justify-center rounded-2xl bg-emerald-100 text-emerald-700">
            <Mail className="h-6 w-6" />
          </div>
          <h1 className="text-xl font-bold text-slate-900">Kiểm tra hộp thư của bạn</h1>
          <p className="mt-2 text-sm leading-relaxed text-slate-600">
            Tài khoản <strong className="text-slate-900">{registered.email}</strong> đã được tạo ở
            trạng thái <span className="font-medium text-amber-700">chưa xác thực</span>. Vui lòng
            mở liên kết xác thực được gửi qua email trước khi đăng nhập.
          </p>

          <div className="mt-6 flex flex-col gap-2.5">
            <Link
              to="/login"
              className="rounded-xl bg-indigo-600 px-4 py-2.5 text-center text-sm font-medium text-white hover:bg-indigo-700"
            >
              Đi tới Đăng nhập (A-02)
            </Link>
            <Link
              to="/verify-email"
              className="rounded-xl border border-slate-300 px-4 py-2.5 text-center text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Nhập mã xác thực thủ công
            </Link>
            <button
              type="button"
              disabled={resending}
              onClick={handleResend}
              className="rounded-xl px-4 py-2 text-sm font-medium text-indigo-600 hover:bg-indigo-50 disabled:opacity-60"
            >
              {resending ? 'Đang gửi lại...' : 'Chưa nhận được email? Gửi lại'}
            </button>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-lg py-6">
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
        <h1 className="text-2xl font-bold text-slate-900">Đăng ký tài khoản</h1>
        <p className="mt-1 text-sm text-slate-500">
          Chọn vai trò phù hợp để bắt đầu tìm việc hoặc đăng tin tuyển dụng.
        </p>

        <form onSubmit={handleSubmit} className="mt-6 space-y-4">
          {error && (
            <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
              {error}
            </div>
          )}

          <div>
            <span className="mb-2 block text-sm font-medium text-slate-700">Vai trò</span>
            <div className="grid grid-cols-2 gap-3">
              <button
                type="button"
                onClick={() => setRole('CANDIDATE')}
                className={`flex items-center gap-2.5 rounded-xl border p-3.5 text-left transition ${
                  role === 'CANDIDATE'
                    ? 'border-indigo-600 bg-indigo-50/70 text-indigo-900 ring-2 ring-indigo-600/20'
                    : 'border-slate-200 hover:border-slate-300'
                }`}
              >
                <UserCheck className="h-5 w-5 shrink-0 text-indigo-600" />
                <div>
                  <div className="text-sm font-semibold">Ứng viên</div>
                  <div className="text-xs text-slate-500">Tải CV &amp; nhận gợi ý</div>
                </div>
              </button>

              <button
                type="button"
                onClick={() => setRole('EMPLOYER')}
                className={`flex items-center gap-2.5 rounded-xl border p-3.5 text-left transition ${
                  role === 'EMPLOYER'
                    ? 'border-indigo-600 bg-indigo-50/70 text-indigo-900 ring-2 ring-indigo-600/20'
                    : 'border-slate-200 hover:border-slate-300'
                }`}
              >
                <Briefcase className="h-5 w-5 shrink-0 text-indigo-600" />
                <div>
                  <div className="text-sm font-semibold">Nhà tuyển dụng</div>
                  <div className="text-xs text-slate-500">Đăng tin &amp; tìm nhân sự</div>
                </div>
              </button>
            </div>
          </div>

          <div>
            <label className="mb-1 block text-sm font-medium text-slate-700">Email</label>
            <input
              type="email"
              required
              placeholder="ban@example.com"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-500/20"
            />
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-sm font-medium text-slate-700">Mật khẩu</label>
              <input
                type="password"
                required
                minLength={8}
                placeholder="Tối thiểu 8 ký tự"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                className="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-500/20"
              />
            </div>

            <div>
              <label className="mb-1 block text-sm font-medium text-slate-700">
                Nhập lại mật khẩu
              </label>
              <input
                type="password"
                required
                minLength={8}
                placeholder="Nhập lại mật khẩu"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                className="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-500/20"
              />
            </div>
          </div>

          <label className="flex cursor-pointer items-start gap-3 rounded-xl border border-slate-200 bg-slate-50 p-3.5 text-xs leading-relaxed text-slate-700">
            <input
              type="checkbox"
              checked={consent}
              onChange={(e) => setConsent(e.target.checked)}
              className="mt-0.5 h-4 w-4 rounded border-slate-300 text-indigo-600 focus:ring-indigo-500"
            />
            <span className="flex-1">
              <span className="inline-flex items-center gap-1 font-semibold text-slate-900">
                <ShieldCheck className="h-3.5 w-3.5 text-indigo-600" />
                Đồng ý xử lý dữ liệu cá nhân (Nghị định 13/2023/NĐ-CP)
              </span>
              <span className="mt-0.5 block text-slate-600">
                Tôi đồng ý cho phép hệ thống lưu trữ và phân tích CV/hồ sơ để gợi ý việc làm phù
                hợp. Tôi có thể rút đồng ý và xóa dữ liệu bất kỳ lúc nào.
              </span>
            </span>
          </label>

          <button
            type="submit"
            disabled={submitting}
            className="flex w-full items-center justify-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
          >
            <CheckCircle2 className="h-4 w-4" />
            {submitting ? 'Đang tạo tài khoản...' : 'Đăng ký'}
          </button>
        </form>

        <p className="mt-5 text-center text-sm text-slate-600">
          Đã có tài khoản?{' '}
          <Link to="/login" className="font-semibold text-indigo-600 hover:underline">
            Đăng nhập ngay
          </Link>
        </p>
      </div>
    </div>
  );
}

