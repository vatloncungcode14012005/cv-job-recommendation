import { useCallback, useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  Bookmark,
  BookmarkCheck,
  Building2,
  Calendar,
  CheckCircle2,
  MapPin,
  Send,
  Sparkles,
} from 'lucide-react';
import { ApiClientError, apiClient } from '../../lib/apiClient';
import {
  formatDate,
  formatSalary,
  labelJobLevel,
  labelWorkType,
} from '../../lib/format';
import { UI_MESSAGES } from '../../lib/messages';
import { useAuth } from '../../contexts/authContext';
import { useToast } from '../../contexts/toastContext';
import type {
  ApplyJobResponse,
  CandidateApplicationItem,
  CvResponse,
  PublicJobDetail,
  PublicJobListItem,
  SavedJobItem,
} from '../../types/api';
import { LoadingSpinner } from '../../components/UiPrimitives';

export function JobDetailPage() {
  const { jobId } = useParams<{ jobId: string }>();
  const { user } = useAuth();
  const { showToast } = useToast();
  const isCandidate = user?.role === 'CANDIDATE';

  const [loading, setLoading] = useState(true);
  const [detail, setDetail] = useState<PublicJobDetail | null>(null);
  const [similarJobs, setSimilarJobs] = useState<PublicJobListItem[]>([]);
  const [error, setError] = useState<string | null>(null);

  const [cvs, setCvs] = useState<CvResponse[]>([]);
  const [selectedCvId, setSelectedCvId] = useState<string>('');
  const [coverLetter, setCoverLetter] = useState('');
  const [alreadyApplied, setAlreadyApplied] = useState(false);
  const [isSaved, setIsSaved] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  const loadJob = useCallback(async () => {
    if (!jobId) return;
    setLoading(true);
    setError(null);
    try {
      const [jobData, similarData] = await Promise.all([
        apiClient.get<PublicJobDetail>(`/api/v1/jobs/${jobId}`),
        apiClient.get<PublicJobListItem[]>(`/api/v1/jobs/${jobId}/similar?limit=5`).catch(() => []),
      ]);
      setDetail(jobData);
      setSimilarJobs(similarData.length > 0 ? similarData : jobData.similarJobs ?? []);
    } catch (err) {
      setError(
        err instanceof ApiClientError ? err.userMessage : 'Không tìm thấy tin tuyển dụng.'
      );
    } finally {
      setLoading(false);
    }
  }, [jobId]);

  useEffect(() => {
    void loadJob();
  }, [loadJob]);

  useEffect(() => {
    if (!isCandidate || !jobId) return;
    const numericId = Number(jobId);

    // Ghi nhận sự kiện VIEW nhẹ nhàng (không chặn UI)
    void apiClient.post('/api/v1/feedback', { jobId: numericId, action: 'VIEW' }).catch(() => {});

    void Promise.all([
      apiClient.get<CvResponse[]>('/api/v1/candidates/me/cvs').catch(() => []),
      apiClient.get<CandidateApplicationItem[]>('/api/v1/candidates/me/applications').catch(() => []),
      apiClient.get<SavedJobItem[]>('/api/v1/candidates/me/saved-jobs').catch(() => []),
    ]).then(([cvList, apps, saved]) => {
      setCvs(cvList);
      const primary = cvList.find((c) => c.isPrimary) ?? cvList[0];
      if (primary) {
        setSelectedCvId(String(primary.cvId));
      }
      const activeApp = apps.some(
        (app) => app.jobId === numericId && app.status !== 'WITHDRAWN'
      );
      setAlreadyApplied(activeApp);
      setIsSaved(saved.some((s) => s.jobId === numericId));
    });
  }, [isCandidate, jobId]);

  const handleToggleSave = async () => {
    if (!detail || !isCandidate) return;
    try {
      if (isSaved) {
        await apiClient.del(`/api/v1/candidates/me/saved-jobs/${detail.jobId}`);
        setIsSaved(false);
        showToast('info', 'Đã bỏ lưu tin.');
      } else {
        await apiClient.post(`/api/v1/candidates/me/saved-jobs/${detail.jobId}`);
        setIsSaved(true);
        showToast('success', 'Đã lưu tin vào danh sách của bạn.');
      }
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không thể cập nhật trạng thái lưu tin.'
      );
    }
  };

  const handleApply = async (event: FormEvent) => {
    event.preventDefault();
    if (!detail) return;
    if (!selectedCvId) {
      showToast('error', 'Vui lòng chọn CV để ứng tuyển.');
      return;
    }

    setSubmitting(true);
    try {
      await apiClient.post<ApplyJobResponse>(`/api/v1/jobs/${detail.jobId}/apply`, {
        cvId: Number(selectedCvId),
        coverLetter: coverLetter.trim() || null,
      });
      setAlreadyApplied(true);
      showToast('success', 'Ứng tuyển thành công! Theo dõi trạng thái tại Hồ sơ đã nộp (M-05).');
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không thể nộp hồ sơ.'
      );
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) {
    return <LoadingSpinner label="Đang tải chi tiết việc làm..." />;
  }

  if (error || !detail) {
    return (
      <div className="mx-auto max-w-xl rounded-2xl border border-rose-200 bg-white p-8 text-center">
        <p className="text-base font-semibold text-rose-700">
          {error || 'Không tìm thấy tin tuyển dụng.'}
        </p>
        <Link to="/" className="mt-4 inline-block text-sm font-semibold text-indigo-600 underline">
          ← Quay lại Trang chủ
        </Link>
      </div>
    );
  }

  const deadlinePassed =
    detail.deadline != null && detail.deadline < new Date().toISOString().slice(0, 10);

  return (
    <div className="space-y-6">
      <Link to="/" className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-indigo-600">
        <ArrowLeft className="h-4 w-4" />
        Quay lại danh sách việc làm
      </Link>

      <div className="grid gap-6 lg:grid-cols-3">
        {/* Nội dung tin (trái 2/3) */}
        <div className="space-y-6 lg:col-span-2">
          <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs">
            <div className="flex flex-wrap items-start justify-between gap-4">
              <div>
                <h1 className="text-2xl font-bold text-slate-900">{detail.title}</h1>
                <div className="mt-2 flex flex-wrap items-center gap-3 text-sm text-slate-600">
                  <span className="inline-flex items-center gap-1.5 font-semibold text-slate-800">
                    <Building2 className="h-4 w-4 text-indigo-600" />
                    {detail.company.name}
                  </span>
                  <span className="inline-flex items-center gap-1">
                    <MapPin className="h-4 w-4 text-slate-400" />
                    {detail.location ?? 'Toàn quốc'}
                  </span>
                  <span className="inline-flex items-center gap-1">
                    <Calendar className="h-4 w-4 text-slate-400" />
                    Hạn nộp: {formatDate(detail.deadline)}
                  </span>
                </div>
              </div>

              {isCandidate && (
                <button
                  type="button"
                  onClick={handleToggleSave}
                  className={`inline-flex items-center gap-1.5 rounded-xl border px-3.5 py-2 text-sm font-semibold ${
                    isSaved
                      ? 'border-indigo-200 bg-indigo-50 text-indigo-700'
                      : 'border-slate-300 text-slate-700 hover:bg-slate-50'
                  }`}
                >
                  {isSaved ? <BookmarkCheck className="h-4 w-4" /> : <Bookmark className="h-4 w-4" />}
                  {isSaved ? 'Đã lưu' : 'Lưu tin'}
                </button>
              )}
            </div>

            <div className="mt-5 grid gap-3 rounded-xl bg-slate-50 p-4 text-sm sm:grid-cols-4">
              <div>
                <div className="text-xs text-slate-500">Mức lương</div>
                <div className="font-semibold text-indigo-700">
                  {formatSalary(detail.salaryMin, detail.salaryMax)}
                </div>
              </div>
              <div>
                <div className="text-xs text-slate-500">Hình thức</div>
                <div className="font-medium text-slate-800">{labelWorkType(detail.workType)}</div>
              </div>
              <div>
                <div className="text-xs text-slate-500">Cấp bậc</div>
                <div className="font-medium text-slate-800">{labelJobLevel(detail.jobLevel)}</div>
              </div>
              <div>
                <div className="text-xs text-slate-500">Kinh nghiệm</div>
                <div className="font-medium text-slate-800">
                  {detail.minExperience != null ? `${detail.minExperience} năm` : 'Không yêu cầu'}
                </div>
              </div>
            </div>

            {detail.skills.length > 0 && (
              <div className="mt-5">
                <h2 className="text-sm font-semibold text-slate-800">Kỹ năng yêu cầu</h2>
                <div className="mt-2 flex flex-wrap gap-2">
                  {detail.skills.map((skill) => (
                    <span
                      key={skill.categoryId}
                      className="rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-1 text-xs font-medium text-slate-700"
                    >
                      {skill.name}
                      {skill.weight && skill.weight > 1 ? ` (Ưu tiên x${skill.weight})` : ''}
                    </span>
                  ))}
                </div>
              </div>
            )}

            <div className="mt-6 space-y-4 border-t border-slate-100 pt-5 text-sm leading-relaxed text-slate-700">
              <div>
                <h2 className="mb-1.5 text-base font-bold text-slate-900">Mô tả công việc</h2>
                <p className="whitespace-pre-line">{detail.description}</p>
              </div>
              {detail.requiredSkills && (
                <div>
                  <h2 className="mb-1.5 text-base font-bold text-slate-900">Yêu cầu ứng viên</h2>
                  <p className="whitespace-pre-line">{detail.requiredSkills}</p>
                </div>
              )}
            </div>
          </section>

          {/* Việc làm tương tự (GET /jobs/{jobId}/similar) */}
          {similarJobs.length > 0 && (
            <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs">
              <h2 className="mb-4 text-base font-bold text-slate-900">Việc làm tương tự</h2>
              <div className="grid gap-3 sm:grid-cols-2">
                {similarJobs.map((sim) => (
                  <Link
                    key={sim.jobId}
                    to={`/jobs/${sim.jobId}`}
                    className="rounded-xl border border-slate-200 p-4 transition hover:border-indigo-300"
                  >
                    <div className="font-semibold text-slate-900">{sim.title}</div>
                    <div className="mt-1 text-xs text-slate-500">
                      {sim.companyName} · {sim.location ?? 'Toàn quốc'}
                    </div>
                    <div className="mt-1.5 text-xs font-semibold text-indigo-600">
                      {formatSalary(sim.salaryMin, sim.salaryMax)}
                    </div>
                  </Link>
                ))}
              </div>
            </section>
          )}
        </div>

        {/* Cột phải: Điểm tương thích & Form ứng tuyển (M-02) */}
        <aside className="space-y-5">
          {detail.match && (
            <div className="rounded-2xl border border-indigo-200 bg-white p-5 shadow-xs">
              <div className="flex items-center justify-between">
                <h2 className="flex items-center gap-1.5 text-sm font-bold text-slate-900">
                  <Sparkles className="h-4 w-4 text-indigo-600" />
                  Độ phù hợp của bạn
                </h2>
                <span className="text-xl font-extrabold text-indigo-700">
                  {Math.round(detail.match.score)}%
                </span>
              </div>
              <div className="mt-2.5 h-2.5 w-full overflow-hidden rounded-full bg-slate-100">
                <div
                  className="h-full rounded-full bg-indigo-600 transition-all"
                  style={{ width: `${Math.min(100, Math.max(0, detail.match.score))}%` }}
                />
              </div>

              <div className="mt-4 space-y-3 text-xs">
                <div>
                  <div className="mb-1.5 font-semibold text-emerald-700">Kỹ năng khớp</div>
                  <div className="flex flex-wrap gap-1.5">
                    {detail.match.matchedSkills.length === 0 ? (
                      <span className="text-slate-400">Chưa có</span>
                    ) : (
                      detail.match.matchedSkills.map((sk) => (
                        <span
                          key={sk}
                          className="rounded-lg border border-emerald-200 bg-emerald-50 px-2 py-0.5 font-medium text-emerald-700"
                        >
                          ✓ {sk}
                        </span>
                      ))
                    )}
                  </div>
                </div>

                <div>
                  <div className="mb-1.5 font-semibold text-rose-700">Kỹ năng còn thiếu</div>
                  <div className="flex flex-wrap gap-1.5">
                    {detail.match.missingSkills.length === 0 ? (
                      <span className="text-emerald-600">Đáp ứng đủ kỹ năng yêu cầu!</span>
                    ) : (
                      detail.match.missingSkills.map((sk) => (
                        <span
                          key={sk}
                          className="rounded-lg border border-rose-200 bg-rose-50 px-2 py-0.5 font-medium text-rose-700"
                        >
                          + {sk}
                        </span>
                      ))
                    )}
                  </div>
                </div>
              </div>
            </div>
          )}

          {/* Khối Ứng tuyển */}
          <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
            <h2 className="text-base font-bold text-slate-900">Ứng tuyển vị trí này</h2>

            {!user ? (
              <div className="mt-3 space-y-3 text-sm text-slate-600">
                <p>Vui lòng đăng nhập bằng tài khoản Ứng viên để chọn CV và nộp hồ sơ.</p>
                <Link
                  to="/login"
                  className="block w-full rounded-xl bg-indigo-600 px-4 py-2.5 text-center text-sm font-semibold text-white hover:bg-indigo-700"
                >
                  Đăng nhập để ứng tuyển
                </Link>
              </div>
            ) : !isCandidate ? (
              <p className="mt-3 text-sm text-slate-500">
                Chỉ tài khoản vai trò Ứng viên mới có thể nộp hồ sơ.
              </p>
            ) : deadlinePassed ? (
              <div className="mt-3 rounded-xl border border-amber-200 bg-amber-50 p-3.5 text-sm text-amber-900">
                {UI_MESSAGES.MSG_09}
              </div>
            ) : alreadyApplied ? (
              <div className="mt-3 space-y-3">
                <div className="flex items-start gap-2 rounded-xl border border-emerald-200 bg-emerald-50 p-3.5 text-sm text-emerald-800">
                  <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{UI_MESSAGES.MSG_08}</span>
                </div>
                <Link
                  to="/candidate/applications"
                  className="block w-full rounded-xl border border-indigo-200 bg-indigo-50 px-4 py-2 text-center text-sm font-semibold text-indigo-700 hover:bg-indigo-100"
                >
                  Theo dõi tại Hồ sơ đã nộp (M-05) →
                </Link>
              </div>
            ) : cvs.length === 0 ? (
              <div className="mt-3 space-y-3 text-sm text-slate-600">
                <p>Bạn chưa có CV nào trong hệ thống. Hãy tải CV trước khi ứng tuyển.</p>
                <Link
                  to="/candidate/cvs"
                  className="block w-full rounded-xl bg-indigo-600 px-4 py-2.5 text-center text-sm font-semibold text-white hover:bg-indigo-700"
                >
                  Tải CV ngay (M-03)
                </Link>
              </div>
            ) : (
              <form onSubmit={handleApply} className="mt-4 space-y-4">
                <div>
                  <label className="mb-1 block text-xs font-semibold text-slate-700">
                    Chọn CV gửi kèm
                  </label>
                  <select
                    value={selectedCvId}
                    onChange={(e) => setSelectedCvId(e.target.value)}
                    className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                  >
                    {cvs.map((cv) => (
                      <option key={cv.cvId} value={String(cv.cvId)}>
                        {cv.fileName} {cv.isPrimary ? '(CV chính)' : ''}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label className="mb-1 block text-xs font-semibold text-slate-700">
                    Thư giới thiệu (không bắt buộc)
                  </label>
                  <textarea
                    rows={4}
                    maxLength={5000}
                    value={coverLetter}
                    onChange={(e) => setCoverLetter(e.target.value)}
                    placeholder="Giới thiệu ngắn về kinh nghiệm và lý do bạn phù hợp..."
                    className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                  />
                </div>

                <button
                  type="submit"
                  disabled={submitting}
                  className="flex w-full items-center justify-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                >
                  <Send className="h-4 w-4" />
                  {submitting ? 'Đang nộp hồ sơ...' : 'Ứng tuyển ngay'}
                </button>
              </form>
            )}
          </div>

          {/* Thông tin công ty */}
          <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs text-sm">
            <h3 className="font-bold text-slate-900">Về {detail.company.name}</h3>
            {detail.company.companySize && (
              <p className="mt-1 text-xs text-slate-500">Quy mô: {detail.company.companySize}</p>
            )}
            {detail.company.address && (
              <p className="mt-1 text-xs text-slate-600">Địa chỉ: {detail.company.address}</p>
            )}
            {detail.company.description && (
              <p className="mt-2 line-clamp-4 text-xs leading-relaxed text-slate-600">
                {detail.company.description}
              </p>
            )}
          </div>
        </aside>
      </div>
    </div>
  );
}

