import { useCallback, useEffect, useState } from 'react';
import {
  Activity,
  Briefcase,
  Cpu,
  Database,
  FileText,
  FolderTree,
  Lock,
  Pencil,
  Plus,
  Send,
  Sparkles,
  Trash2,
  Unlock,
  Users,
} from 'lucide-react';
import { ApiClientError, apiClient } from '../../lib/apiClient';
import {
  ACCOUNT_STATUS_META,
  ROLE_LABELS,
  formatDateTime,
} from '../../lib/format';
import { useAuth } from '../../contexts/authContext';
import { useToast } from '../../contexts/toastContext';
import { LoadingSpinner, Modal, PageHeader, Pagination, StatusBadge } from '../../components/UiPrimitives';
import type {
  AccountStatus,
  AdminCategoryRequest,
  AdminStatsResponse,
  AdminUserItem,
  CategoryItem,
  CategoryType,
  PageResponse,
  Role,
} from '../../types/api';

type AdminTab = 'users' | 'categories';

interface CategoryFormState {
  id: number | null;
  name: string;
  type: CategoryType;
  isActive: boolean;
  parentId: string;
  aliasesText: string;
}

const EMPTY_CATEGORY_FORM: CategoryFormState = {
  id: null,
  name: '',
  type: 'SKILL',
  isActive: true,
  parentId: '',
  aliasesText: '',
};

