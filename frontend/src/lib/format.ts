import type {
  AccountStatus,
  ApplicationStatus,
  JobLevel,
  JobStatus,
  ProfileStatus,
  Role,
  WorkType,
} from '../types/api';

export function formatSalary(min: number | null | undefined, max: number | null | undefined): string {
  const fmt = (value: number) => `${(value / 1_000_000).toLocaleString('vi-VN', { maximumFractionDigits: 1 })} triệu`;
  if (min != null && max != null && min > 0 && max > 0) {
    return `${fmt(min)} - ${fmt(max)}`;
  }
  if (min != null && min > 0) {
    return `Từ ${fmt(min)}`;
  }
  if (max != null && max > 0) {
    return `Đến ${fmt(max)}`;
  }
  return 'Thỏa thuận';
}

export function formatDate(value: string | null | undefined): string {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return value;
  }
  return date.toLocaleDateString('vi-VN');
}

export function formatDateTime(value: string | null | undefined): string {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return value;
  }
  return date.toLocaleString('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export const WORK_TYPE_LABELS: Record<WorkType, string> = {
  FULLTIME: 'Toàn thời gian',
  PARTTIME: 'Bán thời gian',
  REMOTE: 'Làm từ xa (Remote)',
  INTERNSHIP: 'Thực tập',
};

export function labelWorkType(workType: string | null | undefined): string {
  if (!workType) return 'Không rõ';
  return WORK_TYPE_LABELS[workType as WorkType] ?? workType;
}

export const JOB_LEVEL_LABELS: Record<JobLevel, string> = {
  INTERN: 'Thực tập sinh',
  JUNIOR: 'Junior / Nhân viên',
  MID: 'Middle',
  SENIOR: 'Senior',
  LEAD: 'Trưởng nhóm / Lead',
};

export function labelJobLevel(level: string | null | undefined): string {
  if (!level) return 'Không yêu cầu';
  return JOB_LEVEL_LABELS[level as JobLevel] ?? level;
}

export const JOB_STATUS_META: Record<JobStatus, { label: string; className: string }> = {
  DRAFT: { label: 'Bản nháp', className: 'bg-slate-100 text-slate-700 border-slate-200' },
  PENDING: { label: 'Chờ duyệt', className: 'bg-amber-50 text-amber-800 border-amber-200' },
  APPROVED: { label: 'Đã duyệt', className: 'bg-emerald-50 text-emerald-700 border-emerald-200' },
  REJECTED: { label: 'Bị từ chối', className: 'bg-rose-50 text-rose-700 border-rose-200' },
  CLOSED: { label: 'Đã đóng', className: 'bg-slate-200 text-slate-700 border-slate-300' },
};

export const APPLICATION_STATUS_META: Record<ApplicationStatus, { label: string; className: string }> = {
  SUBMITTED: { label: 'Đã nộp', className: 'bg-sky-50 text-sky-700 border-sky-200' },
  VIEWED: { label: 'Đã xem', className: 'bg-indigo-50 text-indigo-700 border-indigo-200' },
  INTERVIEW: { label: 'Mời phỏng vấn', className: 'bg-amber-50 text-amber-800 border-amber-200' },
  HIRED: { label: 'Đã nhận', className: 'bg-emerald-50 text-emerald-700 border-emerald-200' },
  REJECTED: { label: 'Từ chối', className: 'bg-rose-50 text-rose-700 border-rose-200' },
  WITHDRAWN: { label: 'Đã rút', className: 'bg-slate-100 text-slate-600 border-slate-200' },
};

export const PROFILE_STATUS_META: Record<ProfileStatus, { label: string; className: string }> = {
  NO_CV: { label: 'Chưa có CV', className: 'bg-slate-100 text-slate-700 border-slate-200' },
  PENDING_CONFIRM: { label: 'Chờ xác nhận', className: 'bg-amber-50 text-amber-800 border-amber-200' },
  CONFIRMED: { label: 'Đã xác nhận', className: 'bg-emerald-50 text-emerald-700 border-emerald-200' },
};

export const ROLE_LABELS: Record<Role, string> = {
  CANDIDATE: 'Ứng viên',
  EMPLOYER: 'Nhà tuyển dụng',
  ADMIN: 'Quản trị viên',
};

export const ACCOUNT_STATUS_META: Record<AccountStatus, { label: string; className: string }> = {
  UNVERIFIED: { label: 'Chưa xác thực', className: 'bg-amber-50 text-amber-800 border-amber-200' },
  ACTIVE: { label: 'Hoạt động', className: 'bg-emerald-50 text-emerald-700 border-emerald-200' },
  LOCKED: { label: 'Đã khóa', className: 'bg-rose-50 text-rose-700 border-rose-200' },
};

export const VALID_EMPLOYER_TRANSITIONS: Record<ApplicationStatus, ApplicationStatus[]> = {
  SUBMITTED: ['VIEWED', 'REJECTED'],
  VIEWED: ['INTERVIEW', 'REJECTED'],
  INTERVIEW: ['HIRED', 'REJECTED'],
  HIRED: [],
  REJECTED: [],
  WITHDRAWN: [],
};

