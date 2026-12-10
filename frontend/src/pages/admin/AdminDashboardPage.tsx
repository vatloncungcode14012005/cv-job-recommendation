import { useCallback, useEffect, useState } from 'react';
import {
  Briefcase,
  FileText,
  FolderTree,
  Lock,
  Pencil,
  Plus,
  Send,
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
import { LoadingSpinner, Modal, Pagination, StatusBadge } from '../../components/UiPrimitives';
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
      <div>
        <h1 className="text-2xl font-bold text-slate-900">M-A2 · Thống kê & Quản trị hệ thống</h1>
        <p className="mt-1 text-sm text-slate-600">
          Theo dõi số liệu vận hành toàn hệ thống, quản lý tài khoản và từ điển Ngành nghề / Kỹ năng chuẩn hóa.
        </p>
      </div>

      {/* 4 Overview Stat Cards */}
      {statsLoading ? (
        <LoadingSpinner label="Đang tải thống kê tổng quan..." />
      ) : stats ? (
        <div className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold tracking-wide text-slate-500 uppercase">Tin tuyển dụng</span>
                <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-indigo-50 text-indigo-600">
                  <Briefcase className="h-5 w-5" />
                </span>
              </div>
              <p className="mt-3 text-3xl font-bold text-slate-900">{stats.totalJobs}</p>
              <p className="mt-1 text-xs text-slate-600">
                Chờ duyệt: <strong className="text-amber-700">{stats.pendingJobs}</strong> · Đã duyệt:{' '}
                <strong className="text-emerald-700">{stats.approvedJobs}</strong>
              </p>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold tracking-wide text-slate-500 uppercase">Ứng viên</span>
                <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-emerald-50 text-emerald-600">
                  <Users className="h-5 w-5" />
                </span>
              </div>
              <p className="mt-3 text-3xl font-bold text-slate-900">{stats.totalCandidates}</p>
              <p className="mt-1 text-xs text-slate-600">
                Hoạt động: <strong className="text-emerald-700">{stats.activeCandidates}</strong> · Đã khóa:{' '}
                <strong className="text-rose-700">{stats.lockedCandidates}</strong>
              </p>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold tracking-wide text-slate-500 uppercase">Hồ sơ ứng tuyển</span>
                <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-sky-50 text-sky-600">
                  <Send className="h-5 w-5" />
                </span>
              </div>
              <p className="mt-3 text-3xl font-bold text-slate-900">{stats.totalApplications}</p>
              <p className="mt-1 text-xs text-slate-600">
                Phỏng vấn: <strong className="text-amber-700">{stats.interviewApplications}</strong> · Đã nhận:{' '}
                <strong className="text-emerald-700">{stats.hiredApplications}</strong>
              </p>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold tracking-wide text-slate-500 uppercase">CV đã tải lên</span>
                <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-amber-50 text-amber-600">
                  <FileText className="h-5 w-5" />
                </span>
              </div>
              <p className="mt-3 text-3xl font-bold text-slate-900">{stats.totalCvs}</p>
              <p className="mt-1 text-xs text-slate-600">
                Ứng viên chưa xác thực: <strong>{stats.unverifiedCandidates}</strong>
              </p>
            </div>
          </div>

          <div className="flex flex-wrap gap-x-6 gap-y-1 rounded-xl border border-slate-200 bg-white px-4 py-2.5 text-xs text-slate-600">
            <span>Tin nháp: <strong>{stats.draftJobs}</strong></span>
            <span>Tin bị từ chối: <strong>{stats.rejectedJobs}</strong></span>
            <span>Tin đã đóng: <strong>{stats.closedJobs}</strong></span>
            <span>Ứng tuyển mới: <strong>{stats.submittedApplications}</strong></span>
            <span>Đã xem: <strong>{stats.viewedApplications}</strong></span>
            <span>Từ chối ứng viên: <strong>{stats.rejectedApplications}</strong></span>
            <span>Ứng viên tự rút: <strong>{stats.withdrawnApplications}</strong></span>
          </div>
        </div>
      ) : null}

      {/* Management Tabs */}
      <div className="flex flex-wrap gap-2 border-b border-slate-200">
        <button
          type="button"
          onClick={() => setActiveTab('users')}
          className={`inline-flex items-center gap-2 border-b-2 px-4 py-2.5 text-sm font-semibold transition ${
            activeTab === 'users'
              ? 'border-indigo-600 text-indigo-700'
              : 'border-transparent text-slate-600 hover:text-slate-900'
          }`}
        >
          <Users className="h-4 w-4" />
          Quản lý người dùng
        </button>
        <button
          type="button"
          onClick={() => setActiveTab('categories')}
          className={`inline-flex items-center gap-2 border-b-2 px-4 py-2.5 text-sm font-semibold transition ${
            activeTab === 'categories'
              ? 'border-indigo-600 text-indigo-700'
              : 'border-transparent text-slate-600 hover:text-slate-900'
          }`}
        >
          <FolderTree className="h-4 w-4" />
          Danh mục Ngành nghề & Kỹ năng
        </button>
      </div>

      {/* Tab 1: Users Management */}
      {activeTab === 'users' && (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-xs">
            <div className="flex items-center gap-2">
              <span className="text-xs font-medium text-slate-600">Vai trò:</span>
              <select
                value={roleFilter}
                onChange={(e) => {
                  setRoleFilter(e.target.value as 'ALL' | Role);
                  setUsersPage(0);
                }}
                className="rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-sm text-slate-800 focus:border-indigo-500 focus:outline-none"
              >
                <option value="ALL">Tất cả vai trò</option>
                <option value="CANDIDATE">Ứng viên</option>
                <option value="EMPLOYER">Nhà tuyển dụng</option>
                <option value="ADMIN">Quản trị viên</option>
              </select>
            </div>

            <div className="flex items-center gap-2">
              <span className="text-xs font-medium text-slate-600">Trạng thái:</span>
              <select
                value={accountStatusFilter}
                onChange={(e) => {
                  setAccountStatusFilter(e.target.value as 'ALL' | AccountStatus);
                  setUsersPage(0);
                }}
                className="rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-sm text-slate-800 focus:border-indigo-500 focus:outline-none"
              >
                <option value="ALL">Tất cả trạng thái</option>
                <option value="ACTIVE">Hoạt động</option>
                <option value="UNVERIFIED">Chưa xác thực</option>
                <option value="LOCKED">Đã khóa</option>
              </select>
            </div>
          </div>

          <div className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-xs">
            {usersLoading ? (
              <LoadingSpinner label="Đang tải danh sách tài khoản..." />
            ) : !usersData || usersData.items.length === 0 ? (
              <div className="px-6 py-10 text-center text-sm text-slate-500">Không có tài khoản nào khớp bộ lọc.</div>
            ) : (
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-slate-200 text-sm">
                  <thead className="bg-slate-50 text-left text-xs font-semibold tracking-wide text-slate-600 uppercase">
                    <tr>
                      <th className="px-4 py-3">ID</th>
                      <th className="px-4 py-3">Email</th>
                      <th className="px-4 py-3">Vai trò</th>
                      <th className="px-4 py-3">Trạng thái</th>
                      <th className="px-4 py-3">Đăng nhập gần nhất</th>
                      <th className="px-4 py-3">Ngày tạo</th>
                      <th className="px-4 py-3 text-right">Thao tác</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100 bg-white">
                    {usersData.items.map((item) => {
                      const isSelf = currentUser?.accountId === item.accountId;
                      const isLocked = item.status === 'LOCKED';
                      const canToggle = item.status === 'ACTIVE' || item.status === 'LOCKED';
                      return (
                        <tr key={item.accountId} className="hover:bg-slate-50/70">
                          <td className="px-4 py-3 font-mono text-xs text-slate-500">#{item.accountId}</td>
                          <td className="px-4 py-3 font-medium text-slate-900">
                            {item.email}
                            {isSelf && (
                              <span className="ml-2 rounded-full bg-indigo-50 px-2 py-0.5 text-[11px] font-semibold text-indigo-700">
                                Bạn
                              </span>
                            )}
                          </td>
                          <td className="px-4 py-3 text-slate-700">{ROLE_LABELS[item.role]}</td>
                          <td className="px-4 py-3">
                            <StatusBadge
                              label={ACCOUNT_STATUS_META[item.status].label}
                              className={ACCOUNT_STATUS_META[item.status].className}
                            />
                          </td>
                          <td className="px-4 py-3 text-xs text-slate-600">{formatDateTime(item.lastLoginAt)}</td>
                          <td className="px-4 py-3 text-xs text-slate-600">{formatDateTime(item.createdAt)}</td>
                          <td className="px-4 py-3 text-right">
                            {canToggle ? (
                              <button
                                type="button"
                                disabled={isSelf || updatingUserId === item.accountId}
                                title={isSelf ? 'Không thể tự khóa tài khoản đang đăng nhập' : undefined}
                                onClick={() => void handleToggleUserStatus(item)}
                                className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-semibold transition disabled:cursor-not-allowed disabled:opacity-45 ${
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
                              <span className="text-xs text-slate-400">Chờ xác thực email</span>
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
              <div className="px-4 pb-4">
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
          <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-xs">
            <div className="flex flex-wrap items-center gap-4">
              <div className="flex items-center gap-2">
                <span className="text-xs font-medium text-slate-600">Loại danh mục:</span>
                <select
                  value={categoryTypeFilter}
                  onChange={(e) => {
                    setCategoryTypeFilter(e.target.value as 'ALL' | CategoryType);
                    setCategoriesPage(0);
                  }}
                  className="rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-sm text-slate-800 focus:border-indigo-500 focus:outline-none"
                >
                  <option value="ALL">Tất cả</option>
                  <option value="SKILL">Kỹ năng (SKILL)</option>
                  <option value="INDUSTRY">Ngành nghề (INDUSTRY)</option>
                </select>
              </div>

              <label className="inline-flex cursor-pointer items-center gap-2 text-sm text-slate-700">
                <input
                  type="checkbox"
                  checked={onlyActiveFilter}
                  onChange={(e) => {
                    setOnlyActiveFilter(e.target.checked);
                    setCategoriesPage(0);
                  }}
                  className="h-4 w-4 rounded border-slate-300 text-indigo-600 focus:ring-indigo-500"
                />
                Chỉ hiện mục đang hoạt động
              </label>
            </div>

            <button
              type="button"
              onClick={openCreateCategoryModal}
              className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700"
            >
              <Plus className="h-4 w-4" />
              Thêm danh mục
            </button>
          </div>

          <div className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-xs">
            {categoriesLoading ? (
              <LoadingSpinner label="Đang tải danh mục..." />
            ) : !categoriesData || categoriesData.items.length === 0 ? (
              <div className="px-6 py-10 text-center text-sm text-slate-500">Không có danh mục nào phù hợp.</div>
            ) : (
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-slate-200 text-sm">
                  <thead className="bg-slate-50 text-left text-xs font-semibold tracking-wide text-slate-600 uppercase">
                    <tr>
                      <th className="px-4 py-3">ID</th>
                      <th className="px-4 py-3">Loại</th>
                      <th className="px-4 py-3">Tên chuẩn</th>
                      <th className="px-4 py-3">Aliases (từ đồng nghĩa)</th>
                      <th className="px-4 py-3">Trạng thái</th>
                      <th className="px-4 py-3 text-right">Thao tác</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100 bg-white">
                    {categoriesData.items.map((cat) => (
                      <tr key={cat.categoryId} className="hover:bg-slate-50/70">
                        <td className="px-4 py-3 font-mono text-xs text-slate-500">#{cat.categoryId}</td>
                        <td className="px-4 py-3">
                          <span
                            className={`inline-flex rounded-full border px-2.5 py-0.5 text-xs font-medium ${
                              cat.type === 'SKILL'
                                ? 'border-indigo-200 bg-indigo-50 text-indigo-700'
                                : 'border-sky-200 bg-sky-50 text-sky-700'
                            }`}
                          >
                            {cat.type === 'SKILL' ? 'Kỹ năng' : 'Ngành nghề'}
                          </span>
                        </td>
                        <td className="px-4 py-3 font-semibold text-slate-900">
                          {cat.name}
                          {cat.parentId != null && (
                            <span className="ml-2 text-xs font-normal text-slate-500">(Cha #{cat.parentId})</span>
                          )}
                        </td>
                        <td className="px-4 py-3">
                          {cat.aliases && cat.aliases.length > 0 ? (
                            <div className="flex flex-wrap gap-1.5">
                              {cat.aliases.map((alias) => (
                                <span
                                  key={alias}
                                  className="rounded-md border border-slate-200 bg-slate-50 px-2 py-0.5 text-xs text-slate-700"
                                >
                                  {alias}
                                </span>
                              ))}
                            </div>
                          ) : (
                            <span className="text-xs text-slate-400">Không có</span>
                          )}
                        </td>
                        <td className="px-4 py-3">
                          <StatusBadge
                            label={cat.isActive ? 'Hoạt động' : 'Tạm ẩn'}
                            className={
                              cat.isActive
                                ? 'border-emerald-200 bg-emerald-50 text-emerald-700'
                                : 'border-slate-200 bg-slate-100 text-slate-600'
                            }
                          />
                        </td>
                        <td className="px-4 py-3 text-right">
                          <div className="inline-flex items-center gap-1.5">
                            <button
                              type="button"
                              onClick={() => openEditCategoryModal(cat)}
                              className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
                            >
                              <Pencil className="h-3.5 w-3.5" />
                              Sửa
                            </button>
                            <button
                              type="button"
                              onClick={() => setDeletingCategory(cat)}
                              className="inline-flex items-center gap-1 rounded-lg border border-rose-200 bg-rose-50 px-2.5 py-1.5 text-xs font-medium text-rose-700 hover:bg-rose-100"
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
              <div className="px-4 pb-4">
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
            <label className="block text-sm font-medium text-slate-700">
              Loại danh mục <span className="text-rose-600">*</span>
            </label>
            <select
              value={categoryForm.type}
              onChange={(e) => setCategoryForm((prev) => ({ ...prev, type: e.target.value as CategoryType }))}
              className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none"
            >
              <option value="SKILL">Kỹ năng (SKILL)</option>
              <option value="INDUSTRY">Ngành nghề (INDUSTRY)</option>
            </select>
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">
              Tên chuẩn hóa <span className="text-rose-600">*</span>
            </label>
            <input
              type="text"
              required
              value={categoryForm.name}
              onChange={(e) => setCategoryForm((prev) => ({ ...prev, name: e.target.value }))}
              placeholder="Ví dụ: React, Spring Boot, Công nghệ thông tin..."
              className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-sm font-medium text-slate-700">
              Aliases / Từ đồng nghĩa (cách nhau bằng dấu phẩy)
            </label>
            <input
              type="text"
              value={categoryForm.aliasesText}
              onChange={(e) => setCategoryForm((prev) => ({ ...prev, aliasesText: e.target.value }))}
              placeholder="Ví dụ: ReactJS, React.js"
              className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none"
            />
            <p className="mt-1 text-xs text-slate-500">
              Dịch vụ AI và chuẩn hóa từ điển sẽ dùng các aliases này để khớp kỹ năng từ CV/JD.
            </p>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="block text-sm font-medium text-slate-700">ID danh mục cha (tuỳ chọn)</label>
              <input
                type="text"
                value={categoryForm.parentId}
                onChange={(e) => setCategoryForm((prev) => ({ ...prev, parentId: e.target.value }))}
                placeholder="Để trống nếu là cấp gốc"
                className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none"
              />
            </div>

            <div className="flex items-end pb-2">
              <label className="inline-flex cursor-pointer items-center gap-2 text-sm font-medium text-slate-700">
                <input
                  type="checkbox"
                  checked={categoryForm.isActive}
                  onChange={(e) => setCategoryForm((prev) => ({ ...prev, isActive: e.target.checked }))}
                  className="h-4 w-4 rounded border-slate-300 text-indigo-600 focus:ring-indigo-500"
                />
                Đang hoạt động
              </label>
            </div>
          </div>

          <div className="flex justify-end gap-2 border-t border-slate-200 pt-4">
            <button
              type="button"
              disabled={savingCategory}
              onClick={() => setCategoryModalOpen(false)}
              className="rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Hủy
            </button>
            <button
              type="submit"
              disabled={savingCategory}
              className="rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50"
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
            <p className="text-sm text-slate-700">
              Bạn có chắc chắn muốn xóa danh mục <strong>{deletingCategory.name}</strong> (ID #{deletingCategory.categoryId})?
            </p>
            <p className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs text-amber-800">
              Lưu ý: Nếu danh mục đang được tham chiếu bởi tin tuyển dụng hoặc kỹ năng ứng viên, hệ thống sẽ từ chối xóa; bạn có thể chuyển sang trạng thái <strong>Tạm ẩn</strong> thay thế.
            </p>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                disabled={savingCategory}
                onClick={() => setDeletingCategory(null)}
                className="rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
              >
                Hủy
              </button>
              <button
                type="button"
                disabled={savingCategory}
                onClick={() => void handleDeleteCategory()}
                className="rounded-xl bg-rose-600 px-4 py-2 text-sm font-semibold text-white hover:bg-rose-700 disabled:opacity-50"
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