export function AdminDashboardPage() {
  const { user: currentUser } = useAuth();
  const { showToast } = useToast();

  const [stats, setStats] = useState<AdminStatsResponse | null>(null);
  const [statsLoading, setStatsLoading] = useState(true);
  const [activeTab, setActiveTab] = useState<AdminTab>('users');

  // Users tab state
  const [roleFilter, setRoleFilter] = useState<'ALL' | Role>('ALL');
  const [accountStatusFilter, setAccountStatusFilter] = useState<'ALL' | AccountStatus>('ALL');
  const [usersPage, setUsersPage] = useState(0);
  const [usersData, setUsersData] = useState<PageResponse<AdminUserItem> | null>(null);
  const [usersLoading, setUsersLoading] = useState(false);
  const [updatingUserId, setUpdatingUserId] = useState<number | null>(null);

  // Categories tab state
  const [categoryTypeFilter, setCategoryTypeFilter] = useState<'ALL' | CategoryType>('ALL');
  const [onlyActiveFilter, setOnlyActiveFilter] = useState(false);
  const [categoriesPage, setCategoriesPage] = useState(0);
  const [categoriesData, setCategoriesData] = useState<PageResponse<CategoryItem> | null>(null);
  const [categoriesLoading, setCategoriesLoading] = useState(false);

  const [categoryModalOpen, setCategoryModalOpen] = useState(false);
  const [categoryForm, setCategoryForm] = useState<CategoryFormState>(EMPTY_CATEGORY_FORM);
  const [savingCategory, setSavingCategory] = useState(false);
  const [deletingCategory, setDeletingCategory] = useState<CategoryItem | null>(null);

  const loadStats = useCallback(async () => {
    setStatsLoading(true);
    try {
      const res = await apiClient.get<AdminStatsResponse>('/api/v1/admin/stats');
      setStats(res);
    } catch (error) {
      const msg = error instanceof ApiClientError ? error.userMessage : 'Không tải được số liệu thống kê.';
      showToast('error', msg);
    } finally {
      setStatsLoading(false);
    }
  }, [showToast]);

  const loadUsers = useCallback(async () => {
    setUsersLoading(true);
    try {
      const params = new URLSearchParams({
        page: String(usersPage),
        size: '15',
      });
      if (roleFilter !== 'ALL') {
        params.set('role', roleFilter);
      }
      if (accountStatusFilter !== 'ALL') {
        params.set('status', accountStatusFilter);
      }
      const res = await apiClient.get<PageResponse<AdminUserItem>>(`/api/v1/admin/users?${params.toString()}`);
      setUsersData(res);
    } catch (error) {
      const msg = error instanceof ApiClientError ? error.userMessage : 'Không tải được danh sách người dùng.';
      showToast('error', msg);
    } finally {
      setUsersLoading(false);
    }
  }, [usersPage, roleFilter, accountStatusFilter, showToast]);

  const loadCategories = useCallback(async () => {
    setCategoriesLoading(true);
    try {
      const params = new URLSearchParams({
        page: String(categoriesPage),
        size: '20',
        onlyActive: String(onlyActiveFilter),
      });
      if (categoryTypeFilter !== 'ALL') {
        params.set('type', categoryTypeFilter);
      }
      const res = await apiClient.get<PageResponse<CategoryItem>>(
        `/api/v1/admin/categories?${params.toString()}`
      );
      setCategoriesData(res);
    } catch (error) {
      const msg = error instanceof ApiClientError ? error.userMessage : 'Không tải được danh mục.';
      showToast('error', msg);
    } finally {
      setCategoriesLoading(false);
    }
  }, [categoriesPage, categoryTypeFilter, onlyActiveFilter, showToast]);

  useEffect(() => {
    void loadStats();
  }, [loadStats]);

  useEffect(() => {
    if (activeTab === 'users') {
      void loadUsers();
    } else {
      void loadCategories();
    }
  }, [activeTab, loadUsers, loadCategories]);

  const handleToggleUserStatus = async (item: AdminUserItem) => {
    if (currentUser && item.accountId === currentUser.accountId) {
      showToast('warning', 'Không thể tự khóa tài khoản quản trị đang đăng nhập.');
      return;
    }
    const nextStatus: AccountStatus = item.status === 'LOCKED' ? 'ACTIVE' : 'LOCKED';
    setUpdatingUserId(item.accountId);
    try {
      await apiClient.put<void>(`/api/v1/admin/users/${item.accountId}/status`, {
        status: nextStatus,
      });
      showToast(
        'success',
        nextStatus === 'LOCKED' ? `Đã khóa tài khoản ${item.email}.` : `Đã mở khóa tài khoản ${item.email}.`
      );
      await Promise.all([loadUsers(), loadStats()]);
    } catch (error) {
      const msg = error instanceof ApiClientError ? error.userMessage : 'Không cập nhật được trạng thái tài khoản.';
      showToast('error', msg);
    } finally {
      setUpdatingUserId(null);
    }
  };

  const openCreateCategoryModal = () => {
    setCategoryForm({
      ...EMPTY_CATEGORY_FORM,
      type: categoryTypeFilter === 'ALL' ? 'SKILL' : categoryTypeFilter,
    });
    setCategoryModalOpen(true);
  };

  const openEditCategoryModal = (cat: CategoryItem) => {
    setCategoryForm({
      id: cat.categoryId,
      name: cat.name,
      type: cat.type,
      isActive: cat.isActive,
      parentId: cat.parentId != null ? String(cat.parentId) : '',
      aliasesText: (cat.aliases ?? []).join(', '),
    });
    setCategoryModalOpen(true);
  };

  const handleSaveCategory = async (event: React.FormEvent) => {
    event.preventDefault();
    const trimmedName = categoryForm.name.trim();
    if (!trimmedName) {
      showToast('warning', 'Tên danh mục không được để trống.');
      return;
    }

    const aliases = categoryForm.aliasesText
      .split(',')
      .map((s) => s.trim())
      .filter((s) => s.length > 0);

    const parsedParentId = categoryForm.parentId.trim() ? Number(categoryForm.parentId.trim()) : null;
    if (categoryForm.parentId.trim() && Number.isNaN(parsedParentId)) {
      showToast('warning', 'Mã danh mục cha phải là số nguyên.');
      return;
    }

    const payload: AdminCategoryRequest = {
      name: trimmedName,
      type: categoryForm.type,
      isActive: categoryForm.isActive,
      parentId: parsedParentId,
      aliases,
    };

    setSavingCategory(true);
    try {
      if (categoryForm.id != null) {
        await apiClient.put<void>(`/api/v1/admin/categories/${categoryForm.id}`, payload);
        showToast('success', `Đã cập nhật danh mục "${trimmedName}".`);
      } else {
        await apiClient.post<number>('/api/v1/admin/categories', payload);
        showToast('success', `Đã thêm danh mục "${trimmedName}".`);
      }
      setCategoryModalOpen(false);
      await loadCategories();
    } catch (error) {
      const msg = error instanceof ApiClientError ? error.userMessage : 'Không lưu được danh mục.';
      showToast('error', msg);
    } finally {
      setSavingCategory(false);
    }
  };

  const handleDeleteCategory = async () => {
    if (!deletingCategory) return;
    setSavingCategory(true);
    try {
      await apiClient.del<void>(`/api/v1/admin/categories/${deletingCategory.categoryId}`);
      showToast('success', `Đã xóa danh mục "${deletingCategory.name}".`);
      setDeletingCategory(null);
      await loadCategories();
    } catch (error) {
      const msg = error instanceof ApiClientError ? error.userMessage : 'Không thể xóa danh mục này.';
      showToast('error', msg);
    } finally {
      setSavingCategory(false);
    }
  };

  return (
    <div className="space-y-6">
      <PageHeader
        title="Thống kê &"
        highlight="Quản trị hệ thống"
        subtitle="Theo dõi số liệu vận hành toàn hệ thống, quản lý tài khoản và từ điển Ngành nghề / Kỹ năng chuẩn hóa."
      />

      {/* 4 Overview Stat Cards */}
      {statsLoading ? (
        <LoadingSpinner label="Đang tải thống kê tổng quan..." />
      ) : stats ? (
        <div className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <div className="relative overflow-hidden rounded-3xl bg-gradient-to-br from-[#1C113D] via-[#2A185E] to-[#3B2182] p-5 text-white shadow-lg shadow-[#1C113D]/15">
              <div className="pointer-events-none absolute -right-6 -top-6 h-20 w-20 rounded-full bg-[#8866FF]/35 blur-xl" />
              <div className="relative flex items-center justify-between">
                <span className="text-xs font-bold tracking-wider text-white/70 uppercase">Tin tuyển dụng</span>
                <span className="flex h-10 w-10 items-center justify-center rounded-2xl bg-white/15 text-[#D7CCFF]">
                  <Briefcase className="h-5 w-5" />
                </span>
              </div>
              <p className="relative mt-3 text-3xl font-extrabold text-white">{stats.totalJobs}</p>
              <p className="relative mt-1 text-xs text-white/75">
                Chờ duyệt: <strong className="text-amber-300">{stats.pendingJobs}</strong> · Đã duyệt:{' '}
                <strong className="text-emerald-300">{stats.approvedJobs}</strong>
              </p>
            </div>

            <div className="ui-card p-5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold tracking-wider text-[#7F7996] uppercase">Ứng viên</span>
                <span className="flex h-10 w-10 items-center justify-center rounded-2xl bg-emerald-50 text-emerald-600">
                  <Users className="h-5 w-5" />
                </span>
              </div>
              <p className="mt-3 text-3xl font-extrabold text-[#17112B]">{stats.totalCandidates}</p>
              <p className="mt-1 text-xs text-[#6E6887]">
                Hoạt động: <strong className="text-emerald-700">{stats.activeCandidates}</strong> · Đã khóa:{' '}
                <strong className="text-rose-700">{stats.lockedCandidates}</strong>
              </p>
            </div>

            <div className="ui-card p-5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold tracking-wider text-[#7F7996] uppercase">Hồ sơ ứng tuyển</span>
                <span className="flex h-10 w-10 items-center justify-center rounded-2xl bg-[#F4F1FF] text-[#6D4AFF]">
                  <Send className="h-5 w-5" />
                </span>
              </div>
              <p className="mt-3 text-3xl font-extrabold text-[#17112B]">{stats.totalApplications}</p>
              <p className="mt-1 text-xs text-[#6E6887]">
                Phỏng vấn: <strong className="text-amber-700">{stats.interviewApplications}</strong> · Đã nhận:{' '}
                <strong className="text-emerald-700">{stats.hiredApplications}</strong>
              </p>
            </div>

            <div className="ui-card p-5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold tracking-wider text-[#7F7996] uppercase">CV đã tải lên</span>
                <span className="flex h-10 w-10 items-center justify-center rounded-2xl bg-amber-50 text-amber-600">
                  <FileText className="h-5 w-5" />
                </span>
              </div>
              <p className="mt-3 text-3xl font-extrabold text-[#17112B]">{stats.totalCvs}</p>
              <p className="mt-1 text-xs text-[#6E6887]">
                Ứng viên chưa xác thực: <strong className="text-[#17112B]">{stats.unverifiedCandidates}</strong>
              </p>
            </div>
          </div>

          <div className="flex flex-wrap gap-x-6 gap-y-1.5 rounded-2xl border border-[#EAE6F7] bg-white px-5 py-3 text-xs text-[#6E6887]">
            <span>Tin nháp: <strong className="text-[#17112B]">{stats.draftJobs}</strong></span>
            <span>Tin bị từ chối: <strong className="text-[#17112B]">{stats.rejectedJobs}</strong></span>
            <span>Tin đã đóng: <strong className="text-[#17112B]">{stats.closedJobs}</strong></span>
            <span>Ứng tuyển mới: <strong className="text-[#17112B]">{stats.submittedApplications}</strong></span>
            <span>Đã xem: <strong className="text-[#17112B]">{stats.viewedApplications}</strong></span>
            <span>Từ chối ứng viên: <strong className="text-[#17112B]">{stats.rejectedApplications}</strong></span>
            <span>Ứng viên tự rút: <strong className="text-[#17112B]">{stats.withdrawnApplications}</strong></span>
          </div>

          {/* Thống kê dữ liệu AI & Cải thiện mô hình (M-A2, cột M) */}
          {stats.aiTelemetry && (
            <section className="ui-card space-y-4 p-5">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="flex items-center gap-2.5">
                  <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-[#F4F1FF] text-[#6D4AFF]">
                    <Sparkles className="h-4 w-4" />
                  </span>
                  <div>
                    <h2 className="text-base font-extrabold text-[#17112B]">
                      Thống kê dữ liệu AI &amp; Cải thiện mô hình
                    </h2>
                    <p className="text-xs text-[#6E6887]">
                      Theo dõi vòng lặp phản hồi hành vi, chất lượng trích xuất CV và dữ liệu vector hóa.
                    </p>
                  </div>
                </div>
                <span className="inline-flex items-center gap-1.5 rounded-full border border-[#D7CCFF] bg-[#F4F1FF] px-3 py-1 text-xs font-semibold text-[#5B35F5]">
                  <Cpu className="h-3.5 w-3.5" />
                  Mô hình: {stats.aiTelemetry.modelVersion}
                </span>
              </div>

              <div className="grid gap-4 md:grid-cols-3">
                <div className="rounded-2xl border border-[#EAE6F7] bg-[#FAF9FE] p-4">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-bold uppercase tracking-wider text-[#6E6887]">
                      Phản hồi hành vi
                    </span>
                    <Activity className="h-4 w-4 text-[#6D4AFF]" />
                  </div>
                  <p className="mt-2 text-2xl font-extrabold text-[#17112B]">
                    {stats.aiTelemetry.totalFeedbackEvents}
                  </p>
                  <div className="mt-2.5 flex flex-wrap gap-1.5 text-[11px] font-semibold">
                    <span className="rounded-lg bg-white px-2 py-0.5 text-[#4E4866] ring-1 ring-[#E2DDF4]">
                      Xem: {stats.aiTelemetry.viewFeedbackCount}
                    </span>
                    <span className="rounded-lg bg-white px-2 py-0.5 text-[#5B35F5] ring-1 ring-[#D7CCFF]">
                      Lưu: {stats.aiTelemetry.saveFeedbackCount}
                    </span>
                    <span className="rounded-lg bg-white px-2 py-0.5 text-emerald-700 ring-1 ring-emerald-200">
                      Ứng tuyển: {stats.aiTelemetry.applyFeedbackCount}
                    </span>
                    <span className="rounded-lg bg-white px-2 py-0.5 text-amber-800 ring-1 ring-amber-200">
                      Bỏ qua: {stats.aiTelemetry.skipFeedbackCount}
                    </span>
                  </div>
                </div>

                <div className="rounded-2xl border border-[#EAE6F7] bg-[#FAF9FE] p-4">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-bold uppercase tracking-wider text-[#6E6887]">
                      Tỷ lệ kỹ năng AI trích xuất
                    </span>
                    <Sparkles className="h-4 w-4 text-[#6D4AFF]" />
                  </div>
                  <p className="mt-2 text-2xl font-extrabold text-[#17112B]">
                    {stats.aiTelemetry.extractedSkillRatio}%
                  </p>
                  <div className="mt-2.5 h-2 w-full overflow-hidden rounded-full bg-[#E2DDF4]">
                    <div
                      className="h-full rounded-full bg-gradient-to-r from-[#7B54FF] to-[#5B35F5]"
                      style={{
                        width: `${Math.min(100, Math.max(0, stats.aiTelemetry.extractedSkillRatio))}%`,
                      }}
                    />
                  </div>
                  <p className="mt-2 text-[11px] text-[#6E6887]">
                    AI trích xuất (<strong className="text-[#17112B]">EXTRACTED</strong>):{' '}
                    <strong className="text-[#5B35F5]">{stats.aiTelemetry.extractedSkillsCount}</strong> · Nhập tay (
                    <strong className="text-[#17112B]">MANUAL</strong>):{' '}
                    <strong className="text-[#17112B]">{stats.aiTelemetry.manualSkillsCount}</strong>
                  </p>
                </div>

                <div className="rounded-2xl border border-[#EAE6F7] bg-[#FAF9FE] p-4">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-bold uppercase tracking-wider text-[#6E6887]">
                      Kho vector ngữ nghĩa
                    </span>
                    <Database className="h-4 w-4 text-[#6D4AFF]" />
                  </div>
                  <p className="mt-2 text-2xl font-extrabold text-[#17112B]">
                    {stats.aiTelemetry.profileVectorsCount + stats.aiTelemetry.jobVectorsCount}
                  </p>
                  <p className="mt-2 text-xs text-[#6E6887]">
                    Vector 384 chiều lưu trong <strong className="text-[#17112B]">pgvector</strong>
                  </p>
                  <div className="mt-2 flex flex-wrap gap-1.5 text-[11px] font-semibold">
                    <span className="rounded-lg bg-white px-2 py-0.5 text-[#5B35F5] ring-1 ring-[#D7CCFF]">
                      Hồ sơ: {stats.aiTelemetry.profileVectorsCount}
                    </span>
                    <span className="rounded-lg bg-white px-2 py-0.5 text-emerald-700 ring-1 ring-emerald-200">
                      Tin tuyển dụng: {stats.aiTelemetry.jobVectorsCount}
                    </span>
                  </div>
                </div>
              </div>
            </section>
          )}
        </div>
      ) : null}

      {/* Management Tabs */}
      <div className="inline-flex flex-wrap gap-1 rounded-2xl border border-[#EAE6F7] bg-white p-1.5 shadow-xs">
        <button
          type="button"
          onClick={() => setActiveTab('users')}
          className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-bold transition ${
            activeTab === 'users'
              ? 'bg-[#6D4AFF] text-white shadow-xs'
              : 'text-[#6E6887] hover:text-[#17112B]'
          }`}
        >
          <Users className="h-4 w-4" />
          Quản lý người dùng
        </button>
        <button
          type="button"
          onClick={() => setActiveTab('categories')}
          className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-bold transition ${
            activeTab === 'categories'
              ? 'bg-[#6D4AFF] text-white shadow-xs'
              : 'text-[#6E6887] hover:text-[#17112B]'
          }`}
        >
          <FolderTree className="h-4 w-4" />
          Danh mục Ngành nghề & Kỹ năng
        </button>
      </div>

      {/* Tab 1: Users Management */}
      {activeTab === 'users' && (
        <div className="space-y-4">
          <div className="ui-card flex flex-wrap items-center gap-3 p-4">
            <div className="flex items-center gap-2">
              <span className="text-xs font-semibold text-[#6E6887]">Vai trò:</span>
              <select
                value={roleFilter}
                onChange={(e) => {
                  setRoleFilter(e.target.value as 'ALL' | Role);
                  setUsersPage(0);
                }}
                className="ui-input w-auto px-3 py-1.5 text-sm"
              >
                <option value="ALL">Tất cả vai trò</option>
                <option value="CANDIDATE">Ứng viên</option>
                <option value="EMPLOYER">Nhà tuyển dụng</option>
                <option value="ADMIN">Quản trị viên</option>
              </select>
            </div>

            <div className="flex items-center gap-2">
              <span className="text-xs font-semibold text-[#6E6887]">Trạng thái:</span>
              <select
                value={accountStatusFilter}
                onChange={(e) => {
                  setAccountStatusFilter(e.target.value as 'ALL' | AccountStatus);
                  setUsersPage(0);
                }}
                className="ui-input w-auto px-3 py-1.5 text-sm"
              >
                <option value="ALL">Tất cả trạng thái</option>
                <option value="ACTIVE">Hoạt động</option>
                <option value="UNVERIFIED">Chưa xác thực</option>
                <option value="LOCKED">Đã khóa</option>
              </select>
            </div>
          </div>

          <div className="ui-card overflow-hidden">
            {usersLoading ? (
              <LoadingSpinner label="Đang tải danh sách tài khoản..." />
            ) : !usersData || usersData.items.length === 0 ? (
              <div className="px-6 py-12 text-center text-sm text-[#7F7996]">Không có tài khoản nào khớp bộ lọc.</div>
            ) : (
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-[#EAE6F7] text-sm">
                  <thead className="bg-[#FAF9FE] text-left text-xs font-bold tracking-wide text-[#6E6887] uppercase">
                    <tr>
                      <th className="px-4 py-3.5">ID</th>
                      <th className="px-4 py-3.5">Email</th>
                      <th className="px-4 py-3.5">Vai trò</th>
                      <th className="px-4 py-3.5">Trạng thái</th>
                      <th className="px-4 py-3.5">Đăng nhập gần nhất</th>
                      <th className="px-4 py-3.5">Ngày tạo</th>
                      <th className="px-4 py-3.5 text-right">Thao tác</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[#F2EFFA] bg-white">
                    {usersData.items.map((item) => {
                      const isSelf = currentUser?.accountId === item.accountId;
                      const isLocked = item.status === 'LOCKED';
                      const canToggle = item.status === 'ACTIVE' || item.status === 'LOCKED';
                      return (
                        <tr key={item.accountId} className="hover:bg-[#FAF9FE]">
                          <td className="px-4 py-3.5 font-mono text-xs text-[#7F7996]">#{item.accountId}</td>
                          <td className="px-4 py-3.5 font-bold text-[#17112B]">
                            {item.email}
                            {isSelf && (
                              <span className="ml-2 rounded-full bg-[#F4F1FF] px-2 py-0.5 text-[11px] font-bold text-[#5B35F5]">
                                Bạn
                              </span>
                            )}
                          </td>
                          <td className="px-4 py-3.5 text-[#4E4866]">{ROLE_LABELS[item.role]}</td>
                          <td className="px-4 py-3.5">
                            <StatusBadge
                              label={ACCOUNT_STATUS_META[item.status].label}
                              className={ACCOUNT_STATUS_META[item.status].className}
                            />
                          </td>
                          <td className="px-4 py-3.5 text-xs text-[#6E6887]">{formatDateTime(item.lastLoginAt)}</td>
                          <td className="px-4 py-3.5 text-xs text-[#6E6887]">{formatDateTime(item.createdAt)}</td>
                          <td className="px-4 py-3.5 text-right">
                            {canToggle ? (
                              <button
                                type="button"
                                disabled={isSelf || updatingUserId === item.accountId}
                                title={isSelf ? 'Không thể tự khóa tài khoản đang đăng nhập' : undefined}
                                onClick={() => void handleToggleUserStatus(item)}
                                className={`inline-flex items-center gap-1.5 rounded-xl px-3 py-1.5 text-xs font-bold transition disabled:cursor-not-allowed disabled:opacity-45 ${
                                  isLocked
                                    ? 'bg-emerald-50 text-emerald-700 hover:bg-emerald-100'
                                    : 'bg-rose-50 text-rose-700 hover:bg-rose-100'
                                }`}
                              >
                                {isLocked ? (
                                  <>
                                    <Unlock className="h-3.5 w-3.5" />
                                    Mở khóa
                                  </>
                                ) : (
                                  <>
                                    <Lock className="h-3.5 w-3.5" />
                                    Khóa tài khoản
                                  </>
                                )}
                              </button>
                            ) : (
                              <span className="text-xs text-[#9690AD]">Chờ xác thực email</span>
                            )}
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}

            {usersData && (
              <div className="px-5 pb-5">
                <Pagination
                  page={usersData.page}
                  totalPages={usersData.totalPages}
                  totalItems={usersData.totalItems}
                  onPageChange={(next) => setUsersPage(next)}
                />
              </div>
            )}
          </div>
        </div>
      )}

      {/* Tab 2: Categories CRUD */}
      {activeTab === 'categories' && (
        <div className="space-y-4">
          <div className="ui-card flex flex-wrap items-center justify-between gap-3 p-4">
            <div className="flex flex-wrap items-center gap-4">
              <div className="flex items-center gap-2">
                <span className="text-xs font-semibold text-[#6E6887]">Loại danh mục:</span>
                <select
                  value={categoryTypeFilter}
                  onChange={(e) => {
                    setCategoryTypeFilter(e.target.value as 'ALL' | CategoryType);
                    setCategoriesPage(0);
                  }}
                  className="ui-input w-auto px-3 py-1.5 text-sm"
                >
                  <option value="ALL">Tất cả</option>
                  <option value="SKILL">Kỹ năng (SKILL)</option>
                  <option value="INDUSTRY">Ngành nghề (INDUSTRY)</option>
                </select>
              </div>

              <label className="inline-flex cursor-pointer items-center gap-2 text-sm text-[#4E4866]">
                <input
                  type="checkbox"
                  checked={onlyActiveFilter}
                  onChange={(e) => {
                    setOnlyActiveFilter(e.target.checked);
                    setCategoriesPage(0);
                  }}
                  className="h-4 w-4 rounded border-[#C9B9FF] accent-[#6D4AFF]"
                />
                Chỉ hiện mục đang hoạt động
              </label>
            </div>

            <button
              type="button"
              onClick={openCreateCategoryModal}
              className="ui-btn-primary inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-sm font-bold"
            >
              <Plus className="h-4 w-4" />
              Thêm danh mục
            </button>
          </div>

          <div className="ui-card overflow-hidden">
            {categoriesLoading ? (
              <LoadingSpinner label="Đang tải danh mục..." />
            ) : !categoriesData || categoriesData.items.length === 0 ? (
              <div className="px-6 py-12 text-center text-sm text-[#7F7996]">Không có danh mục nào phù hợp.</div>
            ) : (
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-[#EAE6F7] text-sm">
                  <thead className="bg-[#FAF9FE] text-left text-xs font-bold tracking-wide text-[#6E6887] uppercase">
                    <tr>
                      <th className="px-4 py-3.5">ID</th>
                      <th className="px-4 py-3.5">Loại</th>
                      <th className="px-4 py-3.5">Tên chuẩn</th>
                      <th className="px-4 py-3.5">Aliases (từ đồng nghĩa)</th>
                      <th className="px-4 py-3.5">Trạng thái</th>
                      <th className="px-4 py-3.5 text-right">Thao tác</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[#F2EFFA] bg-white">
                    {categoriesData.items.map((cat) => (
                      <tr key={cat.categoryId} className="hover:bg-[#FAF9FE]">
                        <td className="px-4 py-3.5 font-mono text-xs text-[#7F7996]">#{cat.categoryId}</td>
                        <td className="px-4 py-3.5">
                          <span
                            className={`inline-flex rounded-full border px-2.5 py-0.5 text-xs font-semibold ${
                              cat.type === 'SKILL'
                                ? 'border-[#D7CCFF] bg-[#F4F1FF] text-[#5B35F5]'
                                : 'border-sky-200 bg-sky-50 text-sky-700'
                            }`}
                          >
                            {cat.type === 'SKILL' ? 'Kỹ năng' : 'Ngành nghề'}
                          </span>
                        </td>
                        <td className="px-4 py-3.5 font-bold text-[#17112B]">
                          {cat.name}
                          {cat.parentId != null && (
                            <span className="ml-2 text-xs font-normal text-[#7F7996]">(Cha #{cat.parentId})</span>
                          )}
                        </td>
                        <td className="px-4 py-3.5">
                          {cat.aliases && cat.aliases.length > 0 ? (
                            <div className="flex flex-wrap gap-1.5">
                              {cat.aliases.map((alias) => (
                                <span
                                  key={alias}
                                  className="rounded-lg border border-[#EAE6F7] bg-[#FAF9FE] px-2 py-0.5 text-xs text-[#4E4866]"
                                >
                                  {alias}
                                </span>
                              ))}
                            </div>
                          ) : (
                            <span className="text-xs text-[#9690AD]">Không có</span>
                          )}
                        </td>
                        <td className="px-4 py-3.5">
                          <StatusBadge
                            label={cat.isActive ? 'Hoạt động' : 'Tạm ẩn'}
                            className={
                              cat.isActive
                                ? 'border-emerald-200 bg-emerald-50 text-emerald-700'
                                : 'border-slate-200 bg-slate-100 text-slate-600'
                            }
                          />
                        </td>
                        <td className="px-4 py-3.5 text-right">
                          <div className="inline-flex items-center gap-1.5">
                            <button
                              type="button"
                              onClick={() => openEditCategoryModal(cat)}
                              className="inline-flex items-center gap-1 rounded-xl border border-[#E2DDF4] bg-white px-2.5 py-1.5 text-xs font-semibold text-[#4E4866] hover:border-[#C9B9FF] hover:bg-[#F4F1FF] hover:text-[#5B35F5]"
                            >
                              <Pencil className="h-3.5 w-3.5" />
                              Sửa
                            </button>
                            <button
                              type="button"
                              onClick={() => setDeletingCategory(cat)}
                              className="inline-flex items-center gap-1 rounded-xl border border-rose-200 bg-rose-50 px-2.5 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-100"
                            >
                              <Trash2 className="h-3.5 w-3.5" />
                              Xóa
                            </button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}

            {categoriesData && (
              <div className="px-5 pb-5">
                <Pagination
                  page={categoriesData.page}
                  totalPages={categoriesData.totalPages}
                  totalItems={categoriesData.totalItems}
                  onPageChange={(next) => setCategoriesPage(next)}
                />
              </div>
            )}
          </div>
        </div>
      )}

      {/* Create / Edit Category Modal */}
      <Modal
        open={categoryModalOpen}
        title={categoryForm.id != null ? `Cập nhật danh mục #${categoryForm.id}` : 'Thêm danh mục mới'}
        onClose={() => !savingCategory && setCategoryModalOpen(false)}
        maxWidth="max-w-lg"
      >
        <form onSubmit={(e) => void handleSaveCategory(e)} className="space-y-4">
          <div>
            <label className="mb-1 block text-sm font-semibold text-[#3C3554]">
              Loại danh mục <span className="text-rose-600">*</span>
            </label>
            <select
              value={categoryForm.type}
              onChange={(e) => setCategoryForm((prev) => ({ ...prev, type: e.target.value as CategoryType }))}
              className="ui-input px-3 py-2 text-sm"
            >
              <option value="SKILL">Kỹ năng (SKILL)</option>
              <option value="INDUSTRY">Ngành nghề (INDUSTRY)</option>
            </select>
          </div>

          <div>
            <label className="mb-1 block text-sm font-semibold text-[#3C3554]">
              Tên chuẩn hóa <span className="text-rose-600">*</span>
            </label>
            <input
              type="text"
              required
              value={categoryForm.name}
              onChange={(e) => setCategoryForm((prev) => ({ ...prev, name: e.target.value }))}
              placeholder="Ví dụ: React, Spring Boot, Công nghệ thông tin..."
              className="ui-input px-3.5 py-2 text-sm"
            />
          </div>

          <div>
            <label className="mb-1 block text-sm font-semibold text-[#3C3554]">
              Aliases / Từ đồng nghĩa (cách nhau bằng dấu phẩy)
            </label>
            <input
              type="text"
              value={categoryForm.aliasesText}
              onChange={(e) => setCategoryForm((prev) => ({ ...prev, aliasesText: e.target.value }))}
              placeholder="Ví dụ: ReactJS, React.js"
              className="ui-input px-3.5 py-2 text-sm"
            />
            <p className="mt-1 text-xs text-[#7F7996]">
              Dịch vụ AI và chuẩn hóa từ điển sẽ dùng các aliases này để khớp kỹ năng từ CV/JD.
            </p>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-sm font-semibold text-[#3C3554]">ID danh mục cha (tuỳ chọn)</label>
              <input
                type="text"
                value={categoryForm.parentId}
                onChange={(e) => setCategoryForm((prev) => ({ ...prev, parentId: e.target.value }))}
                placeholder="Để trống nếu là cấp gốc"
                className="ui-input px-3.5 py-2 text-sm"
              />
            </div>

            <div className="flex items-end pb-2">
              <label className="inline-flex cursor-pointer items-center gap-2 text-sm font-semibold text-[#3C3554]">
                <input
                  type="checkbox"
                  checked={categoryForm.isActive}
                  onChange={(e) => setCategoryForm((prev) => ({ ...prev, isActive: e.target.checked }))}
                  className="h-4 w-4 rounded border-[#C9B9FF] accent-[#6D4AFF]"
                />
                Đang hoạt động
              </label>
            </div>
          </div>

          <div className="flex justify-end gap-2.5 border-t border-[#EAE6F7] pt-4">
            <button
              type="button"
              disabled={savingCategory}
              onClick={() => setCategoryModalOpen(false)}
              className="rounded-xl border border-[#E2DDF4] bg-white px-4 py-2 text-sm font-semibold text-[#4E4866] hover:bg-[#F4F1FF]"
            >
              Hủy
            </button>
            <button
              type="submit"
              disabled={savingCategory}
              className="ui-btn-primary rounded-xl px-4 py-2 text-sm font-bold disabled:opacity-50"
            >
              {savingCategory ? 'Đang lưu...' : categoryForm.id != null ? 'Lưu thay đổi' : 'Tạo danh mục'}
            </button>
          </div>
        </form>
      </Modal>

      {/* Delete Category Confirmation Modal */}
      <Modal
        open={deletingCategory != null}
        title="Xác nhận xóa danh mục"
        onClose={() => !savingCategory && setDeletingCategory(null)}
        maxWidth="max-w-md"
      >
        {deletingCategory && (
          <div className="space-y-4">
            <p className="text-sm text-[#4E4866]">
              Bạn có chắc chắn muốn xóa danh mục <strong className="text-[#17112B]">{deletingCategory.name}</strong> (ID #{deletingCategory.categoryId})?
            </p>
            <p className="rounded-2xl border border-amber-200 bg-amber-50 p-3 text-xs text-amber-800">
              Lưu ý: Nếu danh mục đang được tham chiếu bởi tin tuyển dụng hoặc kỹ năng ứng viên, hệ thống sẽ từ chối xóa; bạn có thể chuyển sang trạng thái <strong>Tạm ẩn</strong> thay thế.
            </p>
            <div className="flex justify-end gap-2.5">
              <button
                type="button"
                disabled={savingCategory}
                onClick={() => setDeletingCategory(null)}
                className="rounded-xl border border-[#E2DDF4] bg-white px-4 py-2 text-sm font-semibold text-[#4E4866] hover:bg-[#F4F1FF]"
              >
                Hủy
              </button>
              <button
                type="button"
                disabled={savingCategory}
                onClick={() => void handleDeleteCategory()}
                className="rounded-xl bg-rose-600 px-4 py-2 text-sm font-bold text-white hover:bg-rose-700 disabled:opacity-50"
              >
                {savingCategory ? 'Đang xóa...' : 'Xác nhận xóa'}
              </button>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}
