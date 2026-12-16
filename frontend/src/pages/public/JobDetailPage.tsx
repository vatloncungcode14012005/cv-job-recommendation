import { useCallback, useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  ArrowRight,
  Bookmark,
  BookmarkCheck,
  Briefcase,
  Building2,
  Calendar,
  CheckCircle2,
  Clock,
  GraduationCap,
  MapPin,
  Send,
  Sparkles,
  Wallet,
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
      showToast('success', 'Ứng tuyển thành công! Bạn có thể theo dõi trạng thái tại Hồ sơ đã nộp.');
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
      <div className="ui-card mx-auto max-w-xl p-8 text-center">
        <p className="text-base font-bold text-rose-700">
          {error || 'Không tìm thấy tin tuyển dụng.'}
        </p>
        <Link
          to="/"
          className="mt-4 inline-flex items-center gap-1.5 text-sm font-bold text-[#6D4AFF] hover:underline"
        >
          <ArrowLeft className="h-4 w-4" />
          Quay lại danh sách việc làm
        </Link>
      </div>
    );
  }

  const deadlinePassed =
    detail.deadline != null && detail.deadline < new Date().toISOString().slice(0, 10);

  return (
    <div className="space-y-6">
      <Link
        to="/"
        className="inline-flex items-center gap-1.5 rounded-xl border border-[#EAE6F7] bg-white px-3.5 py-2 text-xs font-semibold text-[#4E4866] hover:border-[#D7CCFF] hover:bg-[#F4F1FF] hover:text-[#5B35F5]"
      >
        <ArrowLeft className="h-3.5 w-3.5" />
        Quay lại danh sách việc làm
      </Link>

      <div className="grid gap-6 lg:grid-cols-12">
        {/* Nội dung tin (trái 8/12) */}
        <div className="space-y-6 lg:col-span-8">
          <section className="ui-card p-6 sm:p-7">
            <div className="flex flex-wrap items-start justify-between gap-4">
              <div className="flex items-start gap-4">
                <div className="flex h-14 w-14 shrink-0 items-center justify-center rounded-2xl bg-gradient-to-br from-[#7B54FF] to-[#5B35F5] text-xl font-extrabold text-white shadow-md shadow-[#6D4AFF]/30">
                  {detail.company.name.charAt(0).toUpperCase()}
                </div>
                <div>
                  <h1 className="text-xl font-extrabold tracking-tight text-[#17112B] sm:text-2xl">
                    {detail.title}
                  </h1>
                  <div className="mt-2 flex flex-wrap items-center gap-3 text-sm text-[#6E6887]">
                    <span className="inline-flex items-center gap-1.5 font-bold text-[#17112B]">
                      <Building2 className="h-4 w-4 text-[#6D4AFF]" />
                      {detail.company.name}
                    </span>
                    <span className="inline-flex items-center gap-1">
                      <MapPin className="h-4 w-4 text-[#8F89A6]" />
                      {detail.location ?? 'Toàn quốc'}
                    </span>
                    <span className="inline-flex items-center gap-1">
                      <Calendar className="h-4 w-4 text-[#8F89A6]" />
                      Hạn nộp: {formatDate(detail.deadline)}
                    </span>
                  </div>
                </div>
              </div>

              {isCandidate && (
                <button
                  type="button"
                  onClick={handleToggleSave}
                  className={`inline-flex items-center gap-1.5 rounded-xl border px-4 py-2 text-sm font-semibold ${
                    isSaved
                      ? 'border-[#D7CCFF] bg-[#F4F1FF] text-[#5B35F5]'
                      : 'border-[#E2DDF4] bg-white text-[#4E4866] hover:bg-[#F8F7FC]'
                  }`}
                >
                  {isSaved ? <BookmarkCheck className="h-4 w-4" /> : <Bookmark className="h-4 w-4" />}
                  {isSaved ? 'Đã lưu' : 'Lưu tin'}
                </button>
              )}
            </div>

            {/* 4 ô thông số chính */}
            <div className="mt-6 grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
              <div className="rounded-2xl border border-[#EAE6F7] bg-[#F8F7FC] p-3.5">
                <div className="flex items-center gap-1.5 text-xs font-medium text-[#7F7996]">
                  <Wallet className="h-3.5 w-3.5 text-[#6D4AFF]" />
                  Mức lương
                </div>
                <div className="mt-1 text-sm font-extrabold text-[#5B35F5]">
                  {formatSalary(detail.salaryMin, detail.salaryMax)}
                </div>
              </div>
              <div className="rounded-2xl border border-[#EAE6F7] bg-[#F8F7FC] p-3.5">
                <div className="flex items-center gap-1.5 text-xs font-medium text-[#7F7996]">
                  <Briefcase className="h-3.5 w-3.5 text-[#6D4AFF]" />
                  Hình thức
                </div>
                <div className="mt-1 text-sm font-bold text-[#17112B]">
                  {labelWorkType(detail.workType)}
                </div>
              </div>
              <div className="rounded-2xl border border-[#EAE6F7] bg-[#F8F7FC] p-3.5">
                <div className="flex items-center gap-1.5 text-xs font-medium text-[#7F7996]">
                  <GraduationCap className="h-3.5 w-3.5 text-[#6D4AFF]" />
                  Cấp bậc
                </div>
                <div className="mt-1 text-sm font-bold text-[#17112B]">
                  {labelJobLevel(detail.jobLevel)}
                </div>
              </div>
              <div className="rounded-2xl border border-[#EAE6F7] bg-[#F8F7FC] p-3.5">
                <div className="flex items-center gap-1.5 text-xs font-medium text-[#7F7996]">
                  <Clock className="h-3.5 w-3.5 text-[#6D4AFF]" />
                  Kinh nghiệm
                </div>
                <div className="mt-1 text-sm font-bold text-[#17112B]">
                  {detail.minExperience != null ? `${detail.minExperience} năm` : 'Không yêu cầu'}
                </div>
              </div>
            </div>

            {detail.skills.length > 0 && (
              <div className="mt-6">
                <h2 className="text-sm font-bold text-[#17112B]">Kỹ năng yêu cầu</h2>
                <div className="mt-2.5 flex flex-wrap gap-2">
                  {detail.skills.map((skill) => (
                    <span
                      key={skill.categoryId}
                      className="rounded-xl border border-[#E2DDF4] bg-[#F8F7FC] px-3 py-1 text-xs font-semibold text-[#3C3554]"
                    >
                      {skill.name}
                      {skill.weight && skill.weight > 1 ? (
                        <span className="ml-1 text-[#6D4AFF]">· Ưu tiên x{skill.weight}</span>
                      ) : null}
                    </span>
                  ))}
                </div>
              </div>
            )}

            <div className="mt-6 space-y-6 border-t border-[#F2EFFA] pt-6 text-sm leading-relaxed text-[#4E4866]">
              <div>
                <h2 className="mb-2 text-base font-extrabold text-[#17112B]">Mô tả công việc</h2>
                <p className="whitespace-pre-line">{detail.description}</p>
              </div>
              {detail.requiredSkills && (
                <div>
                  <h2 className="mb-2 text-base font-extrabold text-[#17112B]">Yêu cầu ứng viên</h2>
                  <p className="whitespace-pre-line">{detail.requiredSkills}</p>
                </div>
              )}
            </div>
          </section>

          {/* Việc làm tương tự */}
          {similarJobs.length > 0 && (
            <section className="ui-card p-6">
              <h2 className="mb-4 text-base font-extrabold text-[#17112B]">Việc làm tương tự</h2>
              <div className="grid gap-3.5 sm:grid-cols-2">
                {similarJobs.map((sim) => (
                  <Link
                    key={sim.jobId}
                    to={`/jobs/${sim.jobId}`}
                    className="ui-card-hover flex flex-col justify-between rounded-2xl border border-[#EAE6F7] bg-[#FAF9FE] p-4 transition"
                  >
                    <div>
                      <div className="font-bold text-[#17112B]">{sim.title}</div>
                      <div className="mt-1 text-xs text-[#6E6887]">
                        {sim.companyName} · {sim.location ?? 'Toàn quốc'}
                      </div>
                    </div>
                    <div className="mt-3 flex items-center justify-between text-xs">
                      <span className="font-bold text-[#6D4AFF]">
                        {formatSalary(sim.salaryMin, sim.salaryMax)}
                      </span>
                      <ArrowRight className="h-3.5 w-3.5 text-[#8F89A6]" />
                    </div>
                  </Link>
                ))}
              </div>
            </section>
          )}
        </div>

        {/* Cột phải: Điểm tương thích, Form ứng tuyển & Công ty (4/12) */}
        <aside className="space-y-5 lg:col-span-4">
          {detail.match && (
            <div className="relative overflow-hidden rounded-3xl bg-gradient-to-br from-[#1C113D] via-[#2A185E] to-[#3B2182] p-5 text-white shadow-xl shadow-[#1C113D]/20">
              <div className="pointer-events-none absolute -right-8 -top-8 h-28 w-28 rounded-full bg-[#8866FF]/35 blur-2xl" />
              <div className="relative">
                <div className="flex items-center justify-between">
                  <h2 className="flex items-center gap-1.5 text-sm font-bold text-white">
                    <Sparkles className="h-4 w-4 text-[#C6B3FF]" />
                    Độ phù hợp của bạn
                  </h2>
                  <span className="text-2xl font-extrabold text-white">
                    {Math.round(detail.match.score)}%
                  </span>
                </div>
                <div className="mt-3 h-2 w-full overflow-hidden rounded-full bg-white/15">
                  <div
                    className="h-full rounded-full bg-gradient-to-r from-[#A58BFF] to-emerald-400 transition-all"
                    style={{ width: `${Math.min(100, Math.max(0, detail.match.score))}%` }}
                  />
                </div>

                <div className="mt-4 space-y-3 text-xs">
                  <div>
                    <div className="mb-1.5 font-semibold text-emerald-300">Kỹ năng khớp</div>
                    <div className="flex flex-wrap gap-1.5">
                      {detail.match.matchedSkills.length === 0 ? (
                        <span className="text-white/50">Chưa có</span>
                      ) : (
                        detail.match.matchedSkills.map((sk) => (
                          <span
                            key={sk}
                            className="rounded-lg bg-emerald-400/20 px-2 py-0.5 font-semibold text-emerald-100 ring-1 ring-emerald-300/30"
                          >
                            ✓ {sk}
                          </span>
                        ))
                      )}
                    </div>
                  </div>

                  <div>
                    <div className="mb-1.5 font-semibold text-rose-200">Kỹ năng còn thiếu</div>
                    <div className="flex flex-wrap gap-1.5">
                      {detail.match.missingSkills.length === 0 ? (
                        <span className="text-emerald-200">Đáp ứng đủ kỹ năng yêu cầu!</span>
                      ) : (
                        detail.match.missingSkills.map((sk) => (
                          <span
                            key={sk}
                            className="rounded-lg bg-rose-400/20 px-2 py-0.5 font-medium text-rose-100 ring-1 ring-rose-300/30"
                          >
                            + {sk}
                          </span>
                        ))
                      )}
                    </div>
                  </div>
                </div>
              </div>
            </div>
          )}

          {/* Khối Ứng tuyển */}
          <div className="ui-card p-5">
            <h2 className="text-base font-extrabold text-[#17112B]">Ứng tuyển vị trí này</h2>

            {!user ? (
              <div className="mt-3 space-y-3 text-sm text-[#6E6887]">
                <p>Vui lòng đăng nhập bằng tài khoản Ứng viên để chọn CV và nộp hồ sơ.</p>
                <Link
                  to="/login"
                  className="ui-btn-primary block w-full rounded-xl px-4 py-2.5 text-center text-sm font-bold"
                >
                  Đăng nhập để ứng tuyển
                </Link>
              </div>
            ) : !isCandidate ? (
              <p className="mt-3 text-sm text-[#7F7996]">
                Chỉ tài khoản vai trò Ứng viên mới có thể nộp hồ sơ.
              </p>
            ) : deadlinePassed ? (
              <div className="mt-3 rounded-2xl border border-amber-200 bg-amber-50 p-3.5 text-sm text-amber-900">
                {UI_MESSAGES.MSG_09}
              </div>
            ) : alreadyApplied ? (
              <div className="mt-3 space-y-3">
                <div className="flex items-start gap-2.5 rounded-2xl border border-emerald-200 bg-emerald-50 p-3.5 text-sm text-emerald-800">
                  <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{UI_MESSAGES.MSG_08}</span>
                </div>
                <Link
                  to="/candidate/applications"
                  className="flex w-full items-center justify-center gap-1.5 rounded-xl border border-[#D7CCFF] bg-[#F4F1FF] px-4 py-2.5 text-sm font-bold text-[#5B35F5] hover:bg-[#EAE4FF]"
                >
                  Theo dõi tại Hồ sơ đã nộp
                  <ArrowRight className="h-4 w-4" />
                </Link>
              </div>
            ) : cvs.length === 0 ? (
              <div className="mt-3 space-y-3 text-sm text-[#6E6887]">
                <p>Bạn chưa có CV nào trong hệ thống. Hãy tải CV trước khi ứng tuyển.</p>
                <Link
                  to="/candidate/cvs"
                  className="ui-btn-primary block w-full rounded-xl px-4 py-2.5 text-center text-sm font-bold"
                >
                  Tải CV ngay
                </Link>
              </div>
            ) : (
              <form onSubmit={handleApply} className="mt-4 space-y-4">
                <div>
                  <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">
                    Chọn CV gửi kèm
                  </label>
                  <select
                    value={selectedCvId}
                    onChange={(e) => setSelectedCvId(e.target.value)}
                    className="ui-input px-3 py-2.5 text-sm"
                  >
                    {cvs.map((cv) => (
                      <option key={cv.cvId} value={String(cv.cvId)}>
                        {cv.fileName} {cv.isPrimary ? '(CV chính)' : ''}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">
                    Thư giới thiệu (không bắt buộc)
                  </label>
                  <textarea
                    rows={4}
                    maxLength={5000}
                    value={coverLetter}
                    onChange={(e) => setCoverLetter(e.target.value)}
                    placeholder="Giới thiệu ngắn về kinh nghiệm và lý do bạn phù hợp..."
                    className="ui-input px-3.5 py-2.5 text-sm"
                  />
                </div>

                <button
                  type="submit"
                  disabled={submitting}
                  className="ui-btn-primary flex w-full items-center justify-center gap-2 rounded-xl px-4 py-2.5 text-sm font-bold disabled:opacity-60"
                >
                  <Send className="h-4 w-4" />
                  {submitting ? 'Đang nộp hồ sơ...' : 'Ứng tuyển ngay'}
                </button>
              </form>
            )}
          </div>

          {/* Thông tin công ty */}
          <div className="ui-card p-5 text-sm">
            <h3 className="font-extrabold text-[#17112B]">Về {detail.company.name}</h3>
            {detail.company.companySize && (
              <p className="mt-1.5 text-xs font-medium text-[#7F7996]">
                Quy mô: <span className="text-[#3C3554]">{detail.company.companySize}</span>
              </p>
            )}
            {detail.company.address && (
              <p className="mt-1 text-xs text-[#6E6887]">Địa chỉ: {detail.company.address}</p>
            )}
            {detail.company.description && (
              <p className="mt-2.5 line-clamp-4 text-xs leading-relaxed text-[#5E5878]">
                {detail.company.description}
              </p>
            )}
          </div>
        </aside>
      </div>
    </div>
  );
}
