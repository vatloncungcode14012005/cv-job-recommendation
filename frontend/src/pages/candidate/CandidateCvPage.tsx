import { useCallback, useEffect, useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  AlertCircle,
  CheckCircle2,
  Download,
  FileText,
  Loader2,
  Plus,
  Sparkles,
  Star,
  Trash2,
  UploadCloud,
} from 'lucide-react';
import { ApiClientError, apiClient, triggerBlobDownload } from '../../lib/apiClient';
import { formatDateTime, PROFILE_STATUS_META } from '../../lib/format';
import { UI_MESSAGES } from '../../lib/messages';
import { useAuth } from '../../contexts/authContext';
import { useToast } from '../../contexts/toastContext';
import type {
  CategoryItem,
  CvExtractionResponse,
  CvResponse,
  EducationItemRequest,
  ExperienceItemRequest,
  HoSoResponse,
  ProfileConfirmResponse,
  ProfileConfirmScreenResponse,
  SkillItemRequest,
  SkillSource,
} from '../../types/api';
import { LoadingSpinner, PageHeader, StatusBadge } from '../../components/UiPrimitives';

interface EditableSkill {
  localId: string;
  name: string;
  level: number;
  source: SkillSource;
}

interface EditableExperience {
  localId: string;
  title: string;
  company: string;
  startDate: string;
  endDate: string;
  description: string;
}

interface EditableEducation {
  localId: string;
  school: string;
  major: string;
  degree: string;
  startDate: string;
  endDate: string;
}

let uidCounter = 1;
function nextLocalId(): string {
  uidCounter += 1;
  return `loc-${uidCounter}`;
}

