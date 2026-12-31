import { useCallback, useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  AlertCircle,
  ArrowRight,
  Bookmark,
  BookmarkCheck,
  Briefcase,
  Building2,
  Calendar,
  CheckCircle2,
  EyeOff,
  FileText,
  Flame,
  MapPin,
  RefreshCw,
  Search,
  SlidersHorizontal,
  Sparkles,
  TrendingDown,
  TrendingUp,
  X,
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
import { LoadingSpinner, PageHeader, Pagination, StatusBadge } from '../../components/UiPrimitives';

export function HomePage() {
  const { user } = useAuth();
  const { showToast } = useToast();
  const [searchParams, setSearchParams] = useSearchParams();
  const isCandidate = user?.role === 'CANDIDATE';

  const urlQuery = searchParams.get('q') ?? '';

  // Bộ lọc tìm kiếm tin công khai
  const [industries, setIndustries] = useState<CategoryItem[]>([]);
  const [keyword, setKeyword] = useState(urlQuery);
  const [industryId, setIndustryId] = useState('');
  const [location, setLocation] = useState('');
  const [salaryMin, setSalaryMin] = useState('');
  const [workType, setWorkType] = useState('');
  const [jobsPage, setJobsPage] = useState<PageResponse<PublicJobListItem> | null>(null);
  const [loadingJobs, setLoadingJobs] = useState(true);

  // Dữ liệu phân hệ ứng viên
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
  }, []);

  useEffect(() => {
    setKeyword(urlQuery);
    void fetchPublicJobs(0, { q: urlQuery, ind: '', loc: '', sal: '', wt: '' });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [urlQuery]);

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
    if (urlQuery) {
      setSearchParams({});
    }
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

  const hasActiveFilters = Boolean(keyword || industryId || location || salaryMin || workType);
  const profileInitial = (profile?.fullName || user?.email || 'U').charAt(0).toUpperCase();

  return (
    <div className="space-y-7">
      {/* Header chào mừng kiểu Dashboard hiện đại */}
      <PageHeader
        title="Khám phá cơ hội"
        highlight="phù hợp tiếp theo"
        subtitle="Phân tích kỹ năng từ CV và chấm điểm tương thích minh bạch cho từng tin tuyển dụng."
        actions={
          isCandidate ? (
            <Link
              to="/candidate/cvs"
              className="ui-btn-primary inline-flex items-center gap-2 rounded-xl px-4 py-2.5 text-sm font-bold"
            >
              <FileText className="h-4 w-4" />
              Quản lý CV
            </Link>
          ) : !user ? (
            <Link
              to="/register"
              className="ui-btn-primary inline-flex items-center gap-2 rounded-xl px-4 py-2.5 text-sm font-bold"
            >
              <Sparkles className="h-4 w-4" />
              Nhận gợi ý AI miễn phí
            </Link>
          ) : null
        }
      />

      {/* Bộ lọc tìm kiếm đa tiêu chí */}
      <section className="ui-card p-4 sm:p-5">
        <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-[#6E6887]">
            <SlidersHorizontal className="h-3.5 w-3.5 text-[#6D4AFF]" />
            Tìm kiếm &amp; lọc việc làm
          </div>
          {hasActiveFilters && (
            <button
              type="button"
              onClick={handleResetFilters}
              className="inline-flex items-center gap-1 rounded-lg px-2.5 py-1 text-xs font-semibold text-[#6D4AFF] hover:bg-[#F4F1FF]"
            >
              <X className="h-3.5 w-3.5" />
              Xóa bộ lọc
            </button>
          )}
        </div>

        <form onSubmit={handleSearch} className="grid gap-3 sm:grid-cols-2 lg:grid-cols-6">
          <div className="relative lg:col-span-2">
            <Search className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-[#8F89A6]" />
            <input
              type="text"
              value={keyword}
              onChange={(e) => setKeyword(e.target.value)}
              placeholder="Chức danh, kỹ năng, mô tả..."
              className="ui-input py-2.5 pl-10 pr-3 text-sm"
            />
          </div>

          <select
            value={industryId}
            onChange={(e) => setIndustryId(e.target.value)}
            aria-label="Ngành nghề"
            className="ui-input px-3 py-2.5 text-sm"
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
            className="ui-input px-3.5 py-2.5 text-sm"
          />

          <select
            value={workType}
            onChange={(e) => setWorkType(e.target.value)}
            aria-label="Hình thức làm việc"
            className="ui-input px-3 py-2.5 text-sm"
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
              className="ui-input min-w-0 px-3 py-2.5 text-sm"
            />
            <button
              type="submit"
              className="ui-btn-primary shrink-0 rounded-xl px-4 py-2.5 text-sm font-bold"
            >
              Tìm
            </button>
          </div>
        </form>
      </section>

      {/* Phân hệ Ứng viên: Gợi ý Top-10, tóm tắt hồ sơ & việc làm đã lưu */}
      {isCandidate && (
        <div className="grid gap-6 lg:grid-cols-12">
          <div className="space-y-5 lg:col-span-8">
            {/* Thanh trạng thái hồ sơ & AI */}
            {profile?.profileStatus === 'CONFIRMED' ? (
              <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-[#D7CCFF] bg-gradient-to-r from-[#F4F1FF] to-white px-5 py-3.5 text-sm">
                <div className="flex items-center gap-2.5">
                  <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-xl bg-[#6D4AFF] text-white">
                    <CheckCircle2 className="h-4 w-4" />
                  </span>
                  <div>
                    <p className="font-bold text-[#17112B]">Hồ sơ AI đã sẵn sàng</p>
                    <p className="text-xs text-[#6E6887]">
                      {recoStatus?.lastGeneratedAt
                        ? `Gợi ý cập nhật lúc ${formatDateTime(recoStatus.lastGeneratedAt)}`
                        : 'Đang hiển thị Top-10 việc làm phù hợp nhất với CV của bạn.'}
                    </p>
                  </div>
                </div>
                <button
                  type="button"
                  disabled={refreshingReco}
                  onClick={handleRefreshRecommendations}
                  className="inline-flex items-center gap-1.5 rounded-xl border border-[#D7CCFF] bg-white px-3.5 py-2 text-xs font-bold text-[#5B35F5] hover:bg-[#F4F1FF] disabled:opacity-60"
                >
                  <RefreshCw className={`h-3.5 w-3.5 ${refreshingReco ? 'animate-spin' : ''}`} />
                  {refreshingReco ? 'Đang làm mới...' : 'Làm mới gợi ý'}
                </button>
              </div>
            ) : (
              <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-amber-200 bg-amber-50/90 px-5 py-4 text-sm text-amber-950">
                <div className="flex items-start gap-3">
                  <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-amber-600" />
                  <div>
                    <p className="font-bold">{UI_MESSAGES.MSG_06}</p>
                    <p className="mt-0.5 text-xs text-amber-800">
                      Hãy tạo hồ sơ, tải lên CV và xác nhận kỹ năng để nhận điểm tương thích Top-10.
                    </p>
                  </div>
                </div>
                <Link
                  to={profile ? '/candidate/cvs' : '/candidate/profile'}
                  className="rounded-xl bg-amber-600 px-4 py-2 text-xs font-bold text-white shadow-xs hover:bg-amber-700"
                >
                  {profile ? 'Tải CV & Xác nhận ngay' : 'Tạo hồ sơ ngay'}
                </Link>
              </div>
            )}

            {/* Danh sách gợi ý hoặc nhánh dự phòng */}
            {loadingReco ? (
              <LoadingSpinner label="Đang tải gợi ý việc làm..." />
            ) : recommendations && recommendations.items.length > 0 ? (
              <section className="space-y-3.5">
                <div className="flex items-center justify-between">
                  <h2 className="flex items-center gap-2 text-lg font-extrabold text-[#17112B]">
                    <span className="flex h-8 w-8 items-center justify-center rounded-xl bg-[#F4F1FF] text-[#6D4AFF]">
                      <Sparkles className="h-4 w-4" />
                    </span>
                    Gợi ý dành riêng cho bạn
                    <span className="rounded-full bg-[#F4F1FF] px-2.5 py-0.5 text-xs font-bold text-[#6D4AFF]">
                      {recommendations.items.length}
                    </span>
                  </h2>
                </div>

                {/* Chỉ báo cá nhân hóa từ hành vi (cột M & N) */}
                {(() => {
                  const bi = recommendations.behaviorInsight;
                  const hasStrongSignals =
                    bi != null && bi.savedCount + bi.appliedCount + bi.skippedCount > 0;
                  return hasStrongSignals ? (
                    <div className="flex flex-wrap items-center gap-2 rounded-2xl border border-[#D7CCFF]/80 bg-[#F8F6FF] px-4 py-2.5 text-xs text-[#3B2182]">
                      <TrendingUp className="h-3.5 w-3.5 shrink-0 text-[#6D4AFF]" />
                      <span className="font-semibold">
                        Đã cá nhân hóa từ hành vi {bi.windowDays} ngày qua:
                      </span>
                      <span className="rounded-full bg-white px-2 py-0.5 font-semibold text-[#5B35F5] ring-1 ring-[#D7CCFF]">
                        {bi.savedCount} đã lưu
                      </span>
                      <span className="rounded-full bg-white px-2 py-0.5 font-semibold text-emerald-700 ring-1 ring-emerald-200">
                        {bi.appliedCount} ứng tuyển
                      </span>
                      <span className="rounded-full bg-white px-2 py-0.5 font-semibold text-[#6E6887] ring-1 ring-[#E2DDF4]">
                        {bi.skippedCount} bỏ qua
                      </span>
                      {bi.adjustedItemsCount > 0 && (
                        <span className="text-[#5E5878]">
                          · đã tinh chỉnh thứ hạng{' '}
                          <strong className="text-[#3B2182]">{bi.adjustedItemsCount}</strong> tin
                        </span>
                      )}
                    </div>
                  ) : (
                    <div className="flex items-center gap-2 rounded-2xl border border-[#EAE6F7] bg-white/80 px-4 py-2 text-xs text-[#6E6887]">
                      <TrendingUp className="h-3.5 w-3.5 shrink-0 text-[#8F89A6]" />
                      <span>
                        Hệ thống tự động ghi nhận thao tác Lưu, Ứng tuyển và Bỏ qua để tinh chỉnh
                        thứ hạng gợi ý theo hành vi của bạn.
                      </span>
                    </div>
                  );
                })()}

                <div className="space-y-3.5">
                  {recommendations.items.map((item) => {
                    const isSaved = savedJobIds.has(item.jobId);
                    const scoreRounded = Math.round(item.score);
                    const isHighMatch = scoreRounded >= 75;
                    return (
                      <article
                        key={item.jobId}
                        className="ui-card ui-card-hover p-5 transition"
                      >
                        <div className="flex flex-wrap items-start justify-between gap-3">
                          <div className="flex min-w-0 items-start gap-3.5">
                            <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl bg-[#F4F1FF] text-sm font-extrabold text-[#6D4AFF]">
                              {item.company.charAt(0).toUpperCase()}
                            </div>
                            <div className="min-w-0">
                              <Link
                                to={`/jobs/${item.jobId}`}
                                className="block text-base font-bold text-[#17112B] hover:text-[#6D4AFF]"
                              >
                                {item.title}
                              </Link>
                              <div className="mt-1 flex flex-wrap items-center gap-3 text-xs text-[#6E6887]">
                                <span className="inline-flex items-center gap-1 font-medium text-[#4E4866]">
                                  <Building2 className="h-3.5 w-3.5 text-[#8F89A6]" />
                                  {item.company}
                                </span>
                                <span className="inline-flex items-center gap-1">
                                  <Calendar className="h-3.5 w-3.5 text-[#8F89A6]" />
                                  Hạn nộp: {formatDate(item.deadline)}
                                </span>
                              </div>
                            </div>
                          </div>

                          <div className="flex flex-col items-end gap-1.5">
                            <span
                              className={`inline-flex items-center gap-1 rounded-full px-3 py-1 text-xs font-extrabold ${
                                isHighMatch
                                  ? 'bg-emerald-50 text-emerald-700 ring-1 ring-emerald-200'
                                  : 'bg-[#F4F1FF] text-[#5B35F5] ring-1 ring-[#D7CCFF]'
                              }`}
                            >
                              <Sparkles className="h-3 w-3" />
                              {scoreRounded}% phù hợp
                            </span>
                            <div className="h-1.5 w-24 overflow-hidden rounded-full bg-[#EFEBF9]">
                              <div
                                className={`h-full rounded-full ${
                                  isHighMatch
                                    ? 'bg-emerald-500'
                                    : 'bg-gradient-to-r from-[#7B54FF] to-[#5B35F5]'
                                }`}
                                style={{ width: `${Math.min(100, Math.max(0, scoreRounded))}%` }}
                              />
                            </div>
                          </div>
                        </div>

                        {item.behaviorDelta != null &&
                          item.behaviorDelta !== 0 &&
                          item.behaviorReason && (
                            <div className="mt-3">
                              <span
                                className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-[11px] font-semibold ${
                                  item.behaviorDelta > 0
                                    ? 'border-[#D7CCFF] bg-[#F4F1FF] text-[#5B35F5]'
                                    : 'border-amber-200 bg-amber-50 text-amber-800'
                                }`}
                              >
                                {item.behaviorDelta > 0 ? (
                                  <TrendingUp className="h-3 w-3 shrink-0" />
                                ) : (
                                  <TrendingDown className="h-3 w-3 shrink-0" />
                                )}
                                {item.behaviorReason}
                              </span>
                            </div>
                          )}

                        {(item.matchedSkills.length > 0 || item.missingSkills.length > 0) && (
                          <div className="mt-3.5 flex flex-wrap gap-1.5">
                            {item.matchedSkills.map((sk) => (
                              <span
                                key={`m-${sk}`}
                                className="rounded-lg border border-emerald-200/80 bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-700"
                              >
                                ✓ {sk}
                              </span>
                            ))}
                            {item.missingSkills.map((sk) => (
                              <span
                                key={`x-${sk}`}
                                className="rounded-lg border border-rose-200/80 bg-rose-50 px-2.5 py-0.5 text-xs font-medium text-rose-700"
                              >
                                + Thiếu: {sk}
                              </span>
                            ))}
                          </div>
                        )}

                        <div className="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-[#F2EFFA] pt-3.5">
                          <div className="flex items-center gap-2">
                            <button
                              type="button"
                              onClick={() => handleToggleSave(item.jobId)}
                              className={`inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-semibold ${
                                isSaved
                                  ? 'border-[#D7CCFF] bg-[#F4F1FF] text-[#5B35F5]'
                                  : 'border-[#E6E1F5] bg-white text-[#5E5878] hover:bg-[#F8F7FC]'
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
                              className="inline-flex items-center gap-1.5 rounded-xl border border-[#E6E1F5] bg-white px-3 py-1.5 text-xs font-semibold text-[#6E6887] hover:bg-[#F8F7FC] hover:text-[#17112B]"
                            >
                              <EyeOff className="h-3.5 w-3.5" />
                              Bỏ qua
                            </button>
                          </div>

                          <Link
                            to={`/jobs/${item.jobId}`}
                            className="ui-btn-primary inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-bold"
                          >
                            Xem chi tiết &amp; Ứng tuyển
                            <ArrowRight className="h-3.5 w-3.5" />
                          </Link>
                        </div>
                      </article>
                    );
                  })}
                </div>
              </section>
            ) : (
              recommendations && (
                <section className="ui-card space-y-5 p-5">
                  {recommendations.fallback === 'NO_MATCH' && (
                    <div className="rounded-2xl border border-[#D7CCFF] bg-[#F4F1FF] p-4 text-sm text-[#2A166B]">
                      <p className="font-bold">{formatMsg07(recommendations.suggestedSkills)}</p>
                      {recommendations.suggestedSkills.length > 0 && (
                        <div className="mt-2.5 flex flex-wrap gap-1.5">
                          {recommendations.suggestedSkills.map((skill) => (
                            <span
                              key={skill}
                              className="rounded-lg border border-[#D7CCFF] bg-white px-2.5 py-1 text-xs font-semibold text-[#5B35F5]"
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
                        <h3 className="mb-3 text-sm font-bold text-[#17112B]">
                          Tin tuyển dụng mới nhất
                        </h3>
                        <div className="grid gap-3 sm:grid-cols-2">
                          {recommendations.fallbackItems.latestJobs.map((job) => (
                            <Link
                              key={job.jobId}
                              to={`/jobs/${job.jobId}`}
                              className="rounded-2xl border border-[#EAE6F7] p-3.5 transition hover:border-[#C9B9FF] hover:bg-[#FAF9FE]"
                            >
                              <div className="font-bold text-[#17112B]">{job.title}</div>
                              <div className="mt-1 text-xs text-[#6E6887]">
                                {job.company} · {job.location ?? 'Toàn quốc'}
                              </div>
                              <div className="mt-1.5 text-xs font-bold text-[#6D4AFF]">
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
                        <h3 className="mb-3 flex items-center gap-1.5 text-sm font-bold text-[#17112B]">
                          <Flame className="h-4 w-4 text-amber-500" />
                          Tin được xem nhiều
                        </h3>
                        <div className="grid gap-3 sm:grid-cols-2">
                          {recommendations.fallbackItems.mostViewedJobs.map((job) => (
                            <Link
                              key={job.jobId}
                              to={`/jobs/${job.jobId}`}
                              className="rounded-2xl border border-[#EAE6F7] p-3.5 transition hover:border-[#C9B9FF] hover:bg-[#FAF9FE]"
                            >
                              <div className="font-bold text-[#17112B]">{job.title}</div>
                              <div className="mt-1 text-xs text-[#6E6887]">
                                {job.company} · {job.location ?? 'Toàn quốc'}
                              </div>
                              <div className="mt-1.5 text-xs font-bold text-[#6D4AFF]">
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

          {/* Cột phải: Dark Violet Profile Card (kiểu ảnh 1) & Việc làm đã lưu */}
          <aside className="space-y-5 lg:col-span-4">
            <div className="relative overflow-hidden rounded-3xl bg-gradient-to-br from-[#1C113D] via-[#2A185E] to-[#3B2182] p-5 text-white shadow-xl shadow-[#1C113D]/20">
              <div className="pointer-events-none absolute -right-10 -top-10 h-32 w-32 rounded-full bg-[#8866FF]/30 blur-2xl" />
              <div className="relative">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-semibold uppercase tracking-wider text-white/60">
                    Hồ sơ của bạn
                  </span>
                  {profile && (
                    <StatusBadge
                      label={PROFILE_STATUS_META[profile.profileStatus].label}
                      className={PROFILE_STATUS_META[profile.profileStatus].className}
                    />
                  )}
                </div>

                <div className="mt-4 flex items-center gap-3.5">
                  <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl bg-white/15 text-lg font-extrabold text-white ring-1 ring-white/25">
                    {profileInitial}
                  </div>
                  <div className="min-w-0">
                    <div className="truncate text-base font-bold text-white">
                      {profile ? profile.fullName : user?.email}
                    </div>
                    <div className="truncate text-xs text-white/70">
                      {profile?.desiredPosition || 'Chưa cập nhật vị trí mong muốn'}
                    </div>
                  </div>
                </div>

                <div className="mt-5 grid grid-cols-2 gap-2.5">
                  <Link
                    to="/candidate/profile"
                    className="rounded-xl bg-white/12 px-3 py-2 text-center text-xs font-semibold text-white ring-1 ring-white/20 hover:bg-white/20"
                  >
                    Cập nhật hồ sơ
                  </Link>
                  <Link
                    to="/candidate/cvs"
                    className="rounded-xl bg-white px-3 py-2 text-center text-xs font-bold text-[#4A28CC] shadow-sm hover:bg-[#F4F1FF]"
                  >
                    Quản lý CV
                  </Link>
                </div>
              </div>
            </div>

            <div className="ui-card p-5">
              <div className="flex items-center justify-between">
                <h3 className="flex items-center gap-2 text-sm font-bold text-[#17112B]">
                  <BookmarkCheck className="h-4 w-4 text-[#6D4AFF]" />
                  Việc làm đã lưu
                </h3>
                <span className="rounded-full bg-[#F4F1FF] px-2 py-0.5 text-xs font-bold text-[#6D4AFF]">
                  {savedJobs.length}
                </span>
              </div>

              {savedJobs.length === 0 ? (
                <p className="mt-3 rounded-xl bg-[#F8F7FC] p-3.5 text-xs leading-relaxed text-[#7F7996]">
                  Bạn chưa lưu việc làm nào. Bấm &ldquo;Lưu tin&rdquo; ở danh sách gợi ý hoặc chi
                  tiết tin để theo dõi sau.
                </p>
              ) : (
                <div className="mt-3.5 space-y-2.5">
                  {savedJobs.map((job) => (
                    <div
                      key={job.jobId}
                      className="flex items-start justify-between gap-2 rounded-2xl border border-[#EAE6F7] bg-[#FAF9FE] p-3 text-xs transition hover:border-[#D7CCFF]"
                    >
                      <div className="min-w-0">
                        <Link
                          to={`/jobs/${job.jobId}`}
                          className="block truncate font-bold text-[#17112B] hover:text-[#6D4AFF]"
                        >
                          {job.title}
                        </Link>
                        <div className="mt-0.5 truncate text-[#6E6887]">{job.companyName}</div>
                        <span
                          className={`mt-1.5 inline-block rounded-full px-2 py-0.5 text-[10px] font-semibold ${
                            job.open
                              ? 'bg-emerald-50 text-emerald-700'
                              : 'bg-slate-200/70 text-slate-600'
                          }`}
                        >
                          {job.open ? 'Đang tuyển' : 'Đã đóng / Hết hạn'}
                        </span>
                      </div>
                      <button
                        type="button"
                        onClick={() => handleToggleSave(job.jobId)}
                        className="shrink-0 rounded-lg px-2 py-1 text-xs font-semibold text-rose-600 hover:bg-rose-50"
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

      {/* Danh sách tin tuyển dụng công khai */}
      <section className="ui-card p-5 sm:p-6">
        <div className="mb-5 flex flex-wrap items-center justify-between gap-2">
          <h2 className="flex items-center gap-2.5 text-lg font-extrabold text-[#17112B]">
            <span className="flex h-8 w-8 items-center justify-center rounded-xl bg-[#F4F1FF] text-[#6D4AFF]">
              <Briefcase className="h-4 w-4" />
            </span>
            Danh sách việc làm đang tuyển
          </h2>
          {jobsPage && (
            <span className="rounded-full bg-[#F8F7FC] px-3 py-1 text-xs font-semibold text-[#6E6887] ring-1 ring-[#EAE6F7]">
              {jobsPage.totalItems} tin phù hợp
            </span>
          )}
        </div>

        {loadingJobs ? (
          <LoadingSpinner label="Đang tải việc làm..." />
        ) : !jobsPage || jobsPage.items.length === 0 ? (
          <div className="rounded-2xl border border-dashed border-[#D7CCFF] bg-[#FAF9FE] py-12 text-center text-sm text-[#6E6887]">
            Không tìm thấy tin tuyển dụng nào khớp với bộ lọc hiện tại.
          </div>
        ) : (
          <>
            <div className="grid gap-4 md:grid-cols-2">
              {jobsPage.items.map((job) => (
                <article
                  key={job.jobId}
                  className="ui-card-hover flex flex-col justify-between rounded-2xl border border-[#EAE6F7] bg-white p-5 transition"
                >
                  <div>
                    <div className="flex items-start justify-between gap-3">
                      <div className="flex min-w-0 items-start gap-3">
                        <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl bg-[#F4F1FF] text-sm font-extrabold text-[#6D4AFF]">
                          {job.companyName.charAt(0).toUpperCase()}
                        </div>
                        <div className="min-w-0">
                          <Link
                            to={`/jobs/${job.jobId}`}
                            className="block text-base font-bold text-[#17112B] hover:text-[#6D4AFF]"
                          >
                            {job.title}
                          </Link>
                          <div className="mt-0.5 truncate text-xs font-medium text-[#6E6887]">
                            {job.companyName}
                          </div>
                        </div>
                      </div>
                      {isCandidate && (
                        <button
                          type="button"
                          onClick={() => handleToggleSave(job.jobId)}
                          title={savedJobIds.has(job.jobId) ? 'Bỏ lưu' : 'Lưu tin'}
                          className={`shrink-0 rounded-xl border p-2 transition ${
                            savedJobIds.has(job.jobId)
                              ? 'border-[#D7CCFF] bg-[#F4F1FF] text-[#6D4AFF]'
                              : 'border-[#EAE6F7] text-[#7F7996] hover:border-[#D7CCFF] hover:bg-[#F4F1FF] hover:text-[#6D4AFF]'
                          }`}
                        >
                          {savedJobIds.has(job.jobId) ? (
                            <BookmarkCheck className="h-4 w-4" />
                          ) : (
                            <Bookmark className="h-4 w-4" />
                          )}
                        </button>
                      )}
                    </div>

                    <div className="mt-3.5 flex flex-wrap items-center gap-2 text-xs">
                      <span className="inline-flex items-center gap-1 rounded-lg bg-[#F8F7FC] px-2.5 py-1 font-medium text-[#4E4866]">
                        <MapPin className="h-3.5 w-3.5 text-[#8F89A6]" />
                        {job.location ?? 'Toàn quốc'}
                      </span>
                      <span className="rounded-lg bg-[#F8F7FC] px-2.5 py-1 font-medium text-[#4E4866]">
                        {labelWorkType(job.workType)}
                      </span>
                      <span className="rounded-lg bg-[#F4F1FF] px-2.5 py-1 font-bold text-[#5B35F5]">
                        {formatSalary(job.salaryMin, job.salaryMax)}
                      </span>
                    </div>

                    {job.skills.length > 0 && (
                      <div className="mt-3 flex flex-wrap gap-1.5">
                        {job.skills.slice(0, 5).map((skill) => (
                          <span
                            key={skill}
                            className="rounded-lg border border-[#EFEBF9] bg-[#FAF9FE] px-2 py-0.5 text-xs font-medium text-[#4E4866]"
                          >
                            {skill}
                          </span>
                        ))}
                      </div>
                    )}
                  </div>

                  <div className="mt-4 flex items-center justify-between border-t border-[#F2EFFA] pt-3 text-xs">
                    <span className="inline-flex items-center gap-1 text-[#7F7996]">
                      <Calendar className="h-3.5 w-3.5" />
                      Hạn: {formatDate(job.deadline)}
                    </span>
                    <Link
                      to={`/jobs/${job.jobId}`}
                      className="inline-flex items-center gap-1 font-bold text-[#6D4AFF] hover:text-[#4A28CC]"
                    >
                      Xem chi tiết
                      <ArrowRight className="h-3.5 w-3.5" />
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
