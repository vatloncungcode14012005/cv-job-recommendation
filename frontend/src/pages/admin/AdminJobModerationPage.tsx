import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  AlertTriangle,
  ArrowUpDown,
  Building2,
  Calendar,
  CheckCircle2,
  Eye,
  Filter,
  MapPin,
  Search,
  XCircle,
} from 'lucide-react';
import { ApiClientError, apiClient } from '../../lib/apiClient';
import {
  JOB_STATUS_META,
  formatDate,
  formatDateTime,
  formatSalary,
  labelJobLevel,
  labelWorkType,
} from '../../lib/format';
import { useToast } from '../../contexts/toastContext';
import { LoadingSpinner, Modal, Pagination, StatusBadge } from '../../components/UiPrimitives';
import type {
  AdminJobDecisionResponse,
  AdminJobDetail,
  AdminPendingJobItem,
  JobStatus,
  PageResponse,
} from '../../types/api';

const STATUS_FILTER_OPTIONS: Array<{ value: 'ALL' | JobStatus; label: string }> = [
  { value: 'PENDING', label: 'Chờ duyệt' },
  { value: 'APPROVED', label: 'Đã duyệt' },
  { value: 'REJECTED', label: 'Bị từ chối' },
  { value: 'DRAFT', label: 'Bản nháp' },
  { value: 'CLOSED', label: 'Đã đóng' },
  { value: 'ALL', label: 'Tất cả trạng thái' },
];

