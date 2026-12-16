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
        className="inline-flex items-center gap-1.5 rounded-xl border border-[#EAE6F7] bg-white px-3.5 py-2 text-xs font-semibold text-[#4E4866] hover:border-[#D7CCFF] hover:bg-[#F4F1FF] hover:text-[#5B35F5]"
      >
        <ArrowLeft className="h-3.5 w-3.5" />
        Quay lại Danh sách tin &amp; Hồ sơ ứng tuyển
      </Link>

      {job && (
        <div className="relative overflow-hidden rounded-3xl bg-gradient-to-br from-[#1C113D] via-[#2A185E] to-[#3B2182] p-6 text-white shadow-xl shadow-[#1C113D]/20">
          <div className="pointer-events-none absolute -right-10 -top-10 h-36 w-36 rounded-full bg-[#8866FF]/30 blur-2xl" />
          <div className="relative flex flex-wrap items-center justify-between gap-4">
            <div>
              <span className="inline-flex items-center gap-1.5 rounded-full bg-white/15 px-3 py-1 text-[11px] font-bold uppercase tracking-wider text-[#D7CCFF]">
                <Sparkles className="h-3.5 w-3.5" />
                Gợi ý ứng viên AI
              </span>
              <h1 className="mt-2.5 text-xl font-extrabold text-white sm:text-2xl">{job.title}</h1>
              <p className="mt-1 text-xs text-white/75">
                {job.location ?? 'Toàn quốc'} · {labelWorkType(job.workType)} ·{' '}
                <span className="font-semibold text-white">
                  {formatSalary(job.salaryMin, job.salaryMax)}
                </span>
              </p>
            </div>
            <span className="rounded-2xl bg-white/15 px-4 py-2.5 text-xs font-bold text-white ring-1 ring-white/25 backdrop-blur-xs">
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
        <div className="ui-card border-dashed py-14 text-center text-sm text-[#7F7996]">
          Hiện chưa có ứng viên nào đang bật hiển thị phù hợp với tin này.
        </div>
      ) : (
        <div className="grid gap-4 md:grid-cols-2">
          {candidates.map((cand) => (
            <article
              key={cand.profileId}
              className="ui-card ui-card-hover flex flex-col justify-between p-5 transition"
            >
              <div>
                <div className="flex items-start justify-between gap-3">
                  <div className="flex items-center gap-3">
                    <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl bg-[#F4F1FF] text-sm font-extrabold text-[#6D4AFF]">
                      {cand.fullName.charAt(0).toUpperCase()}
                    </div>
                    <div>
                      <h2 className="text-base font-bold text-[#17112B]">{cand.fullName}</h2>
                      <div className="mt-0.5 text-xs font-medium text-[#6E6887]">
                        {cand.desiredPosition ?? 'Chưa ghi vị trí'}
                      </div>
                    </div>
                  </div>
                  <span className="rounded-full bg-emerald-50 px-3 py-1 text-xs font-extrabold text-emerald-700 ring-1 ring-emerald-200">
                    {Math.round(cand.matchScore)}% khớp
                  </span>
                </div>

                <div className="mt-3 flex flex-wrap items-center gap-2.5 text-xs text-[#6E6887]">
                  <span className="inline-flex items-center gap-1 rounded-lg bg-[#F8F7FC] px-2.5 py-1">
                    <MapPin className="h-3.5 w-3.5 text-[#8F89A6]" />
                    {cand.location ?? 'Không rõ'}
                  </span>
                  <span className="inline-flex items-center gap-1 rounded-lg bg-emerald-50/70 px-2.5 py-1 text-[11px] font-semibold text-emerald-700">
                    <UserCheck className="h-3 w-3" />
                    Đang hiển thị hồ sơ
                  </span>
                </div>

                <div className="mt-3.5 flex flex-wrap gap-1.5">
                  {cand.matchedSkills.map((sk) => (
                    <span
                      key={`m-${sk}`}
                      className="rounded-lg border border-emerald-200/80 bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-700"
                    >
                      ✓ {sk}
                    </span>
                  ))}
                  {cand.missingSkills.map((sk) => (
                    <span
                      key={`x-${sk}`}
                      className="rounded-lg border border-rose-200/80 bg-rose-50 px-2.5 py-0.5 text-xs font-medium text-rose-700"
                    >
                      + Thiếu: {sk}
                    </span>
                  ))}
                </div>
              </div>

              <div className="mt-4 flex justify-end border-t border-[#F2EFFA] pt-3.5">
                <button
                  type="button"
                  onClick={() => openCandidateDetail(cand.profileId)}
                  className="ui-btn-primary inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-bold"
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
            <div className="rounded-2xl border border-[#EAE6F7] bg-[#FAF9FE] p-4">
              <div className="text-base font-extrabold text-[#17112B]">{detail.fullName}</div>
              <div className="mt-1 text-xs font-medium text-[#4E4866]">
                {detail.email} {detail.phone ? `· ${detail.phone}` : ''}
              </div>
              <div className="mt-1 text-xs text-[#6E6887]">
                {detail.desiredPosition ?? '—'} · {detail.location ?? '—'} · Lương kỳ vọng:{' '}
                <strong className="text-[#5B35F5]">
                  {formatSalary(detail.desiredSalaryMin, detail.desiredSalaryMax)}
                </strong>
              </div>
            </div>

            <div className="rounded-2xl border border-[#EAE6F7] p-4">
              <h4 className="mb-2 text-xs font-bold uppercase tracking-wider text-[#7F7996]">
                CV chính
              </h4>
              {!detail.cv ? (
                <p className="text-xs text-[#7F7996]">Không có tệp CV.</p>
              ) : detail.cv.fileAvailable ? (
                <div className="flex items-center justify-between gap-2">
                  <span className="text-xs text-[#4E4866]">
                    <strong className="text-[#17112B]">{detail.cv.fileName}</strong> (
                    {detail.cv.fileType})
                  </span>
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

            <div className="rounded-2xl border border-[#EAE6F7] p-4">
              <h4 className="mb-2 text-xs font-bold uppercase tracking-wider text-[#7F7996]">
                Kỹ năng
              </h4>
              <div className="flex flex-wrap gap-1.5">
                {detail.skills.map((s) => (
                  <span
                    key={s.skillId}
                    className="rounded-lg bg-[#F6F5FB] px-2.5 py-1 text-xs font-medium text-[#3C3554]"
                  >
                    {s.name} {s.level ? `(Cấp ${s.level})` : ''}
                  </span>
                ))}
              </div>
            </div>

            {detail.experiences.length > 0 && (
              <div className="rounded-2xl border border-[#EAE6F7] p-4">
                <h4 className="mb-2 text-xs font-bold uppercase tracking-wider text-[#7F7996]">
                  Kinh nghiệm
                </h4>
                <ul className="space-y-1.5 text-xs text-[#4E4866]">
                  {detail.experiences.map((exp) => (
                    <li key={exp.expId}>
                      <strong className="text-[#17112B]">{exp.title}</strong>{' '}
                      {exp.company ? `tại ${exp.company}` : ''} ({formatDate(exp.startDate)} –{' '}
                      {exp.endDate ? formatDate(exp.endDate) : 'Hiện tại'})
                    </li>
                  ))}
                </ul>
              </div>
            )}

            {detail.educations.length > 0 && (
              <div className="rounded-2xl border border-[#EAE6F7] p-4">
                <h4 className="mb-2 text-xs font-bold uppercase tracking-wider text-[#7F7996]">
                  Học vấn
                </h4>
                <ul className="space-y-1.5 text-xs text-[#4E4866]">
                  {detail.educations.map((edu) => (
                    <li key={edu.eduId}>
                      <strong className="text-[#17112B]">{edu.school}</strong>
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