export function CandidateCvPage() {
  const { user } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();

  const [loading, setLoading] = useState(true);
  const [profileMissing, setProfileMissing] = useState(false);
  const [quickFullName, setQuickFullName] = useState('');
  const [quickPosition, setQuickPosition] = useState('');
  const [creatingProfile, setCreatingProfile] = useState(false);

  const [cvs, setCvs] = useState<CvResponse[]>([]);
  const [screen, setScreen] = useState<ProfileConfirmScreenResponse | null>(null);
  const [skillCatalog, setSkillCatalog] = useState<CategoryItem[]>([]);

  const [uploading, setUploading] = useState(false);
  const [uploadNotice, setUploadNotice] = useState<{ kind: 'error' | 'warning'; text: string } | null>(
    null
  );
  const [duplicateFile, setDuplicateFile] = useState<File | null>(null);
  const [extractionAlert, setExtractionAlert] = useState<string | null>(null);

  const [skills, setSkills] = useState<EditableSkill[]>([]);
  const [experiences, setExperiences] = useState<EditableExperience[]>([]);
  const [educations, setEducations] = useState<EditableEducation[]>([]);

  const [newSkillName, setNewSkillName] = useState('');
  const [newSkillLevel, setNewSkillLevel] = useState(3);
  const [confirming, setConfirming] = useState(false);
  const [savingSection, setSavingSection] = useState<string | null>(null);

  const syncStructuredFromScreen = useCallback((data: ProfileConfirmScreenResponse) => {
    setScreen(data);
    setSkills(
      data.skills.map((s) => ({
        localId: nextLocalId(),
        name: s.name,
        level: s.level ?? 3,
        source: s.source,
      }))
    );
    setExperiences(
      data.experiences.map((e) => ({
        localId: nextLocalId(),
        title: e.title,
        company: e.company ?? '',
        startDate: e.startDate ?? '',
        endDate: e.endDate ?? '',
        description: e.description ?? '',
      }))
    );
    setEducations(
      data.educations.map((e) => ({
        localId: nextLocalId(),
        school: e.school,
        major: e.major ?? '',
        degree: e.degree ?? '',
        startDate: e.startDate ?? '',
        endDate: e.endDate ?? '',
      }))
    );
  }, []);

  const loadAll = useCallback(async () => {
    setLoading(true);
    try {
      const [cvList, confirmData, catalog] = await Promise.all([
        apiClient.get<CvResponse[]>('/api/v1/candidates/me/cvs'),
        apiClient.get<ProfileConfirmScreenResponse>('/api/v1/candidates/me/profile/confirm'),
        apiClient.get<CategoryItem[]>('/api/v1/categories?type=SKILL'),
      ]);
      setProfileMissing(false);
      setCvs(cvList);
      setSkillCatalog(catalog);
      syncStructuredFromScreen(confirmData);
    } catch (err) {
      if (err instanceof ApiClientError && err.code === 'HOSO_NOT_FOUND') {
        setProfileMissing(true);
      } else {
        showToast(
          'error',
          err instanceof ApiClientError ? err.userMessage : 'Không tải được dữ liệu CV.'
        );
      }
    } finally {
      setLoading(false);
    }
  }, [showToast, syncStructuredFromScreen]);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  // Polling 2 giây mỗi khi có CV đang PENDING (FR-07)
  useEffect(() => {
    const pendingCvs = cvs.filter((cv) => cv.extractionStatus === 'PENDING');
    if (pendingCvs.length === 0) return undefined;

    const timer = window.setInterval(async () => {
      for (const pending of pendingCvs) {
        try {
          const ext = await apiClient.get<CvExtractionResponse>(
            `/api/v1/candidates/me/cvs/${pending.cvId}/extraction`
          );
          if (ext.extractionStatus !== 'PENDING') {
            if (ext.extractionStatus === 'FAILED') {
              const msg =
                ext.errorCode === 'CV_UNSUPPORTED_LANGUAGE'
                  ? UI_MESSAGES.MSG_03
                  : ext.errorMessage || UI_MESSAGES.MSG_02;
              setExtractionAlert(msg);
              showToast('warning', msg);
            } else {
              setExtractionAlert(null);
              showToast('success', `Đã trích xuất xong CV "${pending.fileName}".`);
            }
            const [updatedCvs, updatedScreen] = await Promise.all([
              apiClient.get<CvResponse[]>('/api/v1/candidates/me/cvs'),
              apiClient.get<ProfileConfirmScreenResponse>('/api/v1/candidates/me/profile/confirm'),
            ]);
            setCvs(updatedCvs);
            syncStructuredFromScreen(updatedScreen);
            break;
          }
        } catch {
          // ignore transient poll error
        }
      }
    }, 2000);

    return () => window.clearInterval(timer);
  }, [cvs, showToast, syncStructuredFromScreen]);

  const handleQuickCreateProfile = async (event: FormEvent) => {
    event.preventDefault();
    if (!quickFullName.trim()) return;
    setCreatingProfile(true);
    try {
      await apiClient.post<HoSoResponse>('/api/v1/candidates/me/profile', {
        fullName: quickFullName.trim(),
        email: user?.email ?? null,
        desiredPosition: quickPosition.trim() || null,
      });
      showToast('success', 'Đã khởi tạo hồ sơ. Bạn có thể tải CV lên ngay.');
      await loadAll();
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không thể tạo hồ sơ.'
      );
    } finally {
      setCreatingProfile(false);
    }
  };

  const uploadFile = async (file: File) => {
    setUploadNotice(null);
    setDuplicateFile(null);
    setExtractionAlert(null);

    if (cvs.length >= 5) {
      setUploadNotice({ kind: 'error', text: UI_MESSAGES.MSG_05 });
      return;
    }

    const lower = file.name.toLowerCase();
    const validExt = lower.endsWith('.pdf') || lower.endsWith('.docx');
    const maxBytes = 5 * 1024 * 1024;
    if (!validExt || file.size === 0 || file.size > maxBytes) {
      setUploadNotice({ kind: 'error', text: UI_MESSAGES.MSG_01 });
      return;
    }

    const formData = new FormData();
    formData.append('file', file);

    setUploading(true);
    try {
      const created = await apiClient.uploadForm<CvResponse>(
        '/api/v1/candidates/me/cvs/upload',
        formData
      );
      setCvs((prev) => [created, ...prev]);
      showToast('success', `Đã tải lên "${created.fileName}". Hệ thống đang trích xuất dữ liệu...`);
      const updatedScreen = await apiClient.get<ProfileConfirmScreenResponse>(
        '/api/v1/candidates/me/profile/confirm'
      );
      setScreen(updatedScreen);
    } catch (err) {
      if (err instanceof ApiClientError) {
        if (err.code === 'CV_DUPLICATE' || err.code === 'CV_DUPLICATE_FILE') {
          setUploadNotice({ kind: 'warning', text: UI_MESSAGES.MSG_04 });
          setDuplicateFile(file);
        } else {
          setUploadNotice({ kind: 'error', text: err.userMessage });
        }
      } else {
        setUploadNotice({ kind: 'error', text: 'Không thể tải CV lên.' });
      }
    } finally {
      setUploading(false);
    }
  };

  const handleFileChange = (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    event.target.value = '';
    if (file) {
      void uploadFile(file);
    }
  };

  const handleReplaceDuplicate = async () => {
    if (!duplicateFile) return;
    const match =
      cvs.find((cv) => cv.fileName.toLowerCase() === duplicateFile.name.toLowerCase()) ?? cvs[0];
    if (!match) {
      setDuplicateFile(null);
      return;
    }
    setUploading(true);
    try {
      await apiClient.del(`/api/v1/candidates/me/cvs/${match.cvId}`);
      setCvs((prev) => prev.filter((item) => item.cvId !== match.cvId));
      const formData = new FormData();
      formData.append('file', duplicateFile);
      const created = await apiClient.uploadForm<CvResponse>(
        '/api/v1/candidates/me/cvs/upload',
        formData
      );
      setCvs((prev) => [created, ...prev.filter((item) => item.cvId !== match.cvId)]);
      setUploadNotice(null);
      setDuplicateFile(null);
      showToast('success', 'Đã thay thế CV cũ và bắt đầu trích xuất lại.');
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không thể thay thế CV cũ.'
      );
    } finally {
      setUploading(false);
    }
  };

  const handleSetPrimary = async (cvId: number) => {
    try {
      await apiClient.put<CvResponse>(`/api/v1/candidates/me/cvs/${cvId}/primary`);
      const updatedCvs = await apiClient.get<CvResponse[]>('/api/v1/candidates/me/cvs');
      setCvs(updatedCvs);
      const updatedScreen = await apiClient.get<ProfileConfirmScreenResponse>(
        '/api/v1/candidates/me/profile/confirm'
      );
      setScreen(updatedScreen);
      showToast('success', 'Đã đặt làm CV chính.');
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không thể đổi CV chính.'
      );
    }
  };

  const handleDeleteCv = async (cvId: number) => {
    try {
      await apiClient.del(`/api/v1/candidates/me/cvs/${cvId}`);
      const [updatedCvs, updatedScreen] = await Promise.all([
        apiClient.get<CvResponse[]>('/api/v1/candidates/me/cvs'),
        apiClient.get<ProfileConfirmScreenResponse>('/api/v1/candidates/me/profile/confirm'),
      ]);
      setCvs(updatedCvs);
      syncStructuredFromScreen(updatedScreen);
      showToast('success', 'Đã xóa CV.');
    } catch (err) {
      showToast('error', err instanceof ApiClientError ? err.userMessage : 'Không thể xóa CV.');
    }
  };

  const handleDownloadCv = async (cv: CvResponse) => {
    try {
      const { blob, fileName } = await apiClient.downloadFile(`/api/v1/cvs/${cv.cvId}/file`);
      triggerBlobDownload(blob, fileName || cv.fileName);
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không thể tải tệp CV.'
      );
    }
  };

  const handleAddSkill = () => {
    const trimmed = newSkillName.trim();
    if (!trimmed) return;
    if (skills.some((s) => s.name.toLowerCase() === trimmed.toLowerCase())) {
      showToast('warning', `Kỹ năng "${trimmed}" đã có trong danh sách.`);
      return;
    }
    setSkills((prev) => [
      ...prev,
      { localId: nextLocalId(), name: trimmed, level: newSkillLevel, source: 'MANUAL' },
    ]);
    setNewSkillName('');
    setNewSkillLevel(3);
  };

  const saveSkills = async () => {
    const items: SkillItemRequest[] = skills
      .filter((s) => s.name.trim().length > 0)
      .map((s) => ({ name: s.name.trim(), level: s.level }));
    await apiClient.put('/api/v1/candidates/me/skills', { items });
  };

  const saveExperiences = async () => {
    for (const exp of experiences) {
      if (!exp.title.trim() || !exp.company.trim() || !exp.startDate) {
        throw new Error('Mỗi kinh nghiệm cần có chức danh, tên công ty và ngày bắt đầu.');
      }
      if (exp.endDate && exp.endDate < exp.startDate) {
        throw new Error(`Kinh nghiệm "${exp.title}": ngày kết thúc phải sau ngày bắt đầu.`);
      }
    }
    const items: ExperienceItemRequest[] = experiences.map((e) => ({
      title: e.title.trim(),
      company: e.company.trim(),
      startDate: e.startDate,
      endDate: e.endDate || null,
      description: e.description.trim() || null,
    }));
    await apiClient.put('/api/v1/candidates/me/experiences', { items });
  };

  const saveEducations = async () => {
    for (const edu of educations) {
      if (!edu.school.trim()) {
        throw new Error('Mỗi mục học vấn cần có tên trường.');
      }
      if (edu.startDate && edu.endDate && edu.endDate < edu.startDate) {
        throw new Error(`Học vấn "${edu.school}": ngày kết thúc phải sau ngày bắt đầu.`);
      }
    }
    const items: EducationItemRequest[] = educations.map((e) => ({
      school: e.school.trim(),
      major: e.major.trim() || null,
      degree: e.degree.trim() || null,
      startDate: e.startDate || null,
      endDate: e.endDate || null,
    }));
    await apiClient.put('/api/v1/candidates/me/educations', { items });
  };

  const handleSaveSection = async (section: 'skills' | 'experiences' | 'educations') => {
    setSavingSection(section);
    try {
      if (section === 'skills') await saveSkills();
      if (section === 'experiences') await saveExperiences();
      if (section === 'educations') await saveEducations();
      const updatedScreen = await apiClient.get<ProfileConfirmScreenResponse>(
        '/api/v1/candidates/me/profile/confirm'
      );
      syncStructuredFromScreen(updatedScreen);
      showToast('success', 'Đã lưu thay đổi.');
    } catch (err) {
      const msg =
        err instanceof ApiClientError
          ? err.userMessage
          : err instanceof Error
            ? err.message
            : 'Không thể lưu dữ liệu.';
      showToast('error', msg);
    } finally {
      setSavingSection(null);
    }
  };

  const handleConfirmProfile = async () => {
    setConfirming(true);
    try {
      await saveSkills();
      await saveExperiences();
      await saveEducations();
      await apiClient.put<ProfileConfirmResponse>('/api/v1/candidates/me/profile/confirm');
      showToast('success', 'Đã xác nhận hồ sơ! Hệ thống đang chuẩn bị gợi ý việc làm phù hợp.');
      navigate('/');
    } catch (err) {
      const msg =
        err instanceof ApiClientError
          ? err.userMessage
          : err instanceof Error
            ? err.message
            : 'Không thể xác nhận hồ sơ.';
      showToast('error', msg);
    } finally {
      setConfirming(false);
    }
  };

  if (loading) {
    return <LoadingSpinner label="Đang tải quản lý CV..." />;
  }

  if (profileMissing) {
    return (
      <div className="ui-card mx-auto max-w-lg p-6 sm:p-8">
        <div className="mb-4 flex h-12 w-12 items-center justify-center rounded-2xl bg-[#F4F1FF] text-[#6D4AFF]">
          <FileText className="h-6 w-6" />
        </div>
        <h1 className="text-xl font-extrabold text-[#17112B]">Tạo hồ sơ trước khi tải CV</h1>
        <p className="mt-1.5 text-sm text-[#6E6887]">
          Bạn chưa có hồ sơ ứng viên. Điền nhanh thông tin cơ bản bên dưới hoặc mở trang{' '}
          <Link to="/candidate/profile" className="font-semibold text-[#6D4AFF] underline">
            Hồ sơ cá nhân
          </Link>
          .
        </p>
        <form onSubmit={handleQuickCreateProfile} className="mt-5 space-y-4">
          <div>
            <label className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
              Họ và tên <span className="text-rose-600">*</span>
            </label>
            <input
              type="text"
              required
              value={quickFullName}
              onChange={(e) => setQuickFullName(e.target.value)}
              placeholder="Nguyễn Văn A"
              className="ui-input px-3.5 py-2.5 text-sm"
            />
          </div>
          <div>
            <label className="mb-1.5 block text-sm font-semibold text-[#3C3554]">
              Vị trí mong muốn
            </label>
            <input
              type="text"
              value={quickPosition}
              onChange={(e) => setQuickPosition(e.target.value)}
              placeholder="Backend Developer"
              className="ui-input px-3.5 py-2.5 text-sm"
            />
          </div>
          <button
            type="submit"
            disabled={creatingProfile}
            className="ui-btn-primary w-full rounded-xl px-4 py-2.5 text-sm font-bold disabled:opacity-60"
          >
            {creatingProfile ? 'Đang khởi tạo...' : 'Tạo hồ sơ & Bắt đầu tải CV'}
          </button>
        </form>
      </div>
    );
  }

  const cvSteps = [
    { label: 'Tải lên CV', done: cvs.length > 0 },
    { label: 'Kỹ năng', done: skills.length > 0 },
    { label: 'Kinh nghiệm & Học vấn', done: experiences.length > 0 || educations.length > 0 },
    { label: 'Xác nhận hồ sơ', done: screen?.profileStatus === 'CONFIRMED' },
  ];
  const completedSteps = cvSteps.filter((s) => s.done).length;

  return (
    <div className="space-y-6">
      <PageHeader
        title="Quản lý CV &"
        highlight="Xác nhận hồ sơ"
        subtitle="Tải tối đa 5 CV (PDF/DOCX ≤ 5 MB), rà soát dữ liệu AI trích xuất hoặc nhập tay rồi xác nhận để nhận gợi ý."
        actions={
          <div className="flex items-center gap-2.5">
            {screen && (
              <StatusBadge
                label={PROFILE_STATUS_META[screen.profileStatus].label}
                className={PROFILE_STATUS_META[screen.profileStatus].className}
              />
            )}
            <label
              className={`ui-btn-primary inline-flex cursor-pointer items-center gap-2 rounded-xl px-4 py-2.5 text-sm font-bold ${
                uploading ? 'pointer-events-none opacity-60' : ''
              }`}
            >
              {uploading ? (
                <Loader2 className="h-4 w-4 animate-spin" />
              ) : (
                <UploadCloud className="h-4 w-4" />
              )}
              {uploading ? 'Đang tải lên...' : 'Thêm CV mới'}
              <input
                type="file"
                accept=".pdf,.docx,application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                onChange={handleFileChange}
                className="hidden"
              />
            </label>
          </div>
        }
      />

      {/* Thanh tiến trình hoàn thiện CV (lấy cảm hứng từ stepper ảnh 1 Cvoxi) */}
      <section className="ui-card p-4 sm:p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-3">
            <span className="flex h-10 w-10 items-center justify-center rounded-2xl bg-[#F4F1FF] text-[#6D4AFF]">
              <Sparkles className="h-5 w-5" />
            </span>
            <div>
              <p className="text-sm font-bold text-[#17112B]">Tiến độ hoàn thiện hồ sơ AI</p>
              <p className="text-xs text-[#7F7996]">
                Hoàn thành {completedSteps}/{cvSteps.length} bước để tối ưu độ chính xác gợi ý
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2 sm:gap-3">
            {cvSteps.map((step, idx) => (
              <div
                key={step.label}
                className={`inline-flex items-center gap-2 rounded-full border px-3 py-1.5 text-xs font-semibold ${
                  step.done
                    ? 'border-[#D7CCFF] bg-[#F4F1FF] text-[#4A28CC]'
                    : 'border-[#EAE6F7] bg-[#FAF9FE] text-[#7F7996]'
                }`}
              >
                <span
                  className={`flex h-5 w-5 items-center justify-center rounded-full text-[11px] font-bold ${
                    step.done
                      ? 'bg-[#6D4AFF] text-white'
                      : 'bg-[#E6E1F5] text-[#6E6887]'
                  }`}
                >
                  {step.done ? '✓' : idx + 1}
                </span>
                <span>{step.label}</span>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* Khối 1: Danh sách CV */}
      <section className="ui-card p-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-base font-extrabold text-[#17112B]">
              Danh sách CV của bạn{' '}
              <span className="ml-1 rounded-full bg-[#F4F1FF] px-2.5 py-0.5 text-xs font-bold text-[#6D4AFF]">
                {cvs.length}/5
              </span>
            </h2>
            <p className="mt-0.5 text-xs text-[#7F7996]">
              Luôn có đúng một CV chính dùng để AI phân tích và gợi ý việc làm phù hợp.
            </p>
          </div>
        </div>

        {uploadNotice && (
          <div
            className={`mt-4 flex flex-wrap items-center justify-between gap-3 rounded-2xl border px-4 py-3 text-sm ${
              uploadNotice.kind === 'warning'
                ? 'border-amber-200 bg-amber-50 text-amber-900'
                : 'border-rose-200 bg-rose-50 text-rose-800'
            }`}
          >
            <span>{uploadNotice.text}</span>
            {duplicateFile && (
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={handleReplaceDuplicate}
                  className="rounded-xl bg-amber-600 px-3 py-1.5 text-xs font-bold text-white hover:bg-amber-700"
                >
                  Thay bản cũ
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setDuplicateFile(null);
                    setUploadNotice(null);
                  }}
                  className="rounded-xl border border-amber-300 bg-white px-3 py-1.5 text-xs font-semibold text-amber-900"
                >
                  Hủy
                </button>
              </div>
            )}
          </div>
        )}

        {extractionAlert && (
          <div className="mt-4 flex items-start gap-2.5 rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
            <div>
              <p className="font-semibold">{extractionAlert}</p>
              <p className="mt-0.5 text-xs text-amber-800">
                Bạn vẫn có thể nhập tay kỹ năng, kinh nghiệm, học vấn ở các bảng bên dưới và bấm Xác
                nhận hồ sơ.
              </p>
            </div>
          </div>
        )}

        {cvs.length === 0 ? (
          <div className="mt-5 rounded-2xl border border-dashed border-[#D7CCFF] bg-[#FAF9FE] py-10 text-center text-sm text-[#6E6887]">
            Chưa có CV nào. Hãy bấm &ldquo;Thêm CV mới&rdquo; để tải tệp PDF hoặc DOCX đầu tiên lên.
          </div>
        ) : (
          <div className="mt-4 space-y-3">
            {cvs.map((cv) => (
              <div
                key={cv.cvId}
                className={`flex flex-wrap items-center justify-between gap-3 rounded-2xl border p-4 transition ${
                  cv.isPrimary
                    ? 'border-[#C9B9FF] bg-[#FAF8FF] shadow-xs'
                    : 'border-[#EAE6F7] bg-white hover:border-[#D7CCFF]'
                }`}
              >
                <div className="flex items-center gap-3.5">
                  <div
                    className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl ${
                      cv.isPrimary
                        ? 'bg-gradient-to-br from-[#7B54FF] to-[#5B35F5] text-white shadow-sm'
                        : 'bg-[#F4F1FF] text-[#6D4AFF]'
                    }`}
                  >
                    <FileText className="h-5 w-5" />
                  </div>
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="text-sm font-bold text-[#17112B]">{cv.fileName}</span>
                      {cv.isPrimary && (
                        <span className="inline-flex items-center gap-1 rounded-full bg-[#F4F1FF] px-2.5 py-0.5 text-xs font-bold text-[#5B35F5] ring-1 ring-[#D7CCFF]">
                          <Star className="h-3 w-3 fill-[#6D4AFF] text-[#6D4AFF]" />
                          CV chính
                        </span>
                      )}
                      {cv.extractionStatus === 'PENDING' && (
                        <span className="inline-flex items-center gap-1 rounded-full bg-sky-50 px-2.5 py-0.5 text-xs font-semibold text-sky-700">
                          <Loader2 className="h-3 w-3 animate-spin" />
                          Đang trích xuất...
                        </span>
                      )}
                      {cv.extractionStatus === 'DONE' && (
                        <span className="rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-700">
                          Trích xuất xong
                        </span>
                      )}
                      {cv.extractionStatus === 'FAILED' && (
                        <span className="rounded-full bg-amber-50 px-2.5 py-0.5 text-xs font-semibold text-amber-800">
                          Cần nhập tay
                        </span>
                      )}
                    </div>
                    <div className="mt-1 text-xs text-[#7F7996]">
                      {cv.fileType} · {cv.fileSizeKb ?? 0} KB · Tải lên {formatDateTime(cv.uploadedAt)}
                    </div>
                  </div>
                </div>

                <div className="flex flex-wrap items-center gap-2">
                  <button
                    type="button"
                    onClick={() => handleDownloadCv(cv)}
                    className="inline-flex items-center gap-1.5 rounded-xl border border-[#E2DDF4] bg-white px-3 py-1.5 text-xs font-semibold text-[#4E4866] hover:border-[#C9B9FF] hover:bg-[#F4F1FF] hover:text-[#5B35F5]"
                  >
                    <Download className="h-3.5 w-3.5" />
                    Xem / Tải
                  </button>
                  {!cv.isPrimary && (
                    <button
                      type="button"
                      onClick={() => handleSetPrimary(cv.cvId)}
                      className="rounded-xl border border-[#D7CCFF] bg-[#F4F1FF] px-3 py-1.5 text-xs font-semibold text-[#5B35F5] hover:bg-[#EAE4FF]"
                    >
                      Đặt làm chính
                    </button>
                  )}
                  <button
                    type="button"
                    onClick={() => handleDeleteCv(cv.cvId)}
                    className="inline-flex items-center gap-1 rounded-xl border border-rose-200 bg-rose-50 px-3 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-100"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                    Xóa
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>

      {/* Khối 2: Kỹ năng (phân biệt EXTRACTED viền vàng vs MANUAL viền tím nhạt) */}
      <section className="ui-card p-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-base font-extrabold text-[#17112B]">Kỹ năng</h2>
            <p className="mt-1 flex flex-wrap items-center gap-2 text-xs text-[#7F7996]">
              <span className="inline-flex items-center gap-1 rounded-lg border border-amber-300 bg-amber-50 px-2 py-0.5 font-medium text-amber-800">
                <Sparkles className="h-3 w-3" /> Viền vàng = AI trích xuất
              </span>
              <span className="inline-flex items-center gap-1 rounded-lg border border-[#E2DDF4] bg-white px-2 py-0.5 font-medium text-[#4E4866]">
                Viền trắng = Nhập tay
              </span>
            </p>
          </div>
          <button
            type="button"
            disabled={savingSection === 'skills'}
            onClick={() => handleSaveSection('skills')}
            className="rounded-xl border border-[#E2DDF4] bg-white px-3.5 py-2 text-xs font-bold text-[#4E4866] hover:border-[#C9B9FF] hover:bg-[#F4F1FF] hover:text-[#5B35F5] disabled:opacity-60"
          >
            {savingSection === 'skills' ? 'Đang lưu...' : 'Lưu kỹ năng'}
          </button>
        </div>

        <div className="mt-4 flex flex-wrap gap-2.5">
          {skills.length === 0 ? (
            <p className="text-sm text-[#7F7996]">
              Chưa có kỹ năng nào. Thêm kỹ năng ở bên dưới trước khi xác nhận hồ sơ.
            </p>
          ) : (
            skills.map((skill) => (
              <div
                key={skill.localId}
                className={`flex items-center gap-2 rounded-xl border px-3 py-2 text-sm ${
                  skill.source === 'EXTRACTED'
                    ? 'border-amber-300 bg-amber-50/70'
                    : 'border-[#E2DDF4] bg-[#FAF9FE]'
                }`}
              >
                <span className="font-bold text-[#17112B]">{skill.name}</span>
                <select
                  aria-label={`Mức độ ${skill.name}`}
                  value={skill.level}
                  onChange={(e) => {
                    const lvl = Number(e.target.value);
                    setSkills((prev) =>
                      prev.map((item) =>
                        item.localId === skill.localId
                          ? { ...item, level: lvl, source: 'MANUAL' }
                          : item
                      )
                    );
                  }}
                  className="rounded-lg border border-[#E2DDF4] bg-white px-2 py-0.5 text-xs font-medium text-[#3C3554]"
                >
                  {[1, 2, 3, 4, 5].map((lv) => (
                    <option key={lv} value={lv}>
                      Cấp {lv}
                    </option>
                  ))}
                </select>
                <span className="text-[11px] font-medium text-[#7F7996]">
                  {skill.source === 'EXTRACTED' ? 'AI trích' : 'Nhập tay'}
                </span>
                <button
                  type="button"
                  onClick={() =>
                    setSkills((prev) => prev.filter((item) => item.localId !== skill.localId))
                  }
                  aria-label={`Xóa kỹ năng ${skill.name}`}
                  className="text-[#8F89A6] hover:text-rose-600"
                >
                  <Trash2 className="h-3.5 w-3.5" />
                </button>
              </div>
            ))
          )}
        </div>

        <div className="mt-5 flex flex-wrap items-center gap-2.5 border-t border-[#F2EFFA] pt-4">
          <input
            type="text"
            list="skill-catalog-datalist"
            value={newSkillName}
            onChange={(e) => setNewSkillName(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter') {
                e.preventDefault();
                handleAddSkill();
              }
            }}
            placeholder="Nhập hoặc chọn kỹ năng (VD: Java, React, SQL...)"
            className="ui-input min-w-56 flex-1 px-3.5 py-2.5 text-sm"
          />
          <datalist id="skill-catalog-datalist">
            {skillCatalog.map((cat) => (
              <option key={cat.categoryId} value={cat.name} />
            ))}
          </datalist>
          <select
            value={newSkillLevel}
            onChange={(e) => setNewSkillLevel(Number(e.target.value))}
            className="ui-input w-auto px-3 py-2.5 text-sm"
          >
            {[1, 2, 3, 4, 5].map((lv) => (
              <option key={lv} value={lv}>
                Mức {lv}/5
              </option>
            ))}
          </select>
          <button
            type="button"
            onClick={handleAddSkill}
            className="inline-flex items-center gap-1.5 rounded-xl bg-[#170E30] px-4 py-2.5 text-sm font-bold text-white hover:bg-[#2A185E]"
          >
            <Plus className="h-4 w-4" />
            Thêm
          </button>
        </div>
      </section>

      {/* Khối 3: Kinh nghiệm làm việc */}
      <section className="ui-card p-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="text-base font-extrabold text-[#17112B]">Kinh nghiệm làm việc</h2>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() =>
                setExperiences((prev) => [
                  ...prev,
                  {
                    localId: nextLocalId(),
                    title: '',
                    company: '',
                    startDate: '',
                    endDate: '',
                    description: '',
                  },
                ])
              }
              className="inline-flex items-center gap-1 rounded-xl border border-[#D7CCFF] bg-[#F4F1FF] px-3.5 py-2 text-xs font-bold text-[#5B35F5] hover:bg-[#EAE4FF]"
            >
              <Plus className="h-3.5 w-3.5" />
              Nhập tay thêm
            </button>
            <button
              type="button"
              disabled={savingSection === 'experiences'}
              onClick={() => handleSaveSection('experiences')}
              className="rounded-xl border border-[#E2DDF4] bg-white px-3.5 py-2 text-xs font-bold text-[#4E4866] hover:border-[#C9B9FF] hover:bg-[#F4F1FF] hover:text-[#5B35F5] disabled:opacity-60"
            >
              {savingSection === 'experiences' ? 'Đang lưu...' : 'Lưu kinh nghiệm'}
            </button>
          </div>
        </div>

        <div className="mt-4 space-y-4">
          {experiences.length === 0 ? (
            <p className="text-sm text-[#7F7996]">Chưa có kinh nghiệm làm việc.</p>
          ) : (
            experiences.map((exp, idx) => (
              <div
                key={exp.localId}
                className="rounded-2xl border border-[#EAE6F7] bg-[#FAF9FE] p-4"
              >
                <div className="mb-3 flex items-center justify-between">
                  <span className="text-xs font-bold uppercase tracking-wider text-[#6D4AFF]">
                    Kinh nghiệm #{idx + 1}
                  </span>
                  <button
                    type="button"
                    onClick={() =>
                      setExperiences((prev) => prev.filter((item) => item.localId !== exp.localId))
                    }
                    className="text-xs font-semibold text-rose-600 hover:underline"
                  >
                    Xóa mục này
                  </button>
                </div>
                <div className="grid gap-3 sm:grid-cols-2">
                  <input
                    type="text"
                    placeholder="Chức danh *"
                    value={exp.title}
                    onChange={(e) =>
                      setExperiences((prev) =>
                        prev.map((it) =>
                          it.localId === exp.localId ? { ...it, title: e.target.value } : it
                        )
                      )
                    }
                    className="ui-input px-3.5 py-2 text-sm"
                  />
                  <input
                    type="text"
                    placeholder="Công ty *"
                    value={exp.company}
                    onChange={(e) =>
                      setExperiences((prev) =>
                        prev.map((it) =>
                          it.localId === exp.localId ? { ...it, company: e.target.value } : it
                        )
                      )
                    }
                    className="ui-input px-3.5 py-2 text-sm"
                  />
                  <div>
                    <label className="mb-1 block text-xs font-medium text-[#6E6887]">Từ ngày *</label>
                    <input
                      type="date"
                      value={exp.startDate}
                      onChange={(e) =>
                        setExperiences((prev) =>
                          prev.map((it) =>
                            it.localId === exp.localId ? { ...it, startDate: e.target.value } : it
                          )
                        )
                      }
                      className="ui-input px-3 py-2 text-sm"
                    />
                  </div>
                  <div>
                    <label className="mb-1 block text-xs font-medium text-[#6E6887]">
                      Đến ngày (để trống nếu đang làm)
                    </label>
                    <input
                      type="date"
                      value={exp.endDate}
                      onChange={(e) =>
                        setExperiences((prev) =>
                          prev.map((it) =>
                            it.localId === exp.localId ? { ...it, endDate: e.target.value } : it
                          )
                        )
                      }
                      className="ui-input px-3 py-2 text-sm"
                    />
                  </div>
                </div>
                <textarea
                  rows={2}
                  placeholder="Mô tả công việc chính..."
                  value={exp.description}
                  onChange={(e) =>
                    setExperiences((prev) =>
                      prev.map((it) =>
                        it.localId === exp.localId ? { ...it, description: e.target.value } : it
                      )
                    )
                  }
                  className="ui-input mt-3 px-3.5 py-2 text-sm"
                />
              </div>
            ))
          )}
        </div>
      </section>

      {/* Khối 4: Học vấn */}
      <section className="ui-card p-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="text-base font-extrabold text-[#17112B]">Học vấn</h2>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() =>
                setEducations((prev) => [
                  ...prev,
                  {
                    localId: nextLocalId(),
                    school: '',
                    major: '',
                    degree: '',
                    startDate: '',
                    endDate: '',
                  },
                ])
              }
              className="inline-flex items-center gap-1 rounded-xl border border-[#D7CCFF] bg-[#F4F1FF] px-3.5 py-2 text-xs font-bold text-[#5B35F5] hover:bg-[#EAE4FF]"
            >
              <Plus className="h-3.5 w-3.5" />
              Nhập tay thêm
            </button>
            <button
              type="button"
              disabled={savingSection === 'educations'}
              onClick={() => handleSaveSection('educations')}
              className="rounded-xl border border-[#E2DDF4] bg-white px-3.5 py-2 text-xs font-bold text-[#4E4866] hover:border-[#C9B9FF] hover:bg-[#F4F1FF] hover:text-[#5B35F5] disabled:opacity-60"
            >
              {savingSection === 'educations' ? 'Đang lưu...' : 'Lưu học vấn'}
            </button>
          </div>
        </div>

        <div className="mt-4 space-y-4">
          {educations.length === 0 ? (
            <p className="text-sm text-[#7F7996]">Chưa có thông tin học vấn.</p>
          ) : (
            educations.map((edu, idx) => (
              <div
                key={edu.localId}
                className="rounded-2xl border border-[#EAE6F7] bg-[#FAF9FE] p-4"
              >
                <div className="mb-3 flex items-center justify-between">
                  <span className="text-xs font-bold uppercase tracking-wider text-[#6D4AFF]">
                    Học vấn #{idx + 1}
                  </span>
                  <button
                    type="button"
                    onClick={() =>
                      setEducations((prev) => prev.filter((item) => item.localId !== edu.localId))
                    }
                    className="text-xs font-semibold text-rose-600 hover:underline"
                  >
                    Xóa mục này
                  </button>
                </div>
                <div className="grid gap-3 sm:grid-cols-3">
                  <input
                    type="text"
                    placeholder="Trường học *"
                    value={edu.school}
                    onChange={(e) =>
                      setEducations((prev) =>
                        prev.map((it) =>
                          it.localId === edu.localId ? { ...it, school: e.target.value } : it
                        )
                      )
                    }
                    className="ui-input px-3.5 py-2 text-sm"
                  />
                  <input
                    type="text"
                    placeholder="Chuyên ngành"
                    value={edu.major}
                    onChange={(e) =>
                      setEducations((prev) =>
                        prev.map((it) =>
                          it.localId === edu.localId ? { ...it, major: e.target.value } : it
                        )
                      )
                    }
                    className="ui-input px-3.5 py-2 text-sm"
                  />
                  <input
                    type="text"
                    placeholder="Bằng cấp"
                    value={edu.degree}
                    onChange={(e) =>
                      setEducations((prev) =>
                        prev.map((it) =>
                          it.localId === edu.localId ? { ...it, degree: e.target.value } : it
                        )
                      )
                    }
                    className="ui-input px-3.5 py-2 text-sm"
                  />
                </div>
                <div className="mt-3 grid gap-3 sm:grid-cols-2">
                  <div>
                    <label className="mb-1 block text-xs font-medium text-[#6E6887]">Từ ngày</label>
                    <input
                      type="date"
                      value={edu.startDate}
                      onChange={(e) =>
                        setEducations((prev) =>
                          prev.map((it) =>
                            it.localId === edu.localId ? { ...it, startDate: e.target.value } : it
                          )
                        )
                      }
                      className="ui-input px-3 py-2 text-sm"
                    />
                  </div>
                  <div>
                    <label className="mb-1 block text-xs font-medium text-[#6E6887]">Đến ngày</label>
                    <input
                      type="date"
                      value={edu.endDate}
                      onChange={(e) =>
                        setEducations((prev) =>
                          prev.map((it) =>
                            it.localId === edu.localId ? { ...it, endDate: e.target.value } : it
                          )
                        )
                      }
                      className="ui-input px-3 py-2 text-sm"
                    />
                  </div>
                </div>
              </div>
            ))
          )}
        </div>
      </section>

      {/* Thanh xác nhận hồ sơ */}
      <div className="sticky bottom-4 flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-[#C9B9FF] bg-white/95 p-4 shadow-xl shadow-[#1C113D]/10 backdrop-blur-md">
        <div className="text-sm text-[#4E4866]">
          Cần ít nhất <strong className="text-[#17112B]">1 CV</strong> và{' '}
          <strong className="text-[#17112B]">1 kỹ năng</strong> để xác nhận hồ sơ và kích hoạt gợi ý
          việc làm AI.
        </div>
        <button
          type="button"
          disabled={confirming || cvs.length === 0}
          onClick={handleConfirmProfile}
          className="ui-btn-primary inline-flex items-center gap-2 rounded-xl px-5 py-2.5 text-sm font-bold disabled:cursor-not-allowed disabled:opacity-50"
        >
          <CheckCircle2 className="h-4 w-4" />
          {confirming ? 'Đang xác nhận...' : 'Xác nhận hồ sơ'}
        </button>
      </div>
    </div>
  );
}

