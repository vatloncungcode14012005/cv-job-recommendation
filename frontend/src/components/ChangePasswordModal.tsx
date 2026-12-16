import { useState } from 'react';
import type { FormEvent } from 'react';
import { ApiClientError, apiClient } from '../lib/apiClient';
import { useToast } from '../contexts/toastContext';
import type { MessageResponse } from '../types/api';
import { Modal } from './UiPrimitives';

export function ChangePasswordModal({
  open,
  onClose,
}: {
  open: boolean;
  onClose: () => void;
}) {
  const { showToast } = useToast();
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleClose = () => {
    setCurrentPassword('');
    setNewPassword('');
    setConfirmPassword('');
    setError(null);
    onClose();
  };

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
      const response = await apiClient.put<MessageResponse>('/api/v1/auth/password', {
        currentPassword,
        newPassword,
        confirmPassword,
      });
      showToast('success', response.message || 'Đổi mật khẩu thành công.');
      handleClose();
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError(err.userMessage);
      } else {
        setError('Không thể đổi mật khẩu. Vui lòng thử lại.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal open={open} title="Đổi mật khẩu" onClose={handleClose} maxWidth="max-w-md">
      <form onSubmit={handleSubmit} className="space-y-4">
        {error && (
          <div className="rounded-xl border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-sm text-rose-700">
            {error}
          </div>
        )}
        <div>
          <label className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
            Mật khẩu hiện tại
          </label>
          <input
            type="password"
            required
            value={currentPassword}
            onChange={(e) => setCurrentPassword(e.target.value)}
            className="ui-input px-3.5 py-2.5 text-sm"
          />
        </div>
        <div>
          <label className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
            Mật khẩu mới (tối thiểu 8 ký tự)
          </label>
          <input
            type="password"
            required
            minLength={8}
            value={newPassword}
            onChange={(e) => setNewPassword(e.target.value)}
            className="ui-input px-3.5 py-2.5 text-sm"
          />
        </div>
        <div>
          <label className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
            Xác nhận mật khẩu mới
          </label>
          <input
            type="password"
            required
            minLength={8}
            value={confirmPassword}
            onChange={(e) => setConfirmPassword(e.target.value)}
            className="ui-input px-3.5 py-2.5 text-sm"
          />
        </div>
        <div className="flex justify-end gap-2.5 pt-2">
          <button
            type="button"
            onClick={handleClose}
            className="rounded-xl border border-[#E2DDF4] bg-white px-4 py-2 text-sm font-semibold text-[#4E4866] hover:bg-[#F4F1FF]"
          >
            Hủy
          </button>
          <button
            type="submit"
            disabled={submitting}
            className="ui-btn-primary rounded-xl px-4 py-2 text-sm font-semibold disabled:opacity-60"
          >
            {submitting ? 'Đang lưu...' : 'Cập nhật mật khẩu'}
          </button>
        </div>
      </form>
    </Modal>
  );
}

