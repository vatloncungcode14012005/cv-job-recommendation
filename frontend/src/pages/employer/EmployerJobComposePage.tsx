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
import { LoadingSpinner, Modal, PageHeader, StatusBadge } from '../../components/UiPrimitives';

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
  const [closeModalOpen, setCloseModalOpen] = useState(false);

  const [todayIso] = useState(() => {
    const now = new Date();
    const y = now.getFullYear();
    const m = String(now.getMonth() + 1).padStart(2, '0');
    const d = String(now.getDate()).padStart(2, '0');
    return `${y}-${m}-${d}`;
  });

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
    requiredSkills: requiredSkillsText.trim(),
    minExperience: minExperience.trim() === '' ? null : Number(minExperience),
    jobLevel: jobLevel || null,
    location: location.trim(),
    salaryMin: salaryMin.trim() === '' ? null : Number(salaryMin),
    salaryMax: salaryMax.trim() === '' ? null : Number(salaryMax),
    workType,
    deadline: deadline || null,
    industryId: jobIndustryId ? Number(jobIndustryId) : null,
    skills: selectedSkills.map((s) => ({ categoryId: s.categoryId, weight: s.weight })),
  });

  const editable = jobStatus === 'DRAFT' || jobStatus === 'REJECTED';

  const validateJobForm = (requireSkills: boolean): string | null => {
    if (!companyExists) {
      return 'Vui lòng hoàn thiện và lưu hồ sơ công ty ở phía trên trước khi đăng tin.';
    }
    if (!title.trim()) {
      return 'Vui lòng nhập chức danh tin tuyển dụng.';
    }
    if (!jobIndustryId) {
      return 'Vui lòng chọn ngành nghề.';
    }
    if (!location.trim()) {
      return 'Vui lòng nhập địa điểm làm việc.';
    }
    if (!description.trim()) {
      return 'Vui lòng nhập mô tả công việc.';
    }
    if (!requiredSkillsText.trim()) {
      return 'Vui lòng nhập yêu cầu ứng viên.';
    }
    const minSal = salaryMin.trim() === '' ? null : Number(salaryMin);
    const maxSal = salaryMax.trim() === '' ? null : Number(salaryMax);
    if ((minSal != null && minSal < 0) || (maxSal != null && maxSal < 0)) {
      return 'Mức lương không được âm.';
    }
    if (minSal != null && maxSal != null && minSal > maxSal) {
      return 'Lương tối thiểu không được lớn hơn lương tối đa.';
    }
    if (deadline && deadline < todayIso) {
      return 'Hạn nộp hồ sơ không được ở quá khứ.';
    }
    if (requireSkills && selectedSkills.length === 0) {
      return UI_MESSAGES.MSG_10;
    }
    return null;
  };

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
    const validationError = validateJobForm(false);
    if (validationError) {
      setJobError(validationError);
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
    const validationError = validateJobForm(true);
    if (validationError) {
      setJobError(validationError);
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
      setCloseModalOpen(false);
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
      <PageHeader
        title={currentJobId ? 'Chi tiết &' : 'Đăng tin'}
        highlight={currentJobId ? 'Chỉnh sửa tin' : 'tuyển dụng mới'}
        subtitle="Hoàn thiện hồ sơ công ty tại chỗ, chọn kỹ năng từ danh mục kèm trọng số 1–3 rồi gửi duyệt."
        actions={
          <div className="flex items-center gap-2">
            <StatusBadge
              label={JOB_STATUS_META[jobStatus].label}
              className={JOB_STATUS_META[jobStatus].className}
            />
            <Link
              to="/employer/jobs"
              className="rounded-xl border border-[#E2DDF4] bg-white px-3.5 py-2 text-xs font-bold text-[#4E4866] hover:border-[#C9B9FF] hover:bg-[#F4F1FF] hover:text-[#5B35F5]"
            >
              ← Danh sách tin
            </Link>
          </div>
        }
      />

      {/* Khối hồ sơ công ty tại chỗ */}
      <section className="ui-card p-6">
        <div className="mb-4 flex items-center justify-between gap-2">
          <h2 className="flex items-center gap-2.5 text-base font-extrabold text-[#17112B]">
            <span className="flex h-8 w-8 items-center justify-center rounded-xl bg-[#F4F1FF] text-[#6D4AFF]">
              <Building2 className="h-4 w-4" />
            </span>
            Hồ sơ công ty{' '}
            {!companyExists && (
              <span className="text-xs font-semibold text-rose-600">(Bắt buộc trước khi đăng tin)</span>
            )}
          </h2>
          {companyExists && (
            <span className="rounded-full bg-emerald-50 px-3 py-0.5 text-xs font-semibold text-emerald-700 ring-1 ring-emerald-200">
              Đã thiết lập
            </span>
          )}
        </div>

        <form onSubmit={handleSaveCompany} className="space-y-4">
          <div className="grid gap-3.5 sm:grid-cols-2 lg:grid-cols-3">
            <div>
              <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">
                Tên công ty <span className="text-rose-600">*</span>
              </label>
              <input
                type="text"
                required
                value={companyName}
                onChange={(e) => setCompanyName(e.target.value)}
                placeholder="Công ty TNHH Công nghệ ABC"
                className="ui-input px-3.5 py-2 text-sm"
              />
            </div>

            <div>
              <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">Ngành nghề</label>
              <select
                value={companyIndustryId}
                onChange={(e) => setCompanyIndustryId(e.target.value)}
                className="ui-input px-3 py-2 text-sm"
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
              <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">Quy mô</label>
              <input
                type="text"
                value={companySize}
                onChange={(e) => setCompanySize(e.target.value)}
                placeholder="50-100 nhân viên"
                className="ui-input px-3.5 py-2 text-sm"
              />
            </div>

            <div>
              <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">Địa chỉ</label>
              <input
                type="text"
                value={companyAddress}
                onChange={(e) => setCompanyAddress(e.target.value)}
                placeholder="Quận Cầu Giấy, Hà Nội"
                className="ui-input px-3.5 py-2 text-sm"
              />
            </div>

            <div>
              <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">Website</label>
              <input
                type="url"
                value={companyWebsite}
                onChange={(e) => setCompanyWebsite(e.target.value)}
                placeholder="https://company.vn"
                className="ui-input px-3.5 py-2 text-sm"
              />
            </div>

            <div>
              <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">URL Logo</label>
              <input
                type="url"
                value={companyLogoUrl}
                onChange={(e) => setCompanyLogoUrl(e.target.value)}
                placeholder="https://company.vn/logo.png"
                className="ui-input px-3.5 py-2 text-sm"
              />
            </div>
          </div>

          <div>
            <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">
              Giới thiệu công ty
            </label>
            <textarea
              rows={2}
              value={companyDescription}
              onChange={(e) => setCompanyDescription(e.target.value)}
              placeholder="Mô tả ngắn về văn hóa và lĩnh vực hoạt động..."
              className="ui-input px-3.5 py-2 text-sm"
            />
          </div>

          <div className="flex justify-end">
            <button
              type="submit"
              disabled={savingCompany}
              className="inline-flex items-center gap-1.5 rounded-xl bg-[#170E30] px-4 py-2 text-xs font-bold text-white hover:bg-[#2A185E] disabled:opacity-60"
            >
              <Save className="h-3.5 w-3.5" />
              {savingCompany ? 'Đang lưu...' : 'Lưu hồ sơ công ty'}
            </button>
          </div>
        </form>
      </section>

      {/* Cảnh báo khi tin REJECTED */}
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
      <section className="ui-card space-y-5 p-6">
        <h2 className="text-base font-extrabold text-[#17112B]">Nội dung tin tuyển dụng</h2>

        {jobError && (
          <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
            {jobError}
          </div>
        )}

        <div className="grid gap-4 sm:grid-cols-2">
          <div className="sm:col-span-2">
            <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">
              Chức danh tuyển dụng <span className="text-rose-600">*</span>
            </label>
            <input
              type="text"
              disabled={!editable}
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="VD: Backend Developer (Java / Spring Boot)"
              className="ui-input px-3.5 py-2.5 text-sm disabled:bg-[#F6F5FB]"
            />
          </div>

          <div>
            <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">
              Ngành nghề <span className="text-rose-600">*</span>
            </label>
            <select
              disabled={!editable}
              value={jobIndustryId}
              onChange={(e) => setJobIndustryId(e.target.value)}
              className="ui-input px-3 py-2.5 text-sm disabled:bg-[#F6F5FB]"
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
            <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">Cấp bậc</label>
            <select
              disabled={!editable}
              value={jobLevel}
              onChange={(e) => setJobLevel(e.target.value as JobLevel | '')}
              className="ui-input px-3 py-2.5 text-sm disabled:bg-[#F6F5FB]"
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
            <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">
              Hình thức làm việc <span className="text-rose-600">*</span>
            </label>
            <select
              disabled={!editable}
              value={workType}
              onChange={(e) => setWorkType(e.target.value as WorkType)}
              className="ui-input px-3 py-2.5 text-sm disabled:bg-[#F6F5FB]"
            >
              {(Object.keys(WORK_TYPE_LABELS) as WorkType[]).map((wt) => (
                <option key={wt} value={wt}>
                  {WORK_TYPE_LABELS[wt]}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">
              Địa điểm <span className="text-rose-600">*</span>
            </label>
            <input
              type="text"
              disabled={!editable}
              value={location}
              onChange={(e) => setLocation(e.target.value)}
              placeholder="Hà Nội / Remote"
              className="ui-input px-3.5 py-2.5 text-sm disabled:bg-[#F6F5FB]"
            />
          </div>

          <div>
            <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">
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
              className="ui-input px-3.5 py-2.5 text-sm disabled:bg-[#F6F5FB]"
            />
          </div>

          <div>
            <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">Hạn nộp hồ sơ</label>
            <input
              type="date"
              min={todayIso}
              disabled={!editable}
              value={deadline}
              onChange={(e) => setDeadline(e.target.value)}
              className="ui-input px-3.5 py-2.5 text-sm disabled:bg-[#F6F5FB]"
            />
          </div>

          <div>
            <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">Lương từ (VNĐ)</label>
            <input
              type="number"
              min={0}
              step={500000}
              disabled={!editable}
              value={salaryMin}
              onChange={(e) => setSalaryMin(e.target.value)}
              placeholder="15000000"
              className="ui-input px-3.5 py-2.5 text-sm disabled:bg-[#F6F5FB]"
            />
          </div>

          <div>
            <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">Lương đến (VNĐ)</label>
            <input
              type="number"
              min={0}
              step={500000}
              disabled={!editable}
              value={salaryMax}
              onChange={(e) => setSalaryMax(e.target.value)}
              placeholder="30000000"
              className="ui-input px-3.5 py-2.5 text-sm disabled:bg-[#F6F5FB]"
            />
          </div>
        </div>

        <div>
          <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">
            Mô tả công việc <span className="text-rose-600">*</span>
          </label>
          <textarea
            rows={5}
            disabled={!editable}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            placeholder="Mô tả trách nhiệm, dự án, quyền lợi..."
            className="ui-input px-3.5 py-2.5 text-sm disabled:bg-[#F6F5FB]"
          />
        </div>

        <div>
          <label className="mb-1.5 block text-xs font-bold text-[#3C3554]">
            Yêu cầu ứng viên <span className="text-rose-600">*</span>
          </label>
          <textarea
            rows={3}
            disabled={!editable}
            value={requiredSkillsText}
            onChange={(e) => setRequiredSkillsText(e.target.value)}
            placeholder="VD: Có ít nhất 1 năm kinh nghiệm với REST API, Docker, PostgreSQL..."
            className="ui-input px-3.5 py-2.5 text-sm disabled:bg-[#F6F5FB]"
          />
        </div>

        {/* Chọn kỹ năng chuẩn từ danh mục kèm trọng số 1-3 */}
        <div className="rounded-2xl border border-[#EAE6F7] bg-[#FAF9FE] p-4">
          <h3 className="text-sm font-extrabold text-[#17112B]">
            Kỹ năng chuẩn từ danh mục <span className="text-rose-600">*</span>
          </h3>
          <p className="mt-0.5 text-xs text-[#6E6887]">
            Trọng số 1 (Ưu tiên thấp) → 3 (Bắt buộc). Dùng để tính điểm gợi ý với CV ứng viên.
          </p>

          <div className="mt-3 flex flex-wrap gap-2">
            {selectedSkills.map((sk) => (
              <div
                key={sk.categoryId}
                className="flex items-center gap-2 rounded-xl border border-[#D7CCFF] bg-white px-3 py-1.5 text-xs shadow-2xs"
              >
                <span className="font-bold text-[#17112B]">{sk.name}</span>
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
                  className="rounded-lg border border-[#E2DDF4] px-1.5 py-0.5 text-xs font-medium text-[#5B35F5]"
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
                    className="text-[#8F89A6] hover:text-rose-600"
                    aria-label={`Xóa ${sk.name}`}
                  >
                    <XCircle className="h-4 w-4" />
                  </button>
                )}
              </div>
            ))}
          </div>

          {editable && (
            <div className="mt-3.5 flex flex-wrap items-center gap-2.5">
              <select
                value={pickSkillId}
                onChange={(e) => setPickSkillId(e.target.value)}
                className="ui-input min-w-52 flex-1 px-3 py-2 text-sm"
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
                className="ui-input w-auto px-3 py-2 text-sm"
              >
                <option value={1}>Trọng số 1 (Ưu tiên)</option>
                <option value={2}>Trọng số 2 (Quan trọng)</option>
                <option value={3}>Trọng số 3 (Cốt lõi)</option>
              </select>
              <button
                type="button"
                onClick={handleAddSkill}
                className="inline-flex items-center gap-1 rounded-xl bg-[#170E30] px-4 py-2 text-sm font-bold text-white hover:bg-[#2A185E]"
              >
                <Plus className="h-4 w-4" />
                Thêm kỹ năng
              </button>
            </div>
          )}
        </div>

        {/* Các nút thao tác */}
        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-[#F2EFFA] pt-4">
          <div className="flex flex-wrap gap-2">
            {currentJobId && jobStatus === 'DRAFT' && (
              <button
                type="button"
                disabled={submittingJob}
                onClick={handleDeleteDraft}
                className="inline-flex items-center gap-1.5 rounded-xl border border-rose-200 bg-rose-50 px-4 py-2 text-xs font-bold text-rose-700 hover:bg-rose-100"
              >
                <Trash2 className="h-4 w-4" />
                Xóa bản nháp
              </button>
            )}
            {currentJobId && jobStatus === 'APPROVED' && (
              <button
                type="button"
                disabled={submittingJob}
                onClick={() => setCloseModalOpen(true)}
                className="inline-flex items-center gap-1.5 rounded-xl border border-amber-300 bg-amber-50 px-4 py-2 text-xs font-bold text-amber-800 hover:bg-amber-100"
              >
                <Lock className="h-4 w-4" />
                Đóng tin sớm
              </button>
            )}
          </div>

          {editable && (
            <div className="flex flex-wrap gap-2.5">
              <button
                type="button"
                disabled={submittingJob}
                onClick={handleSaveDraft}
                className="inline-flex items-center gap-1.5 rounded-xl border border-[#E2DDF4] bg-white px-4 py-2.5 text-sm font-bold text-[#4E4866] hover:border-[#C9B9FF] hover:bg-[#F4F1FF] hover:text-[#5B35F5] disabled:opacity-60"
              >
                <Save className="h-4 w-4" />
                Lưu nháp
              </button>
              <button
                type="button"
                disabled={submittingJob}
                onClick={handleSubmitForReview}
                className="ui-btn-primary inline-flex items-center gap-1.5 rounded-xl px-5 py-2.5 text-sm font-bold disabled:opacity-60"
              >
                <Send className="h-4 w-4" />
                {jobStatus === 'REJECTED' ? 'Gửi duyệt lại' : 'Gửi duyệt'}
              </button>
            </div>
          )}
        </div>
      </section>

      <Modal
        open={closeModalOpen}
        title="Xác nhận đóng tin tuyển dụng"
        onClose={() => !submittingJob && setCloseModalOpen(false)}
        maxWidth="max-w-md"
      >
        <div className="space-y-4 text-sm text-[#4E4866]">
          <p>
            Bạn có chắc muốn đóng tin <strong className="text-[#17112B]">{title}</strong>? Tin đã
            đóng sẽ ngừng nhận hồ sơ ứng tuyển, bị loại khỏi gợi ý AI và không thể mở lại.
          </p>
          <div className="flex justify-end gap-2.5">
            <button
              type="button"
              disabled={submittingJob}
              onClick={() => setCloseModalOpen(false)}
              className="rounded-xl border border-[#E2DDF4] bg-white px-4 py-2 text-xs font-bold text-[#4E4866] hover:bg-[#FAF9FE]"
            >
              Hủy
            </button>
            <button
              type="button"
              disabled={submittingJob}
              onClick={handleCloseJob}
              className="rounded-xl bg-amber-600 px-4 py-2 text-xs font-bold text-white hover:bg-amber-700 disabled:opacity-60"
            >
              {submittingJob ? 'Đang đóng...' : 'Xác nhận đóng tin'}
            </button>
          </div>
        </div>
      </Modal>
    </div>
  );
}

