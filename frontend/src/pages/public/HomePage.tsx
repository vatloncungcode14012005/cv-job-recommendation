import { useCallback, useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertCircle,
  Bookmark,
  BookmarkCheck,
  Briefcase,
  Building2,
  Calendar,
  EyeOff,
  Flame,
  MapPin,
  RefreshCw,
  Search,
  Sparkles,
  UserCircle2,
} from 'lucide-react';
import { ApiClientError, apiClient } from '../../lib/apiClient';
import {
  formatDate,
  formatDateTime,
  formatSalary,
  labelWorkType,
  PROFILE_STATUS_META,
  WORK_TYPE_LABELS,
} from '../../lib/format';
import { formatMsg07, UI_MESSAGES } from '../../lib/messages';
import { useAuth } from '../../contexts/authContext';
import { useToast } from '../../contexts/toastContext';
import type {
  CategoryItem,
  HoSoResponse,
  PageResponse,
  PublicJobListItem,
  RecommendationResponse,
  RecommendationStatusResponse,
  SavedJobItem,
  WorkType,
} from '../../types/api';
import { LoadingSpinner, Pagination, StatusBadge } from '../../components/UiPrimitives';

export function HomePage() {
  const { user } = useAuth();
  const { showToast } = useToast();
  const isCandidate = user?.role === 'CANDIDATE';

  // Bộ lọc tìm kiếm tin công khai
  const [industries, setIndustries] = useState<CategoryItem[]>([]);
  const [keyword, setKeyword] = useState('');
  const [industryId, setIndustryId] = useState('');
  const [location, setLocation] = useState('');
  const [salaryMin, setSalaryMin] = useState('');
  const [workType, setWorkType] = useState('');
  const [jobsPage, setJobsPage] = useState<PageResponse<PublicJobListItem> | null>(null);
  const [loadingJobs, setLoadingJobs] = useState(true);

  // Dữ liệu phân hệ ứng viên (M-01)
  const [profile, setProfile] = useState<HoSoResponse | null>(null);
  const [recommendations, setRecommendations] = useState<RecommendationResponse | null>(null);
  const [recoStatus, setRecoStatus] = useState<RecommendationStatusResponse | null>(null);
  const [savedJobs, setSavedJobs] = useState<SavedJobItem[]>([]);
  const [loadingReco, setLoadingReco] = useState(false);
  const [refreshingReco, setRefreshingReco] = useState(false);

  const fetchPublicJobs = useCallback(
    async (
      targetPage: number,
      filters?: {
        q: string;
        ind: string;
        loc: string;
        sal: string;
        wt: string;
      }
    ) => {
      setLoadingJobs(true);
      const q = filters ? filters.q : keyword;
      const ind = filters ? filters.ind : industryId;
      const loc = filters ? filters.loc : location;
      const sal = filters ? filters.sal : salaryMin;
      const wt = filters ? filters.wt : workType;

      const params = new URLSearchParams();
      params.set('page', String(targetPage));
      params.set('size', '10');
      if (q.trim()) params.set('q', q.trim());
      if (ind) params.set('industryId', ind);
      if (loc.trim()) params.set('location', loc.trim());
      if (sal.trim()) params.set('salaryMin', sal.trim());
      if (wt) params.set('workType', wt);

      try {
        const res = await apiClient.get<PageResponse<PublicJobListItem>>(
          `/api/v1/jobs?${params.toString()}`
        );
        setJobsPage(res);
      } catch (err) {
        showToast(
          'error',
          err instanceof ApiClientError ? err.userMessage : 'Không tải được danh sách việc làm.'
        );
      } finally {
        setLoadingJobs(false);
      }
    },
    [industryId, keyword, location, salaryMin, showToast, workType]
  );

  const loadCandidateSection = useCallback(async () => {
    if (!isCandidate) {
      setProfile(null);
      setRecommendations(null);
      setRecoStatus(null);
      setSavedJobs([]);
      return;
    }
    setLoadingReco(true);
    try {
      const [recoRes, statusRes, savedRes] = await Promise.all([
        apiClient.get<RecommendationResponse>(
          '/api/v1/candidates/me/recommendations?limit=10&includeMissingSkills=true'
        ),
        apiClient.get<RecommendationStatusResponse>('/api/v1/candidates/me/recommendations/status'),
        apiClient.get<SavedJobItem[]>('/api/v1/candidates/me/saved-jobs').catch(() => []),
      ]);
      setRecommendations(recoRes);
      setRecoStatus(statusRes);
      setSavedJobs(savedRes);

      try {
        const prof = await apiClient.get<HoSoResponse>('/api/v1/candidates/me/profile');
        setProfile(prof);
      } catch (err) {
        if (err instanceof ApiClientError && err.code === 'HOSO_NOT_FOUND') {
          setProfile(null);
        }
      }
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không tải được gợi ý việc làm.'
      );
    } finally {
      setLoadingReco(false);
    }
  }, [isCandidate, showToast]);

  useEffect(() => {
    void apiClient
      .get<CategoryItem[]>('/api/v1/categories?type=INDUSTRY')
      .then(setIndustries)
      .catch(() => setIndustries([]));
    void fetchPublicJobs(0, { q: '', ind: '', loc: '', sal: '', wt: '' });
  }, [fetchPublicJobs]);

  useEffect(() => {
    void loadCandidateSection();
  }, [loadCandidateSection]);

  const handleSearch = (event: FormEvent) => {
    event.preventDefault();
    void fetchPublicJobs(0);
  };

  const handleResetFilters = () => {
    setKeyword('');
    setIndustryId('');
    setLocation('');
    setSalaryMin('');
    setWorkType('');
    void fetchPublicJobs(0, { q: '', ind: '', loc: '', sal: '', wt: '' });
  };

  const savedJobIds = new Set(savedJobs.map((j) => j.jobId));

  const handleToggleSave = async (jobId: number) => {
    if (!isCandidate) return;
    const isSaved = savedJobIds.has(jobId);
    try {
      if (isSaved) {
        await apiClient.del(`/api/v1/candidates/me/saved-jobs/${jobId}`);
        setSavedJobs((prev) => prev.filter((item) => item.jobId !== jobId));
        showToast('info', 'Đã bỏ lưu việc làm.');
      } else {
        await apiClient.post(`/api/v1/candidates/me/saved-jobs/${jobId}`);
        const refreshed = await apiClient.get<SavedJobItem[]>('/api/v1/candidates/me/saved-jobs');
        setSavedJobs(refreshed);
        showToast('success', 'Đã lưu việc làm.');
      }
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không thể cập nhật việc làm đã lưu.'
      );
    }
  };

  const handleSkipJob = async (jobId: number) => {
    try {
      await apiClient.post('/api/v1/feedback', { jobId, action: 'SKIP' });
      showToast('info', 'Đã ghi nhận bỏ qua tin này để điều chỉnh gợi ý.');
      await loadCandidateSection();
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không thể ghi nhận phản hồi.'
      );
    }
  };

  const handleRefreshRecommendations = async () => {
    setRefreshingReco(true);
    try {
      await apiClient.post('/api/v1/candidates/me/recommendations/refresh');
      showToast('success', 'Đã làm mới danh sách gợi ý.');
      await loadCandidateSection();
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không thể làm mới gợi ý.'
      );
    } finally {
      setRefreshingReco(false);
    }
  };

  return (
    <div className="space-y-8">
      {/* Banner tìm kiếm đa tiêu chí (FR-16, UC-04) */}
      <section className="rounded-3xl bg-gradient-to-br from-indigo-700 via-indigo-600 to-violet-700 p-6 text-white shadow-md sm:p-8">
        <div className="max-w-3xl">
          <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">
            Tìm việc làm phù hợp dựa trên CV của bạn
          </h1>
          <p className="mt-2 text-sm text-indigo-100 sm:text-base">
            Phân tích kỹ năng, kinh nghiệm từ CV và chấm điểm tương thích minh bạch cho từng tin tuyển
            dụng.
          </p>
        </div>

        <form
          onSubmit={handleSearch}
          className="mt-6 grid gap-3 rounded-2xl bg-white p-3.5 text-slate-900 shadow-lg sm:grid-cols-2 lg:grid-cols-6"
        >
          <div className="relative lg:col-span-2">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={keyword}
              onChange={(e) => setKeyword(e.target.value)}
              placeholder="Chức danh, kỹ năng, mô tả..."
              className="w-full rounded-xl border border-slate-200 py-2 pl-9 pr-3 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <select
            value={industryId}
            onChange={(e) => setIndustryId(e.target.value)}
            aria-label="Ngành nghề"
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
          >
            <option value="">Tất cả ngành nghề</option>
            {industries.map((ind) => (
              <option key={ind.categoryId} value={String(ind.categoryId)}>
                {ind.name}
              </option>
            ))}
          </select>

          <input
            type="text"
            value={location}
            onChange={(e) => setLocation(e.target.value)}
            placeholder="Địa điểm..."
            className="rounded-xl border border-slate-200 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
          />

          <select
            value={workType}
            onChange={(e) => setWorkType(e.target.value)}
            aria-label="Hình thức làm việc"
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
          >
            <option value="">Mọi hình thức</option>
            {(Object.keys(WORK_TYPE_LABELS) as WorkType[]).map((wt) => (
              <option key={wt} value={wt}>
                {WORK_TYPE_LABELS[wt]}
              </option>
            ))}
          </select>

          <div className="flex gap-2">
            <input
              type="number"
              min={0}
              step={1000000}
              value={salaryMin}
              onChange={(e) => setSalaryMin(e.target.value)}
              placeholder="Lương tối thiểu"
              className="w-full min-w-0 rounded-xl border border-slate-200 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
            <button
              type="submit"
              className="shrink-0 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700"
            >
              Tìm
            </button>
          </div>
        </form>

        {(keyword || industryId || location || salaryMin || workType) && (
          <button
            type="button"
            onClick={handleResetFilters}
            className="mt-2.5 text-xs font-medium text-indigo-100 underline hover:text-white"
          >
            Xóa bộ lọc tìm kiếm
          </button>
        )}
      </section>

      {/* Phân hệ Ứng viên: Gợi ý Top-10, tóm tắt hồ sơ & việc làm đã lưu */}
      {isCandidate && (
        <div className="grid gap-6 lg:grid-cols-3">
          <div className="space-y-5 lg:col-span-2">
            {/* Dải nhắc trạng thái hồ sơ (BR-03, UC-10 E1) */}
            {profile?.profileStatus === 'CONFIRMED' ? (
              <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-emerald-200 bg-emerald-50 px-5 py-3.5 text-sm text-emerald-900">
                <div className="flex items-center gap-2">
                  <Sparkles className="h-4 w-4 text-emerald-700" />
                  <span>
                    <strong>Hồ sơ đã xác nhận.</strong>{' '}
                    {recoStatus?.lastGeneratedAt
                      ? `Gợi ý cập nhật lúc ${formatDateTime(recoStatus.lastGeneratedAt)}.`
                      : 'Hệ thống đang hiển thị Top-10 việc làm phù hợp nhất.'}
                  </span>
                </div>
                <button
                  type="button"
                  disabled={refreshingReco}
                  onClick={handleRefreshRecommendations}
                  className="inline-flex items-center gap-1.5 rounded-xl border border-emerald-300 bg-white px-3 py-1.5 text-xs font-semibold text-emerald-800 hover:bg-emerald-100 disabled:opacity-60"
                >
                  <RefreshCw className={`h-3.5 w-3.5 ${refreshingReco ? 'animate-spin' : ''}`} />
                  {refreshingReco ? 'Đang làm mới...' : 'Làm mới gợi ý'}
                </button>
              </div>
            ) : (
              <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-amber-200 bg-amber-50 px-5 py-4 text-sm text-amber-900">
                <div className="flex items-start gap-2.5">
                  <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-amber-700" />
                  <div>
                    <p className="font-semibold">{UI_MESSAGES.MSG_06}</p>
                    <p className="mt-0.5 text-xs text-amber-800">
                      Hãy tạo hồ sơ, tải lên CV và xác nhận kỹ năng để nhận điểm tương thích Top-10.
                    </p>
                  </div>
                </div>
                <Link
                  to={profile ? '/candidate/cvs' : '/candidate/profile'}
                  className="rounded-xl bg-amber-600 px-4 py-2 text-xs font-semibold text-white hover:bg-amber-700"
                >
                  {profile ? 'Tải CV & Xác nhận ngay' : 'Tạo hồ sơ ngay'}
                </Link>
              </div>
            )}

            {/* Danh sách gợi ý hoặc nhánh dự phòng */}
            {loadingReco ? (
              <LoadingSpinner label="Đang tải gợi ý việc làm..." />
            ) : recommendations && recommendations.items.length > 0 ? (
              <section className="space-y-3">
                <div className="flex items-center justify-between">
                  <h2 className="flex items-center gap-2 text-lg font-bold text-slate-900">
                    <Sparkles className="h-5 w-5 text-indigo-600" />
                    Gợi ý việc làm dành riêng cho bạn ({recommendations.items.length})
                  </h2>
                </div>

                <div className="space-y-3">
                  {recommendations.items.map((item) => {
                    const isSaved = savedJobIds.has(item.jobId);
                    const scoreRounded = Math.round(item.score);
                    return (
                      <article
                        key={item.jobId}
                        className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs transition hover:border-indigo-200"
                      >
                        <div className="flex flex-wrap items-start justify-between gap-3">
                          <div>
                            <Link
                              to={`/jobs/${item.jobId}`}
                              className="text-base font-bold text-slate-900 hover:text-indigo-600"
                            >
                              {item.title}
                            </Link>
                            <div className="mt-1 flex flex-wrap items-center gap-3 text-xs text-slate-500">
                              <span className="inline-flex items-center gap-1">
                                <Building2 className="h-3.5 w-3.5" />
                                {item.company}
                              </span>
                              <span className="inline-flex items-center gap-1">
                                <Calendar className="h-3.5 w-3.5" />
                                Hạn nộp: {formatDate(item.deadline)}
                              </span>
                            </div>
                          </div>

                          <div className="flex items-center gap-2">
                            <span
                              className={`rounded-xl px-3 py-1.5 text-sm font-bold ${
                                scoreRounded >= 75
                                  ? 'bg-emerald-50 text-emerald-700'
                                  : 'bg-indigo-50 text-indigo-700'
                              }`}
                            >
                              {scoreRounded}% phù hợp
                            </span>
                          </div>
                        </div>

                        {(item.matchedSkills.length > 0 || item.missingSkills.length > 0) && (
                          <div className="mt-3 flex flex-wrap gap-1.5">
                            {item.matchedSkills.map((sk) => (
                              <span
                                key={`m-${sk}`}
                                className="rounded-lg border border-emerald-200 bg-emerald-50 px-2 py-0.5 text-xs font-medium text-emerald-700"
                              >
                                ✓ {sk}
                              </span>
                            ))}
                            {item.missingSkills.map((sk) => (
                              <span
                                key={`x-${sk}`}
                                className="rounded-lg border border-rose-200 bg-rose-50 px-2 py-0.5 text-xs font-medium text-rose-700"
                              >
                                + Thiếu: {sk}
                              </span>
                            ))}
                          </div>
                        )}

                        <div className="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-slate-100 pt-3">
                          <div className="flex items-center gap-2">
                            <button
                              type="button"
                              onClick={() => handleToggleSave(item.jobId)}
                              className={`inline-flex items-center gap-1 rounded-lg border px-2.5 py-1.5 text-xs font-medium ${
                                isSaved
                                  ? 'border-indigo-200 bg-indigo-50 text-indigo-700'
                                  : 'border-slate-200 text-slate-600 hover:bg-slate-50'
                              }`}
                            >
                              {isSaved ? (
                                <BookmarkCheck className="h-3.5 w-3.5" />
                              ) : (
                                <Bookmark className="h-3.5 w-3.5" />
                              )}
                              {isSaved ? 'Đã lưu' : 'Lưu tin'}
                            </button>
                            <button
                              type="button"
                              onClick={() => handleSkipJob(item.jobId)}
                              className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1.5 text-xs font-medium text-slate-600 hover:bg-slate-50"
                            >
                              <EyeOff className="h-3.5 w-3.5" />
                              Bỏ qua
                            </button>
                          </div>

                          <Link
                            to={`/jobs/${item.jobId}`}
                            className="rounded-xl bg-indigo-600 px-4 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
                          >
                            Xem chi tiết &amp; Ứng tuyển
                          </Link>
                        </div>
                      </article>
                    );
                  })}
                </div>
              </section>
            ) : (
              recommendations && (
                <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
                  {recommendations.fallback === 'NO_MATCH' && (
                    <div className="rounded-xl border border-indigo-200 bg-indigo-50 p-4 text-sm text-indigo-900">
                      <p className="font-semibold">
                        {formatMsg07(recommendations.suggestedSkills)}
                      </p>
                      {recommendations.suggestedSkills.length > 0 && (
                        <div className="mt-2.5 flex flex-wrap gap-1.5">
                          {recommendations.suggestedSkills.map((skill) => (
                            <span
                              key={skill}
                              className="rounded-lg border border-indigo-200 bg-white px-2.5 py-1 text-xs font-semibold text-indigo-700"
                            >
                              + {skill}
                            </span>
                          ))}
                        </div>
                      )}
                    </div>
                  )}

                  {recommendations.fallbackItems?.latestJobs &&
                    recommendations.fallbackItems.latestJobs.length > 0 && (
                      <div>
                        <h3 className="mb-2.5 text-sm font-bold text-slate-900">
                          Tin tuyển dụng mới nhất
                        </h3>
                        <div className="grid gap-3 sm:grid-cols-2">
                          {recommendations.fallbackItems.latestJobs.map((job) => (
                            <Link
                              key={job.jobId}
                              to={`/jobs/${job.jobId}`}
                              className="rounded-xl border border-slate-200 p-3.5 transition hover:border-indigo-300"
                            >
                              <div className="font-semibold text-slate-900">{job.title}</div>
                              <div className="mt-1 text-xs text-slate-500">
                                {job.company} · {job.location ?? 'Toàn quốc'}
                              </div>
                              <div className="mt-1 text-xs font-medium text-indigo-600">
                                {formatSalary(job.salaryMin, job.salaryMax)}
                              </div>
                            </Link>
                          ))}
                        </div>
                      </div>
                    )}

                  {recommendations.fallbackItems?.mostViewedJobs &&
                    recommendations.fallbackItems.mostViewedJobs.length > 0 && (
                      <div>
                        <h3 className="mb-2.5 flex items-center gap-1.5 text-sm font-bold text-slate-900">
                          <Flame className="h-4 w-4 text-amber-500" />
                          Tin được xem nhiều
                        </h3>
                        <div className="grid gap-3 sm:grid-cols-2">
                          {recommendations.fallbackItems.mostViewedJobs.map((job) => (
                            <Link
                              key={job.jobId}
                              to={`/jobs/${job.jobId}`}
                              className="rounded-xl border border-slate-200 p-3.5 transition hover:border-indigo-300"
                            >
                              <div className="font-semibold text-slate-900">{job.title}</div>
                              <div className="mt-1 text-xs text-slate-500">
                                {job.company} · {job.location ?? 'Toàn quốc'}
                              </div>
                              <div className="mt-1 text-xs font-medium text-indigo-600">
                                {formatSalary(job.salaryMin, job.salaryMax)}
                              </div>
                            </Link>
                          ))}
                        </div>
                      </div>
                    )}
                </section>
              )
            )}
          </div>

          {/* Cột phải: Tóm tắt hồ sơ & Việc làm đã lưu */}
          <aside className="space-y-5">
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
              <div className="flex items-start justify-between gap-2">
                <div className="flex items-center gap-2.5">
                  <UserCircle2 className="h-9 w-9 text-indigo-600" />
                  <div>
                    <div className="text-sm font-bold text-slate-900">
                      {profile ? profile.fullName : user?.email}
                    </div>
                    <div className="text-xs text-slate-500">
                      {profile?.desiredPosition || 'Chưa cập nhật vị trí'}
                    </div>
                  </div>
                </div>
                {profile && (
                  <StatusBadge
                    label={PROFILE_STATUS_META[profile.profileStatus].label}
                    className={PROFILE_STATUS_META[profile.profileStatus].className}
                  />
                )}
              </div>

              <div className="mt-4 grid grid-cols-2 gap-2">
                <Link
                  to="/candidate/profile"
                  className="rounded-xl border border-slate-300 px-3 py-2 text-center text-xs font-semibold text-slate-700 hover:bg-slate-50"
                >
                  Cập nhật (M-04)
                </Link>
                <Link
                  to="/candidate/cvs"
                  className="rounded-xl bg-indigo-50 px-3 py-2 text-center text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
                >
                  Quản lý CV (M-03)
                </Link>
              </div>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
              <h3 className="flex items-center gap-2 text-sm font-bold text-slate-900">
                <BookmarkCheck className="h-4 w-4 text-indigo-600" />
                Việc làm đã lưu ({savedJobs.length})
              </h3>
              {savedJobs.length === 0 ? (
                <p className="mt-2 text-xs text-slate-500">
                  Bạn chưa lưu việc làm nào. Bấm &ldquo;Lưu tin&rdquo; ở gợi ý hoặc chi tiết tin.
                </p>
              ) : (
                <div className="mt-3 space-y-2.5">
                  {savedJobs.map((job) => (
                    <div
                      key={job.jobId}
                      className="flex items-start justify-between gap-2 rounded-xl border border-slate-200 p-3 text-xs"
                    >
                      <div className="min-w-0">
                        <Link
                          to={`/jobs/${job.jobId}`}
                          className="block truncate font-semibold text-slate-900 hover:text-indigo-600"
                        >
                          {job.title}
                        </Link>
                        <div className="mt-0.5 truncate text-slate-500">{job.companyName}</div>
                        <span
                          className={`mt-1 inline-block rounded px-1.5 py-0.5 text-[10px] font-medium ${
                            job.open
                              ? 'bg-emerald-50 text-emerald-700'
                              : 'bg-slate-100 text-slate-600'
                          }`}
                        >
                          {job.open ? 'Đang tuyển' : 'Đã đóng / Hết hạn'}
                        </span>
                      </div>
                      <button
                        type="button"
                        onClick={() => handleToggleSave(job.jobId)}
                        className="shrink-0 text-xs font-medium text-rose-600 hover:underline"
                      >
                        Bỏ lưu
                      </button>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </aside>
        </div>
      )}

      {/* Danh sách tin tuyển dụng công khai (dùng cho cả Khách và Ứng viên) */}
      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs">
        <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
          <h2 className="flex items-center gap-2 text-lg font-bold text-slate-900">
            <Briefcase className="h-5 w-5 text-indigo-600" />
            Danh sách việc làm đang tuyển
          </h2>
          {jobsPage && (
            <span className="text-xs text-slate-500">Tìm thấy {jobsPage.totalItems} tin phù hợp</span>
          )}
        </div>

        {loadingJobs ? (
          <LoadingSpinner label="Đang tải việc làm..." />
        ) : !jobsPage || jobsPage.items.length === 0 ? (
          <div className="rounded-xl border border-dashed border-slate-300 py-10 text-center text-sm text-slate-500">
            Không tìm thấy tin tuyển dụng nào khớp với bộ lọc hiện tại.
          </div>
        ) : (
          <>
            <div className="grid gap-4 md:grid-cols-2">
              {jobsPage.items.map((job) => (
                <article
                  key={job.jobId}
                  className="flex flex-col justify-between rounded-2xl border border-slate-200 p-4 transition hover:border-indigo-300 hover:shadow-xs"
                >
                  <div>
                    <div className="flex items-start justify-between gap-2">
                      <div>
                        <Link
                          to={`/jobs/${job.jobId}`}
                          className="text-base font-bold text-slate-900 hover:text-indigo-600"
                        >
                          {job.title}
                        </Link>
                        <div className="mt-1 text-xs font-medium text-slate-600">
                          {job.companyName}
                        </div>
                      </div>
                      {isCandidate && (
                        <button
                          type="button"
                          onClick={() => handleToggleSave(job.jobId)}
                          title={savedJobIds.has(job.jobId) ? 'Bỏ lưu' : 'Lưu tin'}
                          className="rounded-lg border border-slate-200 p-1.5 text-slate-500 hover:bg-slate-50 hover:text-indigo-600"
                        >
                          {savedJobIds.has(job.jobId) ? (
                            <BookmarkCheck className="h-4 w-4 text-indigo-600" />
                          ) : (
                            <Bookmark className="h-4 w-4" />
                          )}
                        </button>
                      )}
                    </div>

                    <div className="mt-3 flex flex-wrap gap-3 text-xs text-slate-500">
                      <span className="inline-flex items-center gap-1">
                        <MapPin className="h-3.5 w-3.5" />
                        {job.location ?? 'Toàn quốc'}
                      </span>
                      <span>{labelWorkType(job.workType)}</span>
                      <span className="font-semibold text-indigo-700">
                        {formatSalary(job.salaryMin, job.salaryMax)}
                      </span>
                    </div>

                    {job.skills.length > 0 && (
                      <div className="mt-3 flex flex-wrap gap-1.5">
                        {job.skills.slice(0, 5).map((skill) => (
                          <span
                            key={skill}
                            className="rounded-lg bg-slate-100 px-2 py-0.5 text-xs text-slate-700"
                          >
                            {skill}
                          </span>
                        ))}
                      </div>
                    )}
                  </div>

                  <div className="mt-4 flex items-center justify-between border-t border-slate-100 pt-3 text-xs">
                    <span className="text-slate-500">Hạn: {formatDate(job.deadline)}</span>
                    <Link
                      to={`/jobs/${job.jobId}`}
                      className="font-semibold text-indigo-600 hover:underline"
                    >
                      Xem chi tiết →
                    </Link>
                  </div>
                </article>
              ))}
            </div>

            <Pagination
              page={jobsPage.page}
              totalPages={jobsPage.totalPages}
              totalItems={jobsPage.totalItems}
              onPageChange={(nextPage) => void fetchPublicJobs(nextPage)}
            />
          </>
        )}
      </section>
    </div>
  );
}

