import { useCallback, useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertTriangle, ArrowRight, Eye, EyeOff, Save, ShieldAlert, Trash2 } from 'lucide-react';
import { ApiClientError, apiClient } from '../../lib/apiClient';
import { PROFILE_STATUS_META, WORK_TYPE_LABELS } from '../../lib/format';
import { useAuth } from '../../contexts/authContext';
import { useToast } from '../../contexts/toastContext';
import type { HoSoResponse, MessageResponse, WorkType } from '../../types/api';
import { LoadingSpinner, Modal, PageHeader, StatusBadge } from '../../components/UiPrimitives';

export function CandidateProfilePage() {
  const { user } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();

  const [loading, setLoading] = useState(true);
  const [exists, setExists] = useState(false);
  const [profile, setProfile] = useState<HoSoResponse | null>(null);

  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState(user?.email ?? '');
  const [phone, setPhone] = useState('');
  const [location, setLocation] = useState('');
  const [desiredPosition, setDesiredPosition] = useState('');
  const [workType, setWorkType] = useState<WorkType>('FULLTIME');
  const [desiredSalaryMin, setDesiredSalaryMin] = useState('');
  const [desiredSalaryMax, setDesiredSalaryMax] = useState('');
  const [visibilityFlag, setVisibilityFlag] = useState(false);

  const [saving, setSaving] = useState(false);
  const [togglingVisibility, setTogglingVisibility] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [deleteModalOpen, setDeleteModalOpen] = useState(false);
  const [deletingData, setDeletingData] = useState(false);

  const loadProfile = useCallback(async () => {
    setLoading(true);
    try {
      const data = await apiClient.get<HoSoResponse>('/api/v1/candidates/me/profile');
      setExists(true);
      setProfile(data);
      setFullName(data.fullName ?? '');
      setEmail(data.email ?? user?.email ?? '');
      setPhone(data.phone ?? '');
      setLocation(data.location ?? '');
      setDesiredPosition(data.desiredPosition ?? '');
      setWorkType(data.workType ?? 'FULLTIME');
      setDesiredSalaryMin(data.desiredSalaryMin != null ? String(data.desiredSalaryMin) : '');
      setDesiredSalaryMax(data.desiredSalaryMax != null ? String(data.desiredSalaryMax) : '');
      setVisibilityFlag(Boolean(data.visibilityFlag));
    } catch (err) {
      if (err instanceof ApiClientError && err.code === 'HOSO_NOT_FOUND') {
        setExists(false);
        setProfile(null);
        setEmail(user?.email ?? '');
      } else {
        showToast(
          'error',
          err instanceof ApiClientError ? err.userMessage : 'Không tải được hồ sơ cá nhân.'
        );
      }
    } finally {
      setLoading(false);
    }
  }, [showToast, user?.email]);

  useEffect(() => {
    void loadProfile();
  }, [loadProfile]);

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setError(null);

    if (!fullName.trim()) {
      setError('Vui lòng nhập họ tên.');
      return;
    }
    const minSal = desiredSalaryMin.trim() === '' ? null : Number(desiredSalaryMin);
    const maxSal = desiredSalaryMax.trim() === '' ? null : Number(desiredSalaryMax);
    if ((minSal != null && minSal < 0) || (maxSal != null && maxSal < 0)) {
      setError('Mức lương không được là số âm.');
      return;
    }
    if (minSal != null && maxSal != null && minSal > maxSal) {
      setError('Mức lương tối thiểu không được lớn hơn mức lương tối đa.');
      return;
    }

    setSaving(true);
    try {
      const basePayload = {
        fullName: fullName.trim(),
        email: email.trim() || null,
        phone: phone.trim() || null,
        location: location.trim() || null,
        desiredPosition: desiredPosition.trim() || null,
        desiredSalaryMin: minSal,
        desiredSalaryMax: maxSal,
        workType,
      };

      const saved = exists
        ? await apiClient.put<HoSoResponse>('/api/v1/candidates/me/profile', {
            ...basePayload,
            visibilityFlag,
          })
        : await apiClient.post<HoSoResponse>('/api/v1/candidates/me/profile', basePayload);

      setExists(true);
      setProfile(saved);
      setVisibilityFlag(Boolean(saved.visibilityFlag));
      showToast(
        'success',
        exists ? 'Đã cập nhật hồ sơ cá nhân.' : 'Đã tạo hồ sơ cá nhân. Bạn có thể tải CV ngay.'
      );
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError(err.userMessage);
      } else {
        setError('Không thể lưu hồ sơ cá nhân.');
      }
    } finally {
      setSaving(false);
    }
  };

  const handleToggleVisibility = async () => {
    if (!exists) return;
    const nextValue = !visibilityFlag;
    setTogglingVisibility(true);
    try {
      const updated = await apiClient.put<HoSoResponse>('/api/v1/candidates/me/visibility', {
        visibilityFlag: nextValue,
      });
      setProfile(updated);
      setVisibilityFlag(Boolean(updated.visibilityFlag));
      showToast(
        'success',
        nextValue
          ? 'Đã bật hiển thị hồ sơ cho nhà tuyển dụng.'
          : 'Đã tắt hiển thị hồ sơ. Nhà tuyển dụng không còn thấy hồ sơ trong danh sách gợi ý.'
      );
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không thể đổi trạng thái hiển thị.'
      );
    } finally {
      setTogglingVisibility(false);
    }
  };

  const handleDeletePersonalData = async () => {
    setDeletingData(true);
    try {
      const res = await apiClient.del<MessageResponse>('/api/v1/candidates/me');
      showToast('success', res?.message || 'Đã rút đồng ý và xóa dữ liệu cá nhân.');
      setDeleteModalOpen(false);
      navigate('/');
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không thể xóa dữ liệu cá nhân.'
      );
    } finally {
      setDeletingData(false);
    }
  };

  if (loading) {
    return <LoadingSpinner label="Đang tải hồ sơ cá nhân..." />;
  }

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <PageHeader
        title="Hồ sơ"
        highlight="cá nhân"
        subtitle="Cập nhật thông tin liên hệ và kỳ vọng công việc để hệ thống gợi ý chính xác hơn."
        actions={
          profile && (
            <StatusBadge
              label={PROFILE_STATUS_META[profile.profileStatus].label}
              className={PROFILE_STATUS_META[profile.profileStatus].className}
            />
          )
        }
      />

      {/* Công tắc bật/tắt hiển thị */}
      <div className="ui-card flex flex-wrap items-center justify-between gap-4 p-5">
        <div className="flex items-start gap-3.5">
          <div
            className={`mt-0.5 flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl ${
              visibilityFlag
                ? 'bg-emerald-50 text-emerald-600 ring-1 ring-emerald-200'
                : 'bg-[#F4F1FF] text-[#7F7996]'
            }`}
          >
            {visibilityFlag ? <Eye className="h-5 w-5" /> : <EyeOff className="h-5 w-5" />}
          </div>
          <div>
            <h2 className="text-sm font-bold text-[#17112B]">Cho nhà tuyển dụng xem hồ sơ</h2>
            <p className="mt-0.5 text-xs text-[#6E6887]">
              {exists
                ? 'Thay đổi được lưu ngay lập tức. Khi tắt, hồ sơ sẽ ẩn khỏi danh sách gợi ý ứng viên.'
                : 'Tạo hồ sơ trước để bật tính năng cho phép nhà tuyển dụng tìm thấy bạn.'}
            </p>
          </div>
        </div>

        <button
          type="button"
          role="switch"
          aria-checked={visibilityFlag}
          disabled={!exists || togglingVisibility}
          onClick={handleToggleVisibility}
          className={`relative inline-flex h-7 w-12 shrink-0 cursor-pointer items-center rounded-full transition-colors disabled:cursor-not-allowed disabled:opacity-50 ${
            visibilityFlag ? 'bg-[#6D4AFF]' : 'bg-[#D6D0EB]'
          }`}
        >
          <span
            className={`inline-block h-5 w-5 transform rounded-full bg-white shadow transition-transform ${
              visibilityFlag ? 'translate-x-6' : 'translate-x-1'
            }`}
          />
        </button>
      </div>

      {/* Form hồ sơ cá nhân */}
      <form onSubmit={handleSubmit} className="ui-card space-y-5 p-6">
        {error && (
          <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
            {error}
          </div>
        )}

        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <label className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
              Họ và tên <span className="text-rose-600">*</span>
            </label>
            <input
              type="text"
              required
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              placeholder="Nguyễn Văn A"
              className="ui-input px-3.5 py-2.5 text-sm"
            />
          </div>

          <div>
            <label className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
              Email liên hệ
            </label>
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="ui-input px-3.5 py-2.5 text-sm"
            />
          </div>

          <div>
            <label className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
              Số điện thoại
            </label>
            <input
              type="text"
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              placeholder="0901234567"
              className="ui-input px-3.5 py-2.5 text-sm"
            />
          </div>

          <div>
            <label className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
              Địa điểm làm việc mong muốn
            </label>
            <input
              type="text"
              value={location}
              onChange={(e) => setLocation(e.target.value)}
              placeholder="Hà Nội / TP.HCM / Đà Nẵng"
              className="ui-input px-3.5 py-2.5 text-sm"
            />
          </div>

          <div>
            <label className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
              Vị trí mong muốn
            </label>
            <input
              type="text"
              value={desiredPosition}
              onChange={(e) => setDesiredPosition(e.target.value)}
              placeholder="Backend Developer (Java)"
              className="ui-input px-3.5 py-2.5 text-sm"
            />
          </div>

          <div>
            <label className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
              Hình thức làm việc
            </label>
            <select
              value={workType}
              onChange={(e) => setWorkType(e.target.value as WorkType)}
              className="ui-input px-3.5 py-2.5 text-sm"
            >
              {(Object.keys(WORK_TYPE_LABELS) as WorkType[]).map((wt) => (
                <option key={wt} value={wt}>
                  {WORK_TYPE_LABELS[wt]}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
              Lương mong muốn tối thiểu (VNĐ)
            </label>
            <input
              type="number"
              min={0}
              step={500000}
              value={desiredSalaryMin}
              onChange={(e) => setDesiredSalaryMin(e.target.value)}
              placeholder="15000000"
              className="ui-input px-3.5 py-2.5 text-sm"
            />
          </div>

          <div>
            <label className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
              Lương mong muốn tối đa (VNĐ)
            </label>
            <input
              type="number"
              min={0}
              step={500000}
              value={desiredSalaryMax}
              onChange={(e) => setDesiredSalaryMax(e.target.value)}
              placeholder="30000000"
              className="ui-input px-3.5 py-2.5 text-sm"
            />
          </div>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-[#F2EFFA] pt-4">
          <Link
            to="/candidate/cvs"
            className="inline-flex items-center gap-1.5 text-sm font-bold text-[#6D4AFF] hover:text-[#4A28CC]"
          >
            Đi tới Quản lý CV &amp; Xác nhận hồ sơ
            <ArrowRight className="h-4 w-4" />
          </Link>
          <button
            type="submit"
            disabled={saving}
            className="ui-btn-primary inline-flex items-center gap-2 rounded-xl px-5 py-2.5 text-sm font-bold disabled:opacity-60"
          >
            <Save className="h-4 w-4" />
            {saving ? 'Đang lưu...' : exists ? 'Lưu hồ sơ' : 'Tạo hồ sơ'}
          </button>
        </div>
      </form>

      {/* Quyền riêng tư NFR-06 */}
      {exists && (
        <div className="rounded-2xl border border-rose-200/80 bg-rose-50/60 p-6">
          <div className="flex flex-wrap items-start justify-between gap-4">
            <div className="flex items-start gap-3">
              <ShieldAlert className="mt-0.5 h-5 w-5 shrink-0 text-rose-600" />
              <div>
                <h3 className="text-sm font-bold text-rose-950">
                  Quyền riêng tư (Nghị định 13/2023/NĐ-CP)
                </h3>
                <p className="mt-1 text-xs leading-relaxed text-rose-900/80">
                  Bạn có thể rút đồng ý xử lý dữ liệu cá nhân. Hệ thống sẽ xóa mềm hồ sơ &amp; CV,
                  xóa ngay kỹ năng/kinh nghiệm/học vấn trích xuất, vector gợi ý và ẩn khỏi mọi nhà
                  tuyển dụng. Tệp CV vật lý sẽ được dọn sạch sau 30 ngày.
                </p>
              </div>
            </div>
            <button
              type="button"
              onClick={() => setDeleteModalOpen(true)}
              className="inline-flex items-center gap-1.5 rounded-xl border border-rose-300 bg-white px-4 py-2 text-xs font-bold text-rose-700 hover:bg-rose-100"
            >
              <Trash2 className="h-4 w-4" />
              Rút đồng ý &amp; Xóa dữ liệu cá nhân
            </button>
          </div>
        </div>
      )}

      <Modal
        open={deleteModalOpen}
        title="Xác nhận rút đồng ý & xóa dữ liệu"
        onClose={() => setDeleteModalOpen(false)}
        maxWidth="max-w-md"
      >
        <div className="space-y-4 text-sm text-[#4E4866]">
          <div className="flex items-start gap-2.5 rounded-2xl border border-amber-200 bg-amber-50 p-3.5 text-amber-900">
            <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0" />
            <p>
              Hành động này sẽ xóa toàn bộ kỹ năng, kinh nghiệm, học vấn, vector gợi ý và ẩn hồ sơ
              của bạn ngay lập tức. Bạn chắc chắn muốn tiếp tục?
            </p>
          </div>
          <div className="flex justify-end gap-2.5">
            <button
              type="button"
              onClick={() => setDeleteModalOpen(false)}
              className="rounded-xl border border-[#E2DDF4] bg-white px-4 py-2 text-sm font-semibold text-[#4E4866] hover:bg-[#F4F1FF]"
            >
              Hủy
            </button>
            <button
              type="button"
              disabled={deletingData}
              onClick={handleDeletePersonalData}
              className="rounded-xl bg-rose-600 px-4 py-2 text-sm font-bold text-white hover:bg-rose-700 disabled:opacity-60"
            >
              {deletingData ? 'Đang xóa...' : 'Xác nhận xóa dữ liệu'}
            </button>
          </div>
        </div>
      </Modal>
    </div>
  );
}
