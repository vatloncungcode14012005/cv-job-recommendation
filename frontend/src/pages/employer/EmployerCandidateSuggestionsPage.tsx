import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { AlertCircle, ArrowLeft, Download, Eye, MapPin, Sparkles, UserCheck } from 'lucide-react';
import { ApiClientError, apiClient, triggerBlobDownload } from '../../lib/apiClient';
import { formatDate, formatSalary, labelWorkType } from '../../lib/format';
import { UI_MESSAGES } from '../../lib/messages';
import { useToast } from '../../contexts/toastContext';
import type {
  EmployerJobResponse,
  RecommendedCandidateDetail,
  RecommendedCandidateItem,
  RecommendedCandidateResponse,
} from '../../types/api';
import { LoadingSpinner, Modal } from '../../components/UiPrimitives';

export function EmployerCandidateSuggestionsPage() {
  const { jobId } = useParams<{ jobId: string }>();
  const { showToast } = useToast();

  const [loading, setLoading] = useState(true);
  const [job, setJob] = useState<EmployerJobResponse | null>(null);
  const [candidates, setCandidates] = useState<RecommendedCandidateItem[]>([]);
  const [error, setError] = useState<string | null>(null);

  const [detailOpen, setDetailOpen] = useState(false);
  const [loadingDetail, setLoadingDetail] = useState(false);
  const [detail, setDetail] = useState<RecommendedCandidateDetail | null>(null);

  const loadSuggestions = useCallback(async () => {
    if (!jobId) return;
    setLoading(true);
    setError(null);
    try {
      const [jobRes, recoRes] = await Promise.all([
        apiClient.get<EmployerJobResponse>(`/api/v1/employers/me/jobs/${jobId}`),
        apiClient.get<RecommendedCandidateResponse>(
          `/api/v1/employers/me/jobs/${jobId}/suggestions?limit=10&includeMissingSkills=true`
        ),
      ]);
      setJob(jobRes);
      setCandidates(recoRes.items);
    } catch (err) {
      setError(
        err instanceof ApiClientError ? err.userMessage : 'Không tải được ứng viên gợi ý.'
      );
    } finally {
      setLoading(false);
    }
  }, [jobId]);

  useEffect(() => {
    void loadSuggestions();
  }, [loadSuggestions]);

  const openCandidateDetail = async (profileId: number) => {
    if (!jobId) return;
    setDetailOpen(true);
    setLoadingDetail(true);
    setDetail(null);
    try {
      const res = await apiClient.get<RecommendedCandidateDetail>(
        `/api/v1/employers/me/jobs/${jobId}/suggestions/${profileId}`
      );
      setDetail(res);
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không mở được hồ sơ ứng viên.'
      );
      setDetailOpen(false);
    } finally {
      setLoadingDetail(false);
    }
  };

  const handleDownloadCv = async () => {
    if (!detail?.cv) return;
    if (!detail.cv.fileAvailable) {
      showToast('warning', UI_MESSAGES.MSG_13);
      return;
    }
    try {
      const { blob, fileName } = await apiClient.downloadFile(`/api/v1/cvs/${detail.cv.cvId}/file`);
      triggerBlobDownload(blob, fileName || detail.cv.fileName);
    } catch (err) {
      showToast('error', err instanceof ApiClientError ? err.userMessage : 'Không thể tải CV.');
    }
  };

  if (loading) {
    return <LoadingSpinner label="Đang tìm ứng viên gợi ý..." />;
  }

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <Link
        to="/employer/jobs"
        className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-indigo-600"
      >
        <ArrowLeft className="h-4 w-4" />
        Quay lại Danh sách tin &amp; Hồ sơ ứng tuyển (M-N2)
      </Link>

      {job && (
        <div className="rounded-2xl border border-indigo-200 bg-white p-6 shadow-xs">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <span className="inline-flex items-center gap-1 text-xs font-semibold text-indigo-600">
                <Sparkles className="h-3.5 w-3.5" />
                GỢI Ý ỨNG VIÊN CHO TIN ĐÃ DUYỆT (M-N3)
              </span>
              <h1 className="mt-1 text-xl font-bold text-slate-900">{job.title}</h1>
              <p className="mt-1 text-xs text-slate-500">
                {job.location ?? 'Toàn quốc'} · {labelWorkType(job.workType)} ·{' '}
                {formatSalary(job.salaryMin, job.salaryMax)}
              </p>
            </div>
            <span className="rounded-xl bg-indigo-50 px-3.5 py-2 text-xs font-semibold text-indigo-700">
              Tìm thấy {candidates.length} ứng viên phù hợp
            </span>
          </div>
        </div>
      )}

      {error ? (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 p-6 text-sm text-rose-800">
          {error}
        </div>
      ) : candidates.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white py-12 text-center text-sm text-slate-500">
          Hiện chưa có ứng viên nào đang bật hiển thị phù hợp với tin này.
        </div>
      ) : (
        <div className="grid gap-4 md:grid-cols-2">
          {candidates.map((cand) => (
            <article
              key={cand.profileId}
              className="flex flex-col justify-between rounded-2xl border border-slate-200 bg-white p-5 shadow-xs"
            >
              <div>
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <h2 className="text-base font-bold text-slate-900">{cand.fullName}</h2>
                    <div className="mt-0.5 text-xs font-medium text-slate-600">
                      {cand.desiredPosition ?? 'Chưa ghi vị trí'}
                    </div>
                  </div>
                  <span className="rounded-xl bg-emerald-50 px-3 py-1.5 text-sm font-bold text-emerald-700">
                    {Math.round(cand.matchScore)}%
                  </span>
                </div>

                <div className="mt-2 flex flex-wrap items-center gap-3 text-xs text-slate-500">
                  <span className="inline-flex items-center gap-1">
                    <MapPin className="h-3.5 w-3.5" />
                    {cand.location ?? 'Không rõ'}
                  </span>
                  <span className="inline-flex items-center gap-1 rounded-full bg-slate-100 px-2 py-0.5 text-[11px] text-slate-700">
                    <UserCheck className="h-3 w-3 text-emerald-600" />
                    Đang hiển thị hồ sơ
                  </span>
                </div>

                <div className="mt-3 flex flex-wrap gap-1.5">
                  {cand.matchedSkills.map((sk) => (
                    <span
                      key={`m-${sk}`}
                      className="rounded-lg border border-emerald-200 bg-emerald-50 px-2 py-0.5 text-xs font-medium text-emerald-700"
                    >
                      ✓ {sk}
                    </span>
                  ))}
                  {cand.missingSkills.map((sk) => (
                    <span
                      key={`x-${sk}`}
                      className="rounded-lg border border-rose-200 bg-rose-50 px-2 py-0.5 text-xs font-medium text-rose-700"
                    >
                      + Thiếu: {sk}
                    </span>
                  ))}
                </div>
              </div>

              <div className="mt-4 flex justify-end border-t border-slate-100 pt-3">
                <button
                  type="button"
                  onClick={() => openCandidateDetail(cand.profileId)}
                  className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 px-4 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
                >
                  <Eye className="h-3.5 w-3.5" />
                  Xem hồ sơ &amp; CV
                </button>
              </div>
            </article>
          ))}
        </div>
      )}

      <Modal
        open={detailOpen}
        title={detail ? `Hồ sơ ứng viên: ${detail.fullName}` : 'Chi tiết ứng viên'}
        onClose={() => setDetailOpen(false)}
        maxWidth="max-w-2xl"
      >
        {loadingDetail ? (
          <LoadingSpinner label="Đang tải hồ sơ ứng viên..." />
        ) : detail ? (
          <div className="space-y-4 text-sm">
            <div className="rounded-xl bg-slate-50 p-4">
              <div className="text-base font-bold text-slate-900">{detail.fullName}</div>
              <div className="mt-1 text-xs text-slate-600">
                {detail.email} {detail.phone ? `· ${detail.phone}` : ''}
              </div>
              <div className="mt-1 text-xs text-slate-500">
                {detail.desiredPosition ?? '—'} · {detail.location ?? '—'} · Lương kỳ vọng:{' '}
                {formatSalary(detail.desiredSalaryMin, detail.desiredSalaryMax)}
              </div>
            </div>

            <div className="rounded-xl border border-slate-200 p-4">
              <h4 className="mb-2 text-xs font-bold uppercase text-slate-500">CV chính</h4>
              {!detail.cv ? (
                <p className="text-xs text-slate-500">Không có tệp CV.</p>
              ) : detail.cv.fileAvailable ? (
                <div className="flex items-center justify-between gap-2">
                  <span className="text-xs text-slate-700">
                    <strong>{detail.cv.fileName}</strong> ({detail.cv.fileType})
                  </span>
                  <button
                    type="button"
                    onClick={handleDownloadCv}
                    className="inline-flex items-center gap-1.5 rounded-xl bg-slate-900 px-3 py-1.5 text-xs font-semibold text-white hover:bg-slate-800"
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

            <div className="rounded-xl border border-slate-200 p-4">
              <h4 className="mb-2 text-xs font-bold uppercase text-slate-500">Kỹ năng</h4>
              <div className="flex flex-wrap gap-1.5">
                {detail.skills.map((s) => (
                  <span
                    key={s.skillId}
                    className="rounded-lg bg-slate-100 px-2.5 py-1 text-xs text-slate-800"
                  >
                    {s.name} {s.level ? `(Cấp ${s.level})` : ''}
                  </span>
                ))}
              </div>
            </div>

            {detail.experiences.length > 0 && (
              <div className="rounded-xl border border-slate-200 p-4">
                <h4 className="mb-2 text-xs font-bold uppercase text-slate-500">Kinh nghiệm</h4>
                <ul className="space-y-1.5 text-xs text-slate-700">
                  {detail.experiences.map((exp) => (
                    <li key={exp.expId}>
                      <strong>{exp.title}</strong> {exp.company ? `tại ${exp.company}` : ''} (
                      {formatDate(exp.startDate)} – {exp.endDate ? formatDate(exp.endDate) : 'Hiện tại'})
                    </li>
                  ))}
                </ul>
              </div>
            )}

            {detail.educations.length > 0 && (
              <div className="rounded-xl border border-slate-200 p-4">
                <h4 className="mb-2 text-xs font-bold uppercase text-slate-500">Học vấn</h4>
                <ul className="space-y-1.5 text-xs text-slate-700">
                  {detail.educations.map((edu) => (
                    <li key={edu.eduId}>
                      <strong>{edu.school}</strong>
                      {edu.major ? ` — ${edu.major}` : ''}
                      {edu.degree ? ` (${edu.degree})` : ''}
                    </li>
                  ))}
                </ul>
              </div>
            )}
          </div>
        ) : null}
      </Modal>
    </div>
  );
}