function defaultDeadlinePlus30Days(): string {
  const date = new Date();
  date.setDate(date.getDate() + 30);
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

export function AdminJobModerationPage() {
  const { showToast } = useToast();

  const [statusFilter, setStatusFilter] = useState<'ALL' | JobStatus>('PENDING');
  const [searchKeyword, setSearchKeyword] = useState('');
  const [sortOrder, setSortOrder] = useState<'newest' | 'oldest'>('newest');
  const [page, setPage] = useState(0);
  const [data, setData] = useState<PageResponse<AdminPendingJobItem> | null>(null);
  const [loading, setLoading] = useState(true);

  const [detailOpen, setDetailOpen] = useState(false);
  const [detailLoading, setDetailLoading] = useState(false);
  const [selectedJob, setSelectedJob] = useState<AdminJobDetail | null>(null);
  const [approveDeadline, setApproveDeadline] = useState(defaultDeadlinePlus30Days);
  const [rejectReason, setRejectReason] = useState('');
  const [submittingDecision, setSubmittingDecision] = useState(false);

  const loadJobs = useCallback(async () => {
    setLoading(true);
    try {
      const params = new URLSearchParams({
        page: String(page),
        size: '20',
      });
      if (statusFilter !== 'ALL') {
        params.set('status', statusFilter);
      }
      const res = await apiClient.get<PageResponse<AdminPendingJobItem>>(
        `/api/v1/admin/jobs?${params.toString()}`
      );
      setData(res);
    } catch (error) {
      const msg = error instanceof ApiClientError ? error.userMessage : 'Không tải được danh sách tin cần duyệt.';
      showToast('error', msg);
    } finally {
      setLoading(false);
    }
  }, [page, statusFilter, showToast]);

  useEffect(() => {
    void loadJobs();
  }, [loadJobs]);

  const filteredItems = useMemo(() => {
    const items = [...(data?.items ?? [])];
    const keyword = searchKeyword.trim().toLowerCase();
    const filtered = keyword
      ? items.filter(
          (item) =>
            item.title.toLowerCase().includes(keyword) ||
            item.companyName.toLowerCase().includes(keyword) ||
            (item.location ?? '').toLowerCase().includes(keyword)
        )
      : items;

    filtered.sort((a, b) => {
      const timeA = a.submittedAt ? new Date(a.submittedAt).getTime() : 0;
      const timeB = b.submittedAt ? new Date(b.submittedAt).getTime() : 0;
      return sortOrder === 'newest' ? timeB - timeA : timeA - timeB;
    });

    return filtered;
  }, [data, searchKeyword, sortOrder]);

  const openJobDetail = async (jobId: number) => {
    setDetailOpen(true);
    setDetailLoading(true);
    setSelectedJob(null);
    setApproveDeadline(defaultDeadlinePlus30Days());
    setRejectReason('');
    try {
      const detail = await apiClient.get<AdminJobDetail>(`/api/v1/admin/jobs/${jobId}`);
      setSelectedJob(detail);
      if (detail.deadline) {
        setApproveDeadline(detail.deadline.slice(0, 10));
      }
    } catch (error) {
      const msg = error instanceof ApiClientError ? error.userMessage : 'Không tải được chi tiết tin tuyển dụng.';
      showToast('error', msg);
      setDetailOpen(false);
    } finally {
      setDetailLoading(false);
    }
  };

  const handleApprove = async () => {
    if (!selectedJob) return;
    setSubmittingDecision(true);
    try {
      const body = approveDeadline.trim() ? { deadline: approveDeadline.trim() } : {};
      const res = await apiClient.post<AdminJobDecisionResponse>(
        `/api/v1/admin/jobs/${selectedJob.jobId}/approve`,
        body
      );
      showToast('success', `Đã duyệt tin #${res.jobId}. Hạn nộp: ${formatDate(res.deadline)}.`);
      setDetailOpen(false);
      await loadJobs();
    } catch (error) {
      const msg = error instanceof ApiClientError ? error.userMessage : 'Không thể duyệt tin tuyển dụng.';
      showToast('error', msg);
    } finally {
      setSubmittingDecision(false);
    }
  };

  const handleReject = async () => {
    if (!selectedJob) return;
    const trimmedReason = rejectReason.trim();
    if (!trimmedReason) {
      showToast('warning', 'Vui lòng nhập lý do từ chối tin tuyển dụng.');
      return;
    }
    setSubmittingDecision(true);
    try {
      const res = await apiClient.post<AdminJobDecisionResponse>(
        `/api/v1/admin/jobs/${selectedJob.jobId}/reject`,
        { reason: trimmedReason }
      );
      showToast('success', `Đã từ chối tin #${res.jobId}.`);
      setDetailOpen(false);
      await loadJobs();
    } catch (error) {
      const msg = error instanceof ApiClientError ? error.userMessage : 'Không thể từ chối tin tuyển dụng.';
      showToast('error', msg);
    } finally {
      setSubmittingDecision(false);
    }
  };

  const warnings = useMemo(() => {
    if (!selectedJob) return [];
    const list: string[] = [];
    if (!selectedJob.skills || selectedJob.skills.length === 0) {
      list.push('Tin chưa gắn kỹ năng chuẩn hóa từ danh mục — AI sẽ dựa chủ yếu vào văn bản mô tả.');
    }
    const descLen = (selectedJob.description ?? '').trim().length;
    if (descLen < 80) {
      list.push(`Mô tả công việc còn ngắn (${descLen} ký tự < 80 ký tự) — nên kiểm tra chất lượng trước khi duyệt.`);
    }
    if (!selectedJob.industryId) {
      list.push('Tin chưa chọn ngành nghề.');
    }
    return list;
  }, [selectedJob]);

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">M-A1 · Kiểm duyệt tin tuyển dụng</h1>
          <p className="mt-1 text-sm text-slate-600">
            Xem toàn văn tin tuyển dụng, kiểm tra cảnh báo chất lượng và thực hiện duyệt hoặc từ chối.
          </p>
        </div>
      </div>

      {/* Filters & Search */}
      <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs">
        <div className="grid gap-3 md:grid-cols-12">
          <div className="relative md:col-span-5">
            <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-slate-400" />
            <input
              type="text"
              value={searchKeyword}
              onChange={(e) => setSearchKeyword(e.target.value)}
              placeholder="Lọc nhanh theo tiêu đề, công ty, địa điểm..."
              className="w-full rounded-xl border border-slate-300 bg-white py-2 pr-3 pl-9 text-sm text-slate-900 placeholder:text-slate-400 focus:border-indigo-500 focus:ring-2 focus:ring-indigo-100 focus:outline-none"
            />
          </div>

          <div className="flex items-center gap-2 md:col-span-4">
            <Filter className="h-4 w-4 shrink-0 text-slate-400" />
            <select
              value={statusFilter}
              onChange={(e) => {
                setStatusFilter(e.target.value as 'ALL' | JobStatus);
                setPage(0);
              }}
              className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-800 focus:border-indigo-500 focus:ring-2 focus:ring-indigo-100 focus:outline-none"
            >
              {STATUS_FILTER_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
          </div>

          <div className="md:col-span-3">
            <button
              type="button"
              onClick={() => setSortOrder((prev) => (prev === 'newest' ? 'oldest' : 'newest'))}
              className="inline-flex w-full items-center justify-center gap-2 rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              <ArrowUpDown className="h-4 w-4 text-slate-500" />
              {sortOrder === 'newest' ? 'Gửi mới nhất' : 'Gửi cũ nhất'}
            </button>
          </div>
        </div>
      </div>

      {/* Table */}
      <div className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-xs">
        {loading ? (
          <LoadingSpinner label="Đang tải danh sách tin tuyển dụng..." />
        ) : filteredItems.length === 0 ? (
          <div className="px-6 py-12 text-center">
            <p className="text-sm font-medium text-slate-700">Không có tin tuyển dụng nào phù hợp bộ lọc.</p>
            <p className="mt-1 text-xs text-slate-500">Thử đổi trạng thái lọc hoặc xóa từ khóa tìm kiếm.</p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs font-semibold tracking-wide text-slate-600 uppercase">
                <tr>
                  <th className="px-4 py-3">Tin tuyển dụng</th>
                  <th className="px-4 py-3">Công ty & Ngành</th>
                  <th className="px-4 py-3">Địa điểm / Hình thức</th>
                  <th className="px-4 py-3">Ngày gửi duyệt</th>
                  <th className="px-4 py-3">Hạn nộp</th>
                  <th className="px-4 py-3 text-right">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 bg-white">
                {filteredItems.map((job) => (
                  <tr key={job.jobId} className="hover:bg-slate-50/70">
                    <td className="px-4 py-3.5">
                      <div className="font-semibold text-slate-900">{job.title}</div>
                      <div className="mt-0.5 text-xs text-slate-500">
                        ID #{job.jobId} · {labelJobLevel(job.jobLevel)}
                      </div>
                    </td>
                    <td className="px-4 py-3.5">
                      <div className="font-medium text-slate-800">{job.companyName}</div>
                      <div className="mt-0.5 text-xs text-slate-500">{job.industryName ?? 'Chưa gắn ngành'}</div>
                    </td>
                    <td className="px-4 py-3.5 text-slate-600">
                      <div>{job.location || 'Chưa rõ'}</div>
                      <div className="mt-0.5 text-xs text-slate-500">{labelWorkType(job.workType)}</div>
                    </td>
                    <td className="px-4 py-3.5 text-slate-600">{formatDateTime(job.submittedAt)}</td>
                    <td className="px-4 py-3.5 text-slate-600">{formatDate(job.deadline)}</td>
                    <td className="px-4 py-3.5 text-right">
                      <button
                        type="button"
                        onClick={() => void openJobDetail(job.jobId)}
                        className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-50 px-3 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
                      >
                        <Eye className="h-3.5 w-3.5" />
                        Xem & Duyệt
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {data && (
          <div className="px-4 pb-4">
            <Pagination
              page={data.page}
              totalPages={data.totalPages}
              totalItems={data.totalItems}
              onPageChange={(next) => setPage(next)}
            />
          </div>
        )}
      </div>

      {/* Full Job Moderation Modal */}
      <Modal
        open={detailOpen}
        title={selectedJob ? `Kiểm duyệt tin #${selectedJob.jobId}` : 'Chi tiết tin tuyển dụng'}
        onClose={() => !submittingDecision && setDetailOpen(false)}
        maxWidth="max-w-3xl"
      >
        {detailLoading || !selectedJob ? (
          <LoadingSpinner label="Đang tải toàn văn tin tuyển dụng..." />
        ) : (
          <div className="space-y-5">
            {/* Header & status */}
            <div className="flex flex-wrap items-start justify-between gap-3 border-b border-slate-200 pb-4">
              <div>
                <h4 className="text-xl font-bold text-slate-900">{selectedJob.title}</h4>
                <div className="mt-1.5 flex flex-wrap items-center gap-3 text-sm text-slate-600">
                  <span className="inline-flex items-center gap-1 font-medium text-slate-800">
                    <Building2 className="h-4 w-4 text-slate-400" />
                    {selectedJob.company.name}
                  </span>
                  <span className="inline-flex items-center gap-1">
                    <MapPin className="h-4 w-4 text-slate-400" />
                    {selectedJob.location || 'Không rõ'}
                  </span>
                  <span className="inline-flex items-center gap-1">
                    <Calendar className="h-4 w-4 text-slate-400" />
                    Hạn hiện tại: {formatDate(selectedJob.deadline)}
                  </span>
                </div>
              </div>
              <StatusBadge
                label={JOB_STATUS_META[selectedJob.status].label}
                className={JOB_STATUS_META[selectedJob.status].className}
              />
            </div>

            {/* Quality Warnings */}
            {warnings.length > 0 && (
              <div className="rounded-xl border border-amber-200 bg-amber-50 p-4">
                <div className="flex items-start gap-2.5 text-amber-900">
                  <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0 text-amber-600" />
                  <div>
                    <p className="text-sm font-semibold">Cảnh báo chất lượng tin trước khi duyệt</p>
                    <ul className="mt-1.5 list-disc space-y-1 pl-4 text-xs text-amber-800">
                      {warnings.map((w) => (
                        <li key={w}>{w}</li>
                      ))}
                    </ul>
                  </div>
                </div>
              </div>
            )}

            {/* Existing Reject Reason */}
            {selectedJob.status === 'REJECTED' && selectedJob.rejectReason && (
              <div className="rounded-xl border border-rose-200 bg-rose-50 p-3.5 text-sm text-rose-800">
                <strong>Lý do đã từ chối:</strong> {selectedJob.rejectReason}
              </div>
            )}

            {/* Metadata grid */}
            <div className="grid gap-3 rounded-xl bg-slate-50 p-4 text-sm sm:grid-cols-2">
              <div>
                <span className="text-slate-500">Mức lương:</span>{' '}
                <strong className="text-slate-900">{formatSalary(selectedJob.salaryMin, selectedJob.salaryMax)}</strong>
              </div>
              <div>
                <span className="text-slate-500">Hình thức:</span>{' '}
                <strong className="text-slate-900">{labelWorkType(selectedJob.workType)}</strong>
              </div>
              <div>
                <span className="text-slate-500">Cấp bậc:</span>{' '}
                <strong className="text-slate-900">{labelJobLevel(selectedJob.jobLevel)}</strong>
              </div>
              <div>
                <span className="text-slate-500">Kinh nghiệm tối thiểu:</span>{' '}
                <strong className="text-slate-900">
                  {selectedJob.minExperience != null ? `${selectedJob.minExperience} năm` : 'Không yêu cầu'}
                </strong>
              </div>
              <div>
                <span className="text-slate-500">Ngành nghề:</span>{' '}
                <strong className="text-slate-900">{selectedJob.industryName || 'Chưa chọn'}</strong>
              </div>
              <div>
                <span className="text-slate-500">Quy mô công ty:</span>{' '}
                <strong className="text-slate-900">{selectedJob.company.companySize || 'Chưa rõ'}</strong>
              </div>
            </div>

            {/* Catalog Skills */}
            <div>
              <h5 className="text-sm font-semibold text-slate-900">Kỹ năng từ danh mục ({selectedJob.skills.length})</h5>
              {selectedJob.skills.length > 0 ? (
                <div className="mt-2 flex flex-wrap gap-2">
                  {selectedJob.skills.map((skill) => (
                    <span
                      key={skill.categoryId}
                      className="inline-flex items-center gap-1.5 rounded-full border border-indigo-200 bg-indigo-50 px-3 py-1 text-xs font-medium text-indigo-800"
                    >
                      {skill.name}
                      <span className="rounded-full bg-white px-1.5 py-0.5 text-[10px] font-semibold text-indigo-700">
                        Trọng số {skill.weight}
                      </span>
                    </span>
                  ))}
                </div>
              ) : (
                <p className="mt-1 text-xs text-slate-500">Không có kỹ năng danh mục được gắn.</p>
              )}
            </div>

            {/* Required skills text & description */}
            {selectedJob.requiredSkills && (
              <div>
                <h5 className="text-sm font-semibold text-slate-900">Yêu cầu kỹ năng (văn bản)</h5>
                <div className="mt-1.5 rounded-xl border border-slate-200 bg-white p-3.5 text-sm whitespace-pre-line text-slate-700">
                  {selectedJob.requiredSkills}
                </div>
              </div>
            )}

            <div>
              <h5 className="text-sm font-semibold text-slate-900">Mô tả công việc</h5>
              <div className="mt-1.5 max-h-60 overflow-y-auto rounded-xl border border-slate-200 bg-white p-3.5 text-sm whitespace-pre-line text-slate-700">
                {selectedJob.description || 'Không có mô tả.'}
              </div>
            </div>

            {/* Decision Box (available for PENDING jobs) */}
            {selectedJob.status === 'PENDING' ? (
              <div className="grid gap-4 border-t border-slate-200 pt-4 sm:grid-cols-2">
                <div className="rounded-xl border border-emerald-200 bg-emerald-50/50 p-4">
                  <h6 className="flex items-center gap-1.5 text-sm font-semibold text-emerald-900">
                    <CheckCircle2 className="h-4 w-4 text-emerald-600" />
                    Duyệt tin tuyển dụng
                  </h6>
                  <label className="mt-3 block text-xs font-medium text-slate-700">
                    Hạn nộp hồ sơ (mặc định +30 ngày)
                  </label>
                  <input
                    type="date"
                    value={approveDeadline}
                    onChange={(e) => setApproveDeadline(e.target.value)}
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm text-slate-900 focus:border-emerald-500 focus:outline-none"
                  />
                  <button
                    type="button"
                    disabled={submittingDecision}
                    onClick={() => void handleApprove()}
                    className="mt-3 inline-flex w-full items-center justify-center gap-1.5 rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
                  >
                    <CheckCircle2 className="h-4 w-4" />
                    {submittingDecision ? 'Đang xử lý...' : 'Duyệt & Kích hoạt phân tích AI'}
                  </button>
                </div>

                <div className="rounded-xl border border-rose-200 bg-rose-50/50 p-4">
                  <h6 className="flex items-center gap-1.5 text-sm font-semibold text-rose-900">
                    <XCircle className="h-4 w-4 text-rose-600" />
                    Từ chối tin tuyển dụng
                  </h6>
                  <label className="mt-3 block text-xs font-medium text-slate-700">
                    Lý do từ chối <span className="text-rose-600">*</span>
                  </label>
                  <textarea
                    rows={2}
                    value={rejectReason}
                    onChange={(e) => setRejectReason(e.target.value)}
                    placeholder="Nhập lý do rõ ràng để nhà tuyển dụng chỉnh sửa..."
                    className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm text-slate-900 focus:border-rose-500 focus:outline-none"
                  />
                  <button
                    type="button"
                    disabled={submittingDecision}
                    onClick={() => void handleReject()}
                    className="mt-2 inline-flex w-full items-center justify-center gap-1.5 rounded-xl bg-rose-600 px-4 py-2 text-sm font-semibold text-white hover:bg-rose-700 disabled:opacity-50"
                  >
                    <XCircle className="h-4 w-4" />
                    {submittingDecision ? 'Đang xử lý...' : 'Từ chối tin'}
                  </button>
                </div>
              </div>
            ) : (
              <div className="rounded-xl border border-slate-200 bg-slate-50 px-4 py-3 text-xs text-slate-600">
                Tin đang ở trạng thái <strong>{JOB_STATUS_META[selectedJob.status].label}</strong>. Chỉ các tin ở trạng thái{' '}
                <strong>Chờ duyệt</strong> mới có thể duyệt hoặc từ chối.
              </div>
            )}
          </div>
        )}
      </Modal>
    </div>
  );
}

