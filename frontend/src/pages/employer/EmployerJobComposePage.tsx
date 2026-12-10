import { useCallback, useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  AlertTriangle,
  Building2,
  Lock,
  Plus,
  Save,
  Send,
  Trash2,
  XCircle,
} from 'lucide-react';
import { ApiClientError, apiClient } from '../../lib/apiClient';
import { JOB_LEVEL_LABELS, JOB_STATUS_META, WORK_TYPE_LABELS } from '../../lib/format';
import { formatMsg11, UI_MESSAGES } from '../../lib/messages';
import { useToast } from '../../contexts/toastContext';
import type {
  CategoryItem,
  CompanyProfile,
  EmployerJobRequest,
  EmployerJobResponse,
  JobLevel,
  JobStatus,
  WorkType,
} from '../../types/api';
import { LoadingSpinner, StatusBadge } from '../../components/UiPrimitives';

interface SelectedJobSkill {
  categoryId: number;
  name: string;
  weight: number;
}

export function EmployerJobComposePage() {
  const { jobId } = useParams<{ jobId: string }>();
  const navigate = useNavigate();
  const { showToast } = useToast();

  const [loading, setLoading] = useState(true);
  const [industries, setIndustries] = useState<CategoryItem[]>([]);
  const [skillCatalog, setSkillCatalog] = useState<CategoryItem[]>([]);

  // Hồ sơ công ty tại chỗ (FR-05)
  const [companyExists, setCompanyExists] = useState(false);
  const [companyName, setCompanyName] = useState('');
  const [companyWebsite, setCompanyWebsite] = useState('');
  const [companyAddress, setCompanyAddress] = useState('');
  const [companyIndustryId, setCompanyIndustryId] = useState('');
  const [companySize, setCompanySize] = useState('');
  const [companyLogoUrl, setCompanyLogoUrl] = useState('');
  const [companyDescription, setCompanyDescription] = useState('');
  const [savingCompany, setSavingCompany] = useState(false);

  // Form tin tuyển dụng (M-N1)
  const [currentJobId, setCurrentJobId] = useState<number | null>(jobId ? Number(jobId) : null);
  const [jobStatus, setJobStatus] = useState<JobStatus>('DRAFT');
  const [rejectReason, setRejectReason] = useState<string | null>(null);
  const [title, setTitle] = useState('');
  const [jobIndustryId, setJobIndustryId] = useState('');
  const [jobLevel, setJobLevel] = useState<JobLevel | ''>('');
  const [workType, setWorkType] = useState<WorkType>('FULLTIME');
  const [minExperience, setMinExperience] = useState('');
  const [location, setLocation] = useState('');
  const [salaryMin, setSalaryMin] = useState('');
  const [salaryMax, setSalaryMax] = useState('');
  const [deadline, setDeadline] = useState('');
  const [description, setDescription] = useState('');
  const [requiredSkillsText, setRequiredSkillsText] = useState('');
  const [selectedSkills, setSelectedSkills] = useState<SelectedJobSkill[]>([]);

  const [pickSkillId, setPickSkillId] = useState('');
  const [pickSkillWeight, setPickSkillWeight] = useState(2);
  const [jobError, setJobError] = useState<string | null>(null);
  const [submittingJob, setSubmittingJob] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [indList, skList] = await Promise.all([
        apiClient.get<CategoryItem[]>('/api/v1/categories?type=INDUSTRY'),
        apiClient.get<CategoryItem[]>('/api/v1/categories?type=SKILL'),
      ]);
      setIndustries(indList);
      setSkillCatalog(skList);

      try {
        const comp = await apiClient.get<CompanyProfile>('/api/v1/employers/me/company');
        setCompanyExists(true);
        setCompanyName(comp.name ?? '');
        setCompanyWebsite(comp.website ?? '');
        setCompanyAddress(comp.address ?? '');
        setCompanyIndustryId(comp.industryId != null ? String(comp.industryId) : '');
        setCompanySize(comp.companySize ?? '');
        setCompanyLogoUrl(comp.logoUrl ?? '');
        setCompanyDescription(comp.description ?? '');
      } catch (err) {
        if (err instanceof ApiClientError && err.status === 404) {
          setCompanyExists(false);
        }
      }

      if (jobId) {
        const job = await apiClient.get<EmployerJobResponse>(`/api/v1/employers/me/jobs/${jobId}`);
        setCurrentJobId(job.jobId);
        setJobStatus(job.status);
        setRejectReason(job.rejectReason);
        setTitle(job.title ?? '');
        setJobIndustryId(job.industryId != null ? String(job.industryId) : '');
        setJobLevel(job.jobLevel ?? '');
        setWorkType(job.workType ?? 'FULLTIME');
        setMinExperience(job.minExperience != null ? String(job.minExperience) : '');
        setLocation(job.location ?? '');
        setSalaryMin(job.salaryMin != null ? String(job.salaryMin) : '');
        setSalaryMax(job.salaryMax != null ? String(job.salaryMax) : '');
        setDeadline(job.deadline ?? '');
        setDescription(job.description ?? '');
        setRequiredSkillsText(job.requiredSkills ?? '');
        setSelectedSkills(
          job.skills.map((s) => ({
            categoryId: s.categoryId,
            name: s.name,
            weight: s.weight ?? 1,
          }))
        );
      } else {
        setCurrentJobId(null);
        setJobStatus('DRAFT');
        setRejectReason(null);
      }
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không tải được dữ liệu biểu mẫu.'
      );
    } finally {
      setLoading(false);
    }
  }, [jobId, showToast]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const handleSaveCompany = async (event: FormEvent) => {
    event.preventDefault();
    if (!companyName.trim()) {
      showToast('error', 'Vui lòng nhập tên công ty.');
      return;
    }
    setSavingCompany(true);
    try {
      await apiClient.put<CompanyProfile>('/api/v1/employers/me/company', {
        name: companyName.trim(),
        website: companyWebsite.trim() || null,
        address: companyAddress.trim() || null,
        industryId: companyIndustryId ? Number(companyIndustryId) : null,
        companySize: companySize.trim() || null,
        logoUrl: companyLogoUrl.trim() || null,
        description: companyDescription.trim() || null,
      });
      setCompanyExists(true);
      showToast('success', 'Đã lưu hồ sơ công ty.');
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không thể lưu hồ sơ công ty.'
      );
    } finally {
      setSavingCompany(false);
    }
  };

  const handleAddSkill = () => {
    if (!pickSkillId) return;
    const catId = Number(pickSkillId);
    const cat = skillCatalog.find((c) => c.categoryId === catId);
    if (!cat) return;
    if (selectedSkills.some((s) => s.categoryId === catId)) {
      showToast('warning', `Kỹ năng "${cat.name}" đã được thêm.`);
      return;
    }
    setSelectedSkills((prev) => [
      ...prev,
      { categoryId: cat.categoryId, name: cat.name, weight: pickSkillWeight },
    ]);
    setPickSkillId('');
    setPickSkillWeight(2);
  };

  const buildJobPayload = (): EmployerJobRequest => ({
    title: title.trim(),
    description: description.trim(),
    requiredSkills: requiredSkillsText.trim() || null,
    minExperience: minExperience.trim() === '' ? null : Number(minExperience),
    jobLevel: jobLevel || null,
    location: location.trim() || null,
    salaryMin: salaryMin.trim() === '' ? null : Number(salaryMin),
    salaryMax: salaryMax.trim() === '' ? null : Number(salaryMax),
    workType,
    deadline: deadline || null,
    industryId: jobIndustryId ? Number(jobIndustryId) : null,
    skills: selectedSkills.map((s) => ({ categoryId: s.categoryId, weight: s.weight })),
  });

  const editable = jobStatus === 'DRAFT' || jobStatus === 'REJECTED';

  const persistJob = async (): Promise<EmployerJobResponse> => {
    const payload = buildJobPayload();
    if (currentJobId) {
      return apiClient.put<EmployerJobResponse>(
        `/api/v1/employers/me/jobs/${currentJobId}`,
        payload
      );
    }
    return apiClient.post<EmployerJobResponse>('/api/v1/employers/me/jobs', payload);
  };

  const handleSaveDraft = async () => {
    setJobError(null);
    if (!title.trim()) {
      setJobError('Vui lòng nhập chức danh tin tuyển dụng.');
      return;
    }
    setSubmittingJob(true);
    try {
      const saved = await persistJob();
      setCurrentJobId(saved.jobId);
      setJobStatus(saved.status);
      showToast('success', 'Đã lưu bản nháp tin tuyển dụng.');
      if (!jobId) {
        navigate(`/employer/jobs/${saved.jobId}/edit`, { replace: true });
      }
    } catch (err) {
      setJobError(err instanceof ApiClientError ? err.userMessage : 'Không thể lưu nháp tin.');
    } finally {
      setSubmittingJob(false);
    }
  };

  const handleSubmitForReview = async () => {
    setJobError(null);
    if (!companyExists) {
      setJobError('Vui lòng hoàn thiện và lưu hồ sơ công ty ở phía trên trước khi gửi duyệt.');
      return;
    }
    if (!title.trim() || !description.trim() || selectedSkills.length === 0) {
      setJobError(UI_MESSAGES.MSG_10);
      return;
    }

    setSubmittingJob(true);
    try {
      const saved = await persistJob();
      setCurrentJobId(saved.jobId);
      await apiClient.post<EmployerJobResponse>(`/api/v1/employers/me/jobs/${saved.jobId}/submit`);
      showToast('success', 'Đã gửi tin chờ Quản trị viên duyệt.');
      navigate('/employer/jobs');
    } catch (err) {
      setJobError(err instanceof ApiClientError ? err.userMessage : 'Không thể gửi duyệt tin.');
    } finally {
      setSubmittingJob(false);
    }
  };

  const handleCloseJob = async () => {
    if (!currentJobId) return;
    setSubmittingJob(true);
    try {
      const updated = await apiClient.post<EmployerJobResponse>(
        `/api/v1/employers/me/jobs/${currentJobId}/close`
      );
      setJobStatus(updated.status);
      showToast('info', 'Đã đóng tin tuyển dụng.');
    } catch (err) {
      showToast('error', err instanceof ApiClientError ? err.userMessage : 'Không thể đóng tin.');
    } finally {
      setSubmittingJob(false);
    }
  };

  const handleDeleteDraft = async () => {
    if (!currentJobId) return;
    setSubmittingJob(true);
    try {
      await apiClient.del(`/api/v1/employers/me/jobs/${currentJobId}`);
      showToast('success', 'Đã xóa bản nháp.');
      navigate('/employer/jobs');
    } catch (err) {
      showToast('error', err instanceof ApiClientError ? err.userMessage : 'Không thể xóa nháp.');
    } finally {
      setSubmittingJob(false);
    }
  };

  if (loading) {
    return <LoadingSpinner label="Đang tải trình soạn tin & hồ sơ công ty..." />;
  }

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">
            {currentJobId ? 'Chi tiết & Chỉnh sửa tin (M-N1)' : 'Đăng tin tuyển dụng mới (M-N1)'}
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            Hoàn thiện hồ sơ công ty tại chỗ, chọn kỹ năng từ danh mục kèm trọng số 1–3 rồi gửi duyệt.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <StatusBadge
            label={JOB_STATUS_META[jobStatus].label}
            className={JOB_STATUS_META[jobStatus].className}
          />
          <Link
            to="/employer/jobs"
            className="rounded-xl border border-slate-300 px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            ← Danh sách tin (M-N2)
          </Link>
        </div>
      </div>

      {/* Khối hồ sơ công ty tại chỗ */}
      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs">
        <div className="mb-4 flex items-center justify-between gap-2">
          <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
            <Building2 className="h-5 w-5 text-indigo-600" />
            Hồ sơ công ty {!companyExists && <span className="text-xs font-normal text-rose-600">(Bắt buộc trước khi đăng tin)</span>}
          </h2>
          {companyExists && (
            <span className="rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-medium text-emerald-700">
              Đã thiết lập
            </span>
          )}
        </div>

        <form onSubmit={handleSaveCompany} className="space-y-4">
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">
                Tên công ty <span className="text-rose-600">*</span>
              </label>
              <input
                type="text"
                required
                value={companyName}
                onChange={(e) => setCompanyName(e.target.value)}
                placeholder="Công ty TNHH Công nghệ ABC"
                className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">Ngành nghề</label>
              <select
                value={companyIndustryId}
                onChange={(e) => setCompanyIndustryId(e.target.value)}
                className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
              >
                <option value="">-- Chọn ngành --</option>
                {industries.map((ind) => (
                  <option key={ind.categoryId} value={String(ind.categoryId)}>
                    {ind.name}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">Quy mô</label>
              <input
                type="text"
                value={companySize}
                onChange={(e) => setCompanySize(e.target.value)}
                placeholder="50-100 nhân viên"
                className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">Địa chỉ</label>
              <input
                type="text"
                value={companyAddress}
                onChange={(e) => setCompanyAddress(e.target.value)}
                placeholder="Quận Cầu Giấy, Hà Nội"
                className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">Website</label>
              <input
                type="url"
                value={companyWebsite}
                onChange={(e) => setCompanyWebsite(e.target.value)}
                placeholder="https://company.vn"
                className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>

            <div>
              <label className="mb-1 block text-xs font-semibold text-slate-700">URL Logo</label>
              <input
                type="url"
                value={companyLogoUrl}
                onChange={(e) => setCompanyLogoUrl(e.target.value)}
                placeholder="https://company.vn/logo.png"
                className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Giới thiệu công ty</label>
            <textarea
              rows={2}
              value={companyDescription}
              onChange={(e) => setCompanyDescription(e.target.value)}
              placeholder="Mô tả ngắn về văn hóa và lĩnh vực hoạt động..."
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
          </div>

          <div className="flex justify-end">
            <button
              type="submit"
              disabled={savingCompany}
              className="inline-flex items-center gap-1.5 rounded-xl bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-60"
            >
              <Save className="h-3.5 w-3.5" />
              {savingCompany ? 'Đang lưu...' : 'Lưu hồ sơ công ty'}
            </button>
          </div>
        </form>
      </section>

      {/* Cảnh báo khi tin REJECTED (MSG-11) */}
      {jobStatus === 'REJECTED' && (
        <div className="flex items-start gap-3 rounded-2xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-900">
          <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0 text-rose-600" />
          <div>
            <p className="font-bold">
              {rejectReason ? formatMsg11(rejectReason) : 'Tin tuyển dụng đã bị từ chối.'}
            </p>
            <p className="mt-0.5 text-xs text-rose-800">
              Bạn có thể chỉnh sửa nội dung bên dưới và bấm &ldquo;Gửi duyệt lại&rdquo;.
            </p>
          </div>
        </div>
      )}

      {/* Form soạn/sửa tin */}
      <section className="space-y-5 rounded-2xl border border-slate-200 bg-white p-6 shadow-xs">
        <h2 className="text-base font-bold text-slate-900">Nội dung tin tuyển dụng</h2>

        {jobError && (
          <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
            {jobError}
          </div>
        )}

        <div className="grid gap-4 sm:grid-cols-2">
          <div className="sm:col-span-2">
            <label className="mb-1 block text-xs font-semibold text-slate-700">
              Chức danh tuyển dụng <span className="text-rose-600">*</span>
            </label>
            <input
              type="text"
              disabled={!editable}
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="VD: Backend Developer (Java / Spring Boot)"
              className="w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm disabled:bg-slate-100"
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Ngành nghề</label>
            <select
              disabled={!editable}
              value={jobIndustryId}
              onChange={(e) => setJobIndustryId(e.target.value)}
              className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm disabled:bg-slate-100"
            >
              <option value="">-- Chọn ngành nghề --</option>
              {industries.map((ind) => (
                <option key={ind.categoryId} value={String(ind.categoryId)}>
                  {ind.name}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Cấp bậc</label>
            <select
              disabled={!editable}
              value={jobLevel}
              onChange={(e) => setJobLevel(e.target.value as JobLevel | '')}
              className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm disabled:bg-slate-100"
            >
              <option value="">-- Không yêu cầu --</option>
              {(Object.keys(JOB_LEVEL_LABELS) as JobLevel[]).map((lvl) => (
                <option key={lvl} value={lvl}>
                  {JOB_LEVEL_LABELS[lvl]}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">
              Hình thức làm việc
            </label>
            <select
              disabled={!editable}
              value={workType}
              onChange={(e) => setWorkType(e.target.value as WorkType)}
              className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm disabled:bg-slate-100"
            >
              {(Object.keys(WORK_TYPE_LABELS) as WorkType[]).map((wt) => (
                <option key={wt} value={wt}>
                  {WORK_TYPE_LABELS[wt]}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Địa điểm</label>
            <input
              type="text"
              disabled={!editable}
              value={location}
              onChange={(e) => setLocation(e.target.value)}
              placeholder="Hà Nội / Remote"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm disabled:bg-slate-100"
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">
              Kinh nghiệm tối thiểu (năm)
            </label>
            <input
              type="number"
              min={0}
              step={0.5}
              disabled={!editable}
              value={minExperience}
              onChange={(e) => setMinExperience(e.target.value)}
              placeholder="1"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm disabled:bg-slate-100"
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Hạn nộp hồ sơ</label>
            <input
              type="date"
              disabled={!editable}
              value={deadline}
              onChange={(e) => setDeadline(e.target.value)}
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm disabled:bg-slate-100"
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Lương từ (VNĐ)</label>
            <input
              type="number"
              min={0}
              step={500000}
              disabled={!editable}
              value={salaryMin}
              onChange={(e) => setSalaryMin(e.target.value)}
              placeholder="15000000"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm disabled:bg-slate-100"
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-slate-700">Lương đến (VNĐ)</label>
            <input
              type="number"
              min={0}
              step={500000}
              disabled={!editable}
              value={salaryMax}
              onChange={(e) => setSalaryMax(e.target.value)}
              placeholder="30000000"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm disabled:bg-slate-100"
            />
          </div>
        </div>

        <div>
          <label className="mb-1 block text-xs font-semibold text-slate-700">
            Mô tả công việc <span className="text-rose-600">*</span>
          </label>
          <textarea
            rows={5}
            disabled={!editable}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            placeholder="Mô tả trách nhiệm, dự án, quyền lợi..."
            className="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm disabled:bg-slate-100"
          />
        </div>

        <div>
          <label className="mb-1 block text-xs font-semibold text-slate-700">
            Yêu cầu ứng viên (mô tả tự do bổ sung)
          </label>
          <textarea
            rows={3}
            disabled={!editable}
            value={requiredSkillsText}
            onChange={(e) => setRequiredSkillsText(e.target.value)}
            placeholder="VD: Có kinh nghiệm với REST API, Docker, PostgreSQL..."
            className="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm disabled:bg-slate-100"
          />
        </div>

        {/* Chọn kỹ năng chuẩn từ danh mục kèm trọng số 1-3 */}
        <div className="rounded-xl border border-slate-200 bg-slate-50/70 p-4">
          <h3 className="text-sm font-semibold text-slate-900">
            Kỹ năng chuẩn từ danh mục <span className="text-rose-600">*</span>
          </h3>
          <p className="mt-0.5 text-xs text-slate-500">
            Trọng số 1 (Ưu tiên thấp) → 3 (Bắt buộc). Dùng để tính điểm gợi ý với CV ứng viên.
          </p>

          <div className="mt-3 flex flex-wrap gap-2">
            {selectedSkills.map((sk) => (
              <div
                key={sk.categoryId}
                className="flex items-center gap-2 rounded-xl border border-indigo-200 bg-white px-3 py-1.5 text-xs"
              >
                <span className="font-semibold text-slate-900">{sk.name}</span>
                <select
                  disabled={!editable}
                  value={sk.weight}
                  onChange={(e) => {
                    const w = Number(e.target.value);
                    setSelectedSkills((prev) =>
                      prev.map((it) =>
                        it.categoryId === sk.categoryId ? { ...it, weight: w } : it
                      )
                    );
                  }}
                  className="rounded border border-slate-200 px-1.5 py-0.5 text-xs"
                >
                  <option value={1}>Trọng số 1</option>
                  <option value={2}>Trọng số 2</option>
                  <option value={3}>Trọng số 3</option>
                </select>
                {editable && (
                  <button
                    type="button"
                    onClick={() =>
                      setSelectedSkills((prev) =>
                        prev.filter((it) => it.categoryId !== sk.categoryId)
                      )
                    }
                    className="text-slate-400 hover:text-rose-600"
                    aria-label={`Xóa ${sk.name}`}
                  >
                    <XCircle className="h-4 w-4" />
                  </button>
                )}
              </div>
            ))}
          </div>

          {editable && (
            <div className="mt-3 flex flex-wrap items-center gap-2">
              <select
                value={pickSkillId}
                onChange={(e) => setPickSkillId(e.target.value)}
                className="min-w-52 flex-1 rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
              >
                <option value="">-- Chọn kỹ năng trong danh mục --</option>
                {skillCatalog.map((cat) => (
                  <option key={cat.categoryId} value={String(cat.categoryId)}>
                    {cat.name}
                  </option>
                ))}
              </select>
              <select
                value={pickSkillWeight}
                onChange={(e) => setPickSkillWeight(Number(e.target.value))}
                className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
              >
                <option value={1}>Trọng số 1 (Ưu tiên)</option>
                <option value={2}>Trọng số 2 (Quan trọng)</option>
                <option value={3}>Trọng số 3 (Cốt lõi)</option>
              </select>
              <button
                type="button"
                onClick={handleAddSkill}
                className="inline-flex items-center gap-1 rounded-xl bg-slate-900 px-3.5 py-2 text-sm font-medium text-white hover:bg-slate-800"
              >
                <Plus className="h-4 w-4" />
                Thêm kỹ năng
              </button>
            </div>
          )}
        </div>

        {/* Các nút thao tác */}
        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-200 pt-4">
          <div className="flex flex-wrap gap-2">
            {currentJobId && jobStatus === 'DRAFT' && (
              <button
                type="button"
                disabled={submittingJob}
                onClick={handleDeleteDraft}
                className="inline-flex items-center gap-1.5 rounded-xl border border-rose-200 bg-rose-50 px-4 py-2 text-xs font-semibold text-rose-700 hover:bg-rose-100"
              >
                <Trash2 className="h-4 w-4" />
                Xóa bản nháp
              </button>
            )}
            {currentJobId && jobStatus === 'APPROVED' && (
              <button
                type="button"
                disabled={submittingJob}
                onClick={handleCloseJob}
                className="inline-flex items-center gap-1.5 rounded-xl border border-amber-300 bg-amber-50 px-4 py-2 text-xs font-semibold text-amber-800 hover:bg-amber-100"
              >
                <Lock className="h-4 w-4" />
                Đóng tin sớm
              </button>
            )}
          </div>

          {editable && (
            <div className="flex flex-wrap gap-2">
              <button
                type="button"
                disabled={submittingJob}
                onClick={handleSaveDraft}
                className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-60"
              >
                <Save className="h-4 w-4" />
                Lưu nháp
              </button>
              <button
                type="button"
                disabled={submittingJob}
                onClick={handleSubmitForReview}
                className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
              >
                <Send className="h-4 w-4" />
                {jobStatus === 'REJECTED' ? 'Gửi duyệt lại' : 'Gửi duyệt'}
              </button>
            </div>
          )}
        </div>
      </section>
    </div>
  );
}

