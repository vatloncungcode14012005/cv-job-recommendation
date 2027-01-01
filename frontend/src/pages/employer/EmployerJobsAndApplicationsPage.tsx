import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  AlertCircle,
  Briefcase,
  Download,
  Edit3,
  Eye,
  Lock,
  PlusCircle,
  Sparkles,
  Users,
} from 'lucide-react';
import { ApiClientError, apiClient, triggerBlobDownload } from '../../lib/apiClient';
import {
  APPLICATION_STATUS_META,
  formatDate,
  formatDateTime,
  formatSalary,
  JOB_STATUS_META,
  labelWorkType,
  VALID_EMPLOYER_TRANSITIONS,
} from '../../lib/format';
import { formatMsg11, UI_MESSAGES } from '../../lib/messages';
import { useToast } from '../../contexts/toastContext';
import type {
  ApplicationStatus,
  EmployerApplicationDetail,
  EmployerApplicationListItem,
  EmployerJobListItem,
  JobStatus,
  PageResponse,
  UpdateApplicationStatusResponse,
} from '../../types/api';
import { LoadingSpinner, Modal, PageHeader, Pagination, StatusBadge } from '../../components/UiPrimitives';

export function EmployerJobsAndApplicationsPage() {
  const [searchParams] = useSearchParams();
  const { showToast } = useToast();

  const [statusFilter, setStatusFilter] = useState<string>('');
  const [jobsPage, setJobsPage] = useState<PageResponse<EmployerJobListItem> | null>(null);
  const [loadingJobs, setLoadingJobs] = useState(true);

  const initialJobIdParam = searchParams.get('jobId');
  const [selectedJob, setSelectedJob] = useState<EmployerJobListItem | null>(null);

  const [appsPage, setAppsPage] = useState<PageResponse<EmployerApplicationListItem> | null>(null);
  const [loadingApps, setLoadingApps] = useState(false);

  const [detailModalOpen, setDetailModalOpen] = useState(false);
  const [loadingDetail, setLoadingDetail] = useState(false);
  const [appDetail, setAppDetail] = useState<EmployerApplicationDetail | null>(null);
  const [nextStatus, setNextStatus] = useState<ApplicationStatus | ''>('');
  const [statusNote, setStatusNote] = useState('');
  const [updatingStatus, setUpdatingStatus] = useState(false);
  const [closingJob, setClosingJob] = useState<EmployerJobListItem | null>(null);
  const [closingInProgress, setClosingInProgress] = useState(false);

  const fetchJobs = useCallback(
    async (page: number, status: string) => {
      setLoadingJobs(true);
      const params = new URLSearchParams({ page: String(page), size: '10' });
      if (status) params.set('status', status);
      try {
        const res = await apiClient.get<PageResponse<EmployerJobListItem>>(
          `/api/v1/employers/me/jobs?${params.toString()}`
        );
        setJobsPage(res);
        setSelectedJob((prev) => {
          if (initialJobIdParam) {
            const matched = res.items.find((j) => j.jobId === Number(initialJobIdParam));
            if (matched) return matched;
          }
          if (prev && res.items.some((j) => j.jobId === prev.jobId)) {
            return res.items.find((j) => j.jobId === prev.jobId) ?? prev;
          }
          return res.items[0] ?? null;
        });
      } catch (err) {
        if (err instanceof ApiClientError && err.code === 'TIN_COMPANY_REQUIRED') {
          setJobsPage({ items: [], page: 0, size: 10, totalItems: 0, totalPages: 0 });
        } else {
          showToast(
            'error',
            err instanceof ApiClientError ? err.userMessage : 'Không tải được danh sách tin.'
          );
        }
      } finally {
        setLoadingJobs(false);
      }
    },
    [initialJobIdParam, showToast]
  );

  const fetchApplications = useCallback(
    async (jobId: number, page: number) => {
      setLoadingApps(true);
      try {
        const res = await apiClient.get<PageResponse<EmployerApplicationListItem>>(
          `/api/v1/employers/me/jobs/${jobId}/applications?page=${page}&size=15`
        );
        setAppsPage(res);
      } catch (err) {
        showToast(
          'error',
          err instanceof ApiClientError ? err.userMessage : 'Không tải được hồ sơ ứng tuyển.'
        );
      } finally {
        setLoadingApps(false);
      }
    },
    [showToast]
  );

  useEffect(() => {
    void fetchJobs(0, statusFilter);
  }, [fetchJobs, statusFilter]);

  useEffect(() => {
    if (selectedJob) {
      void fetchApplications(selectedJob.jobId, 0);
    } else {
      setAppsPage(null);
    }
  }, [fetchApplications, selectedJob]);

  const handleConfirmCloseJob = async () => {
    if (!closingJob) return;
    setClosingInProgress(true);
    try {
      await apiClient.post(`/api/v1/employers/me/jobs/${closingJob.jobId}/close`);
      showToast('info', 'Đã đóng tin tuyển dụng.');
      setClosingJob(null);
      await fetchJobs(jobsPage?.page ?? 0, statusFilter);
    } catch (err) {
      showToast('error', err instanceof ApiClientError ? err.userMessage : 'Không thể đóng tin.');
    } finally {
      setClosingInProgress(false);
    }
  };

  const openApplicationDetail = async (jobId: number, applicationId: number) => {
    setDetailModalOpen(true);
    setLoadingDetail(true);
    setAppDetail(null);
    setStatusNote('');
    try {
      const detail = await apiClient.get<EmployerApplicationDetail>(
        `/api/v1/employers/me/jobs/${jobId}/applications/${applicationId}`
      );
      setAppDetail(detail);
      const allowed = VALID_EMPLOYER_TRANSITIONS[detail.status];
      setNextStatus(allowed[0] ?? '');
      setStatusNote(detail.note ?? '');
      // Đồng bộ lại trạng thái SUBMITTED -> VIEWED trên bảng
      setAppsPage((prev) =>
        prev
          ? {
              ...prev,
              items: prev.items.map((item) =>
                item.applicationId === applicationId ? { ...item, status: detail.status } : item
              ),
            }
          : prev
      );
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không mở được chi tiết hồ sơ.'
      );
      setDetailModalOpen(false);
    } finally {
      setLoadingDetail(false);
    }
  };

  const handleDownloadCv = async () => {
    if (!appDetail?.cv) return;
    if (!appDetail.cv.fileAvailable) {
      showToast('warning', UI_MESSAGES.MSG_13);
      return;
    }
    try {
      const { blob, fileName } = await apiClient.downloadFile(
        `/api/v1/cvs/${appDetail.cv.cvId}/file`
      );
      triggerBlobDownload(blob, fileName || appDetail.cv.fileName);
    } catch (err) {
      showToast('error', err instanceof ApiClientError ? err.userMessage : 'Không thể tải CV.');
    }
  };

  const handleUpdateApplicationStatus = async () => {
    if (!appDetail || !nextStatus) return;
    setUpdatingStatus(true);
    try {
      const res = await apiClient.put<UpdateApplicationStatusResponse>(
        `/api/v1/employers/me/jobs/${appDetail.jobId}/applications/${appDetail.applicationId}/status`,
        { status: nextStatus, note: statusNote.trim() || null }
      );
      setAppDetail((prev) => (prev ? { ...prev, status: res.status, note: res.note } : prev));
      const allowed = VALID_EMPLOYER_TRANSITIONS[res.status];
      setNextStatus(allowed[0] ?? '');
      setAppsPage((prev) =>
        prev
          ? {
              ...prev,
              items: prev.items.map((it) =>
                it.applicationId === res.applicationId ? { ...it, status: res.status } : it
              ),
            }
          : prev
      );
      showToast('success', 'Đã cập nhật trạng thái và gửi thông báo tới ứng viên.');
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không thể cập nhật trạng thái.'
      );
    } finally {
      setUpdatingStatus(false);
    }
  };

  return (
    <div className="space-y-6">
      <PageHeader
        title="Tin tuyển dụng &"
        highlight="Hồ sơ ứng tuyển"
        subtitle="Chọn tin để xem danh sách hồ sơ xếp giảm dần theo điểm tương thích và xử lý từng ứng viên."
        actions={
          <Link
            to="/employer/jobs/new"
            className="ui-btn-primary inline-flex items-center gap-2 rounded-xl px-4 py-2.5 text-sm font-bold"
          >
            <PlusCircle className="h-4 w-4" />
            Đăng tin mới
          </Link>
        }
      />

      <div className="grid gap-6 lg:grid-cols-12">
        {/* Cột trái: Danh sách tin của công ty */}
        <section className="ui-card p-5 lg:col-span-5">
          <div className="mb-4 space-y-2">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="flex items-center gap-2 whitespace-nowrap text-base font-extrabold text-[#17112B]">
                <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-lg bg-[#F4F1FF] text-[#6D4AFF]">
                  <Briefcase className="h-4 w-4" />
                </span>
                Danh sách tin ({jobsPage?.totalItems ?? 0})
              </h2>
              <select
                value={statusFilter}
                onChange={(e) => setStatusFilter(e.target.value)}
                className="ui-input w-auto px-3 py-1.5 text-xs font-medium"
              >
                <option value="">Tất cả trạng thái</option>
                {(Object.keys(JOB_STATUS_META) as JobStatus[]).map((st) => (
                  <option key={st} value={st}>
                    {JOB_STATUS_META[st].label}
                  </option>
                ))}
              </select>
            </div>
            <p className="text-[11px] text-[#7F7996]">
              Ưu tiên hiển thị tin có nhiều hồ sơ ứng tuyển nhất lên đầu danh sách.
            </p>
          </div>

          {loadingJobs ? (
            <LoadingSpinner label="Đang tải danh sách tin..." />
          ) : !jobsPage || jobsPage.items.length === 0 ? (
            <div className="rounded-2xl border border-dashed border-[#D7CCFF] bg-[#FAF9FE] py-10 text-center text-sm text-[#6E6887]">
              <p>Chưa có tin tuyển dụng nào.</p>
              <Link
                to="/employer/jobs/new"
                className="mt-2 inline-block font-bold text-[#6D4AFF] hover:underline"
              >
                Thiết lập công ty &amp; tạo tin đầu tiên →
              </Link>
            </div>
          ) : (
            <div className="space-y-3">
              {jobsPage.items.map((job) => {
                const isSelected = selectedJob?.jobId === job.jobId;
                const statusMeta = JOB_STATUS_META[job.status];
                const hasApplicants = job.applicationCount > 0;
                return (
                  <div
                    key={job.jobId}
                    onClick={() => setSelectedJob(job)}
                    className={`cursor-pointer rounded-2xl border p-4 transition ${
                      isSelected
                        ? 'border-[#6D4AFF] bg-[#FAF8FF] ring-2 ring-[#6D4AFF]/15'
                        : 'border-[#EAE6F7] bg-white hover:border-[#D7CCFF]'
                    }`}
                  >
                    <div className="flex items-start justify-between gap-2">
                      <button
                        type="button"
                        onClick={() => setSelectedJob(job)}
                        className="text-left text-sm font-bold text-[#17112B] hover:text-[#6D4AFF]"
                      >
                        {job.title}
                      </button>
                      <StatusBadge label={statusMeta.label} className={statusMeta.className} />
                    </div>

                    <div className="mt-2 flex flex-wrap items-center gap-2 text-xs text-[#6E6887]">
                      <span
                        className={
                          hasApplicants
                            ? 'inline-flex items-center gap-1 rounded-full bg-[#F4F1FF] px-2.5 py-0.5 font-bold text-[#5B35F5] ring-1 ring-[#D7CCFF]'
                            : 'font-medium text-[#7F7996]'
                        }
                      >
                        {job.applicationCount} hồ sơ ứng tuyển
                      </span>
                      <span>·</span>
                      <span>Hạn: {formatDate(job.deadline)}</span>
                    </div>

                    {job.status === 'REJECTED' && job.rejectReason && (
                      <div className="mt-2.5 rounded-xl border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-800">
                        {formatMsg11(job.rejectReason)}
                      </div>
                    )}

                    <div
                      className="mt-3 flex flex-wrap gap-2"
                      onClick={(e) => e.stopPropagation()}
                    >
                      {(job.status === 'DRAFT' || job.status === 'REJECTED') && (
                        <Link
                          to={`/employer/jobs/${job.jobId}/edit`}
                          className="inline-flex items-center gap-1 rounded-xl border border-[#E2DDF4] bg-white px-3 py-1.5 text-xs font-semibold text-[#4E4866] hover:border-[#C9B9FF] hover:bg-[#F4F1FF] hover:text-[#5B35F5]"
                        >
                          <Edit3 className="h-3 w-3" />
                          Sửa / Gửi duyệt
                        </Link>
                      )}
                      {job.status !== 'DRAFT' && job.status !== 'REJECTED' && (
                        <Link
                          to={`/employer/jobs/${job.jobId}/edit`}
                          className="inline-flex items-center gap-1 rounded-xl border border-[#E2DDF4] bg-white px-3 py-1.5 text-xs font-semibold text-[#4E4866] hover:border-[#C9B9FF] hover:bg-[#F4F1FF] hover:text-[#5B35F5]"
                        >
                          <Eye className="h-3 w-3" />
                          Xem tin
                        </Link>
                      )}
                      {job.status === 'APPROVED' && (
                        <>
                          <Link
                            to={`/employer/jobs/${job.jobId}/suggestions`}
                            className="ui-btn-primary inline-flex items-center gap-1 rounded-xl px-3 py-1.5 text-xs font-bold"
                          >
                            <Sparkles className="h-3 w-3" />
                            Ứng viên gợi ý
                          </Link>
                          <button
                            type="button"
                            onClick={() => setClosingJob(job)}
                            className="inline-flex items-center gap-1 rounded-xl border border-amber-200 bg-amber-50 px-3 py-1.5 text-xs font-semibold text-amber-800 hover:bg-amber-100"
                          >
                            <Lock className="h-3 w-3" />
                            Đóng tin
                          </button>
                        </>
                      )}
                    </div>
                  </div>
                );
              })}

              <Pagination
                page={jobsPage.page}
                totalPages={jobsPage.totalPages}
                totalItems={jobsPage.totalItems}
                onPageChange={(nextPage) => void fetchJobs(nextPage, statusFilter)}
              />
            </div>
          )}
        </section>

        {/* Cột phải: Bảng hồ sơ ứng tuyển của tin đang chọn */}
        <section className="ui-card p-5 lg:col-span-7">
          {!selectedJob ? (
            <div className="py-16 text-center text-sm text-[#7F7996]">
              Chọn một tin bên trái để xem hồ sơ ứng tuyển.
            </div>
          ) : (
            <>
              <div className="mb-4 flex flex-wrap items-center justify-between gap-2 border-b border-[#F2EFFA] pb-3.5">
                <div>
                  <h2 className="flex items-center gap-2 text-base font-extrabold text-[#17112B]">
                    <span className="flex h-7 w-7 items-center justify-center rounded-lg bg-[#F4F1FF] text-[#6D4AFF]">
                      <Users className="h-4 w-4" />
                    </span>
                    Hồ sơ ứng tuyển: {selectedJob.title}
                  </h2>
                  <p className="mt-0.5 text-xs text-[#6E6887]">
                    {labelWorkType(selectedJob.workType)} ·{' '}
                    <span className="font-semibold text-[#5B35F5]">
                      {formatSalary(selectedJob.salaryMin, selectedJob.salaryMax)}
                    </span>
                  </p>
                </div>
                {selectedJob.status === 'APPROVED' && (
                  <Link
                    to={`/employer/jobs/${selectedJob.jobId}/suggestions`}
                    className="rounded-xl border border-[#D7CCFF] bg-[#F4F1FF] px-3 py-1.5 text-xs font-bold text-[#5B35F5] hover:bg-[#EAE4FF]"
                  >
                    Xem ứng viên gợi ý →
                  </Link>
                )}
              </div>

              {loadingApps ? (
                <LoadingSpinner label="Đang tải hồ sơ ứng tuyển..." />
              ) : !appsPage || appsPage.items.length === 0 ? (
                <div className="rounded-2xl border border-dashed border-[#D7CCFF] bg-[#FAF9FE] py-12 text-center text-sm text-[#6E6887]">
                  Chưa có ứng viên nào nộp hồ sơ vào tin này.
                </div>
              ) : (
                <>
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-sm">
                      <thead className="border-b border-[#EAE6F7] bg-[#FAF9FE] text-xs font-bold uppercase text-[#6E6887]">
                        <tr>
                          <th className="rounded-l-xl px-3 py-3">Ứng viên</th>
                          <th className="px-3 py-3">Điểm</th>
                          <th className="px-3 py-3">Trạng thái</th>
                          <th className="px-3 py-3">Ngày nộp</th>
                          <th className="rounded-r-xl px-3 py-3 text-right">Thao tác</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-[#F2EFFA]">
                        {appsPage.items.map((app) => {
                          const meta = APPLICATION_STATUS_META[app.status];
                          return (
                            <tr key={app.applicationId} className="hover:bg-[#FAF9FE]">
                              <td className="px-3 py-3.5">
                                <div className="font-bold text-[#17112B]">{app.fullName}</div>
                                <div className="text-xs text-[#7F7996]">
                                  {app.desiredPosition ?? '—'}
                                </div>
                              </td>
                              <td className="px-3 py-3.5">
                                {app.matchScore != null ? (
                                  <span className="rounded-full bg-[#F4F1FF] px-2.5 py-1 text-xs font-extrabold text-[#5B35F5] ring-1 ring-[#D7CCFF]">
                                    {Math.round(app.matchScore)}%
                                  </span>
                                ) : (
                                  <span className="text-xs text-[#9690AD]">Chưa chấm</span>
                                )}
                              </td>
                              <td className="px-3 py-3.5">
                                <StatusBadge label={meta.label} className={meta.className} />
                              </td>
                              <td className="whitespace-nowrap px-3 py-3.5 text-xs text-[#6E6887]">
                                {formatDateTime(app.appliedAt)}
                              </td>
                              <td className="px-3 py-3.5 text-right">
                                <button
                                  type="button"
                                  onClick={() =>
                                    openApplicationDetail(selectedJob.jobId, app.applicationId)
                                  }
                                  className="inline-flex items-center gap-1 rounded-xl border border-[#D7CCFF] bg-[#F4F1FF] px-3 py-1.5 text-xs font-bold text-[#5B35F5] hover:bg-[#EAE4FF]"
                                >
                                  <Eye className="h-3.5 w-3.5" />
                                  Mở hồ sơ
                                </button>
                              </td>
                            </tr>
                          );
                        })}
                      </tbody>
                    </table>
                  </div>

                  <Pagination
                    page={appsPage.page}
                    totalPages={appsPage.totalPages}
                    totalItems={appsPage.totalItems}
                    onPageChange={(nextPage) => void fetchApplications(selectedJob.jobId, nextPage)}
                  />
                </>
              )}
            </>
          )}
        </section>
      </div>

      {/* Modal chi tiết hồ sơ ứng tuyển & Đổi trạng thái */}
      <Modal
        open={detailModalOpen}
        title={appDetail ? `Hồ sơ: ${appDetail.candidate.fullName}` : 'Chi tiết hồ sơ ứng tuyển'}
        onClose={() => setDetailModalOpen(false)}
        maxWidth="max-w-3xl"
      >
        {loadingDetail ? (
          <LoadingSpinner label="Đang tải chi tiết ứng viên..." />
        ) : appDetail ? (
          <div className="space-y-5 text-sm">
            {/* Thông tin chung + Điểm */}
            <div className="flex flex-wrap items-start justify-between gap-4 rounded-2xl border border-[#EAE6F7] bg-[#FAF9FE] p-4">
              <div className="space-y-1">
                <div className="text-base font-extrabold text-[#17112B]">
                  {appDetail.candidate.fullName}
                </div>
                <div className="text-xs font-medium text-[#4E4866]">
                  {appDetail.candidate.email}
                  {appDetail.candidate.phone ? ` · ${appDetail.candidate.phone}` : ''}
                </div>
                <div className="text-xs text-[#7F7996]">
                  Vị trí mong muốn: {appDetail.candidate.desiredPosition ?? '—'} · Địa điểm:{' '}
                  {appDetail.candidate.location ?? '—'}
                </div>
              </div>
              <div className="flex flex-col items-end gap-1.5">
                <StatusBadge
                  label={APPLICATION_STATUS_META[appDetail.status].label}
                  className={APPLICATION_STATUS_META[appDetail.status].className}
                />
                {appDetail.matchScore != null && (
                  <span className="text-sm font-extrabold text-[#5B35F5]">
                    Điểm lúc nộp: {Math.round(appDetail.matchScore)}%
                  </span>
                )}
              </div>
            </div>

            {appDetail.coverLetter && (
              <div className="rounded-2xl border border-[#EAE6F7] p-4">
                <h4 className="mb-1.5 text-xs font-bold uppercase tracking-wider text-[#7F7996]">
                  Thư giới thiệu
                </h4>
                <p className="whitespace-pre-line text-[#4E4866]">{appDetail.coverLetter}</p>
              </div>
            )}

            {/* Tệp CV */}
            <div className="rounded-2xl border border-[#EAE6F7] p-4">
              <h4 className="mb-2 text-xs font-bold uppercase tracking-wider text-[#7F7996]">
                CV đính kèm
              </h4>
              {!appDetail.cv ? (
                <p className="text-xs text-[#7F7996]">Không có tệp CV đính kèm.</p>
              ) : appDetail.cv.fileAvailable ? (
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="text-xs text-[#4E4866]">
                    <strong className="text-[#17112B]">{appDetail.cv.fileName}</strong> (
                    {appDetail.cv.fileType} · {appDetail.cv.fileSizeKb ?? 0} KB)
                  </div>
                  <button
                    type="button"
                    onClick={handleDownloadCv}
                    className="inline-flex items-center gap-1.5 rounded-xl bg-[#170E30] px-3.5 py-2 text-xs font-bold text-white hover:bg-[#2A185E]"
                  >
                    <Download className="h-3.5 w-3.5" />
                    Tải CV
                  </button>
                </div>
              ) : (
                <div className="flex items-start gap-2 rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900">
                  <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{UI_MESSAGES.MSG_13}</span>
                </div>
              )}
            </div>

            {/* Kỹ năng / Kinh nghiệm / Học vấn */}
            <div className="grid gap-4 sm:grid-cols-2">
              <div className="rounded-2xl border border-[#EAE6F7] p-4">
                <h4 className="mb-2 text-xs font-bold uppercase tracking-wider text-[#7F7996]">
                  Kỹ năng
                </h4>
                <div className="flex flex-wrap gap-1.5">
                  {appDetail.skills.map((s) => (
                    <span
                      key={s.skillId}
                      className="rounded-lg bg-[#F6F5FB] px-2.5 py-0.5 text-xs font-medium text-[#3C3554]"
                    >
                      {s.name}
                    </span>
                  ))}
                </div>
              </div>

              <div className="rounded-2xl border border-[#EAE6F7] p-4">
                <h4 className="mb-2 text-xs font-bold uppercase tracking-wider text-[#7F7996]">
                  Khớp / Thiếu với tin
                </h4>
                <div className="flex flex-wrap gap-1.5">
                  {appDetail.matchedSkills.map((s) => (
                    <span
                      key={`m-${s}`}
                      className="rounded-lg bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-700"
                    >
                      ✓ {s}
                    </span>
                  ))}
                  {appDetail.missingSkills.map((s) => (
                    <span
                      key={`x-${s}`}
                      className="rounded-lg bg-rose-50 px-2.5 py-0.5 text-xs font-medium text-rose-700"
                    >
                      + {s}
                    </span>
                  ))}
                </div>
              </div>
            </div>

            {appDetail.experiences.length > 0 && (
              <div className="rounded-2xl border border-[#EAE6F7] p-4">
                <h4 className="mb-2 text-xs font-bold uppercase tracking-wider text-[#7F7996]">
                  Kinh nghiệm
                </h4>
                <ul className="space-y-2 text-xs text-[#4E4866]">
                  {appDetail.experiences.map((exp) => (
                    <li key={exp.expId}>
                      <strong className="text-[#17112B]">{exp.title}</strong>{' '}
                      {exp.company ? `tại ${exp.company}` : ''} ({formatDate(exp.startDate)} –{' '}
                      {exp.endDate ? formatDate(exp.endDate) : 'Hiện tại'})
                    </li>
                  ))}
                </ul>
              </div>
            )}

            {appDetail.educations.length > 0 && (
              <div className="rounded-2xl border border-[#EAE6F7] p-4">
                <h4 className="mb-2 text-xs font-bold uppercase tracking-wider text-[#7F7996]">
                  Học vấn
                </h4>
                <ul className="space-y-1.5 text-xs text-[#4E4866]">
                  {appDetail.educations.map((edu) => (
                    <li key={edu.eduId}>
                      <strong className="text-[#17112B]">{edu.school}</strong>
                      {edu.major ? ` — ${edu.major}` : ''}
                      {edu.degree ? ` (${edu.degree})` : ''}
                      {(edu.startDate || edu.endDate) && (
                        <>
                          {' '}
                          ({formatDate(edu.startDate)} –{' '}
                          {edu.endDate ? formatDate(edu.endDate) : 'Hiện tại'})
                        </>
                      )}
                    </li>
                  ))}
                </ul>
              </div>
            )}

            {/* Cập nhật trạng thái hợp lệ */}
            <div className="rounded-2xl border border-[#D7CCFF] bg-[#FAF8FF] p-4">
              <h4 className="mb-2.5 text-sm font-extrabold text-[#17112B]">
                Xử lý hồ sơ ứng tuyển
              </h4>
              {VALID_EMPLOYER_TRANSITIONS[appDetail.status].length === 0 ? (
                <p className="text-xs text-[#6E6887]">
                  Hồ sơ đã ở trạng thái kết thúc, không thể chuyển trạng thái tiếp.
                </p>
              ) : (
                <div className="space-y-3">
                  <div className="grid gap-3 sm:grid-cols-2">
                    <select
                      value={nextStatus}
                      onChange={(e) => setNextStatus(e.target.value as ApplicationStatus)}
                      className="ui-input px-3 py-2 text-sm"
                    >
                      {VALID_EMPLOYER_TRANSITIONS[appDetail.status].map((st) => (
                        <option key={st} value={st}>
                          Chuyển sang: {APPLICATION_STATUS_META[st].label}
                        </option>
                      ))}
                    </select>
                    <input
                      type="text"
                      value={statusNote}
                      onChange={(e) => setStatusNote(e.target.value)}
                      placeholder="Ghi chú cho ứng viên (VD: Lịch phỏng vấn...)"
                      className="ui-input px-3 py-2 text-sm"
                    />
                  </div>
                  <div className="flex justify-end">
                    <button
                      type="button"
                      disabled={updatingStatus || !nextStatus}
                      onClick={handleUpdateApplicationStatus}
                      className="ui-btn-primary rounded-xl px-4 py-2 text-xs font-bold disabled:opacity-60"
                    >
                      {updatingStatus ? 'Đang cập nhật...' : 'Cập nhật trạng thái'}
                    </button>
                  </div>
                </div>
              )}
            </div>
          </div>
        ) : null}
      </Modal>

      {/* Modal xác nhận đóng tin tuyển dụng */}
      <Modal
        open={closingJob != null}
        title="Xác nhận đóng tin tuyển dụng"
        onClose={() => !closingInProgress && setClosingJob(null)}
        maxWidth="max-w-md"
      >
        <div className="space-y-4 text-sm text-[#4E4866]">
          <p>
            Bạn có chắc muốn đóng tin{' '}
            <strong className="text-[#17112B]">{closingJob?.title}</strong>? Tin đã đóng sẽ ngừng
            nhận hồ sơ ứng tuyển, bị loại khỏi gợi ý AI và không thể mở lại.
          </p>
          <div className="flex justify-end gap-2.5">
            <button
              type="button"
              disabled={closingInProgress}
              onClick={() => setClosingJob(null)}
              className="rounded-xl border border-[#E2DDF4] bg-white px-4 py-2 text-xs font-bold text-[#4E4866] hover:bg-[#FAF9FE]"
            >
              Hủy
            </button>
            <button
              type="button"
              disabled={closingInProgress}
              onClick={handleConfirmCloseJob}
              className="rounded-xl bg-amber-600 px-4 py-2 text-xs font-bold text-white hover:bg-amber-700 disabled:opacity-60"
            >
              {closingInProgress ? 'Đang đóng...' : 'Xác nhận đóng tin'}
            </button>
          </div>
        </div>
      </Modal>
    </div>
  );
}

