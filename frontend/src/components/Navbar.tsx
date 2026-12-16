import { useCallback, useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import type { LucideIcon } from 'lucide-react';
import {
  BarChart3,
  Bell,
  Briefcase,
  Building2,
  ClipboardList,
  FileText,
  KeyRound,
  LogOut,
  Menu,
  PlusCircle,
  Search,
  ShieldCheck,
  Sparkles,
  UserCircle2,
  X,
} from 'lucide-react';
import { ROLE_LABELS } from '../lib/format';
import { apiClient } from '../lib/apiClient';
import { useAuth } from '../contexts/authContext';
import type { NotificationPageResponse } from '../types/api';

interface NavItem {
  to: string;
  label: string;
  icon: LucideIcon;
}

function getNavItems(role?: string): NavItem[] {
  if (!role) {
    return [{ to: '/', label: 'Khám phá việc làm', icon: Briefcase }];
  }
  if (role === 'CANDIDATE') {
    return [
      { to: '/', label: 'Việc làm & Gợi ý AI', icon: Sparkles },
      { to: '/candidate/cvs', label: 'Quản lý CV', icon: FileText },
      { to: '/candidate/profile', label: 'Hồ sơ cá nhân', icon: UserCircle2 },
      { to: '/candidate/applications', label: 'Hồ sơ đã nộp', icon: ClipboardList },
      { to: '/notifications', label: 'Thông báo', icon: Bell },
    ];
  }
  if (role === 'EMPLOYER') {
    return [
      { to: '/employer/jobs', label: 'Tin & Ứng viên', icon: Briefcase },
      { to: '/employer/jobs/new', label: 'Đăng tin & Công ty', icon: PlusCircle },
      { to: '/', label: 'Xem bảng tin công khai', icon: Building2 },
      { to: '/notifications', label: 'Thông báo', icon: Bell },
    ];
  }
  return [
    { to: '/admin/dashboard', label: 'Thống kê & Quản trị', icon: BarChart3 },
    { to: '/admin/jobs', label: 'Duyệt tin tuyển dụng', icon: ShieldCheck },
    { to: '/', label: 'Bảng tin công khai', icon: Briefcase },
    { to: '/notifications', label: 'Thông báo', icon: Bell },
  ];
}

export function Sidebar({
  onNavigate,
  onClose,
}: {
  onNavigate?: () => void;
  onClose?: () => void;
}) {
  const { user } = useAuth();
  const navItems = getNavItems(user?.role);

  return (
    <div className="flex h-full flex-col justify-between p-4 text-white">
      <div>
        {/* Brand */}
        <div className="flex items-center justify-between px-2 pb-6 pt-1">
          <Link to="/" onClick={onNavigate} className="flex items-center gap-3">
            <span className="flex h-10 w-10 items-center justify-center rounded-2xl bg-gradient-to-br from-[#8866FF] to-[#5B35F5] text-white shadow-lg shadow-[#6D4AFF]/40">
              <Sparkles className="h-5 w-5" />
            </span>
            <div className="leading-tight">
              <span className="block text-base font-extrabold tracking-tight text-white">
                TuyểnDụng<span className="text-[#B7A1FF]">AI</span>
              </span>
              <span className="block text-[11px] font-medium text-white/50">
                CV &amp; Job Matching
              </span>
            </div>
          </Link>
          {onClose && (
            <button
              type="button"
              onClick={onClose}
              aria-label="Đóng thanh điều hướng"
              className="rounded-xl p-1.5 text-white/70 hover:bg-white/10 hover:text-white lg:hidden"
            >
              <X className="h-5 w-5" />
            </button>
          )}
        </div>

        {/* Navigation Section */}
        <div className="px-2 pb-2 text-[11px] font-semibold uppercase tracking-wider text-white/40">
          Điều hướng
        </div>
        <nav className="space-y-1.5">
          {navItems.map((item) => {
            const Icon = item.icon;
            return (
              <NavLink
                key={item.to}
                to={item.to}
                end={item.to === '/'}
                onClick={onNavigate}
                className={({ isActive }) =>
                  `group flex items-center gap-3 rounded-xl px-3.5 py-2.5 text-sm font-medium transition ${
                    isActive
                      ? 'bg-gradient-to-r from-[#7B54FF] to-[#5E3AF2] text-white shadow-md shadow-[#6D4AFF]/35'
                      : 'text-white/70 hover:bg-white/8 hover:text-white'
                  }`
                }
              >
                <Icon className="h-[18px] w-[18px] shrink-0 opacity-90" />
                <span className="truncate">{item.label}</span>
              </NavLink>
            );
          })}
        </nav>
      </div>

      {/* Bottom Promo / Quick Action Card (inspired by Cvoxi sidebar card) */}
      <div className="relative overflow-hidden rounded-2xl border border-white/12 bg-gradient-to-br from-[#2B1B5E] via-[#3A2480] to-[#5633C7] p-4 shadow-lg">
        <div className="pointer-events-none absolute -right-6 -top-6 h-24 w-24 rounded-full bg-[#9B7BFF]/30 blur-2xl" />
        <div className="relative">
          <div className="mb-2 inline-flex h-8 w-8 items-center justify-center rounded-xl bg-white/15 text-[#D8CAFF]">
            <Sparkles className="h-4 w-4" />
          </div>

          {!user ? (
            <>
              <p className="text-sm font-bold text-white">Gợi ý việc làm bằng AI</p>
              <p className="mt-1 text-xs leading-relaxed text-white/75">
                Tải CV PDF lên để AI phân tích kỹ năng và xếp hạng việc làm phù hợp nhất.
              </p>
              <Link
                to="/register"
                onClick={onNavigate}
                className="mt-3 flex w-full items-center justify-center rounded-xl bg-white px-3 py-2 text-xs font-bold text-[#4A28CC] shadow-sm hover:bg-[#F4F1FF]"
              >
                Bắt đầu miễn phí
              </Link>
            </>
          ) : user.role === 'CANDIDATE' ? (
            <>
              <p className="text-sm font-bold text-white">Tối ưu gợi ý từ CV</p>
              <p className="mt-1 text-xs leading-relaxed text-white/75">
                Cập nhật CV chính và xác nhận kỹ năng để tăng độ chính xác khi ghép việc làm.
              </p>
              <Link
                to="/candidate/cvs"
                onClick={onNavigate}
                className="mt-3 flex w-full items-center justify-center rounded-xl bg-white/15 px-3 py-2 text-xs font-semibold text-white ring-1 ring-white/20 hover:bg-white/25"
              >
                Quản lý CV ngay
              </Link>
            </>
          ) : user.role === 'EMPLOYER' ? (
            <>
              <p className="text-sm font-bold text-white">Tìm ứng viên phù hợp</p>
              <p className="mt-1 text-xs leading-relaxed text-white/75">
                Đăng tin tuyển dụng mới và nhận danh sách ứng viên gợi ý theo điểm khớp AI.
              </p>
              <Link
                to="/employer/jobs/new"
                onClick={onNavigate}
                className="mt-3 flex w-full items-center justify-center rounded-xl bg-white/15 px-3 py-2 text-xs font-semibold text-white ring-1 ring-white/20 hover:bg-white/25"
              >
                + Đăng tin mới
              </Link>
            </>
          ) : (
            <>
              <p className="text-sm font-bold text-white">Kiểm duyệt hệ thống</p>
              <p className="mt-1 text-xs leading-relaxed text-white/75">
                Theo dõi số liệu tuyển dụng và phê duyệt tin đăng đang chờ xử lý.
              </p>
              <Link
                to="/admin/jobs"
                onClick={onNavigate}
                className="mt-3 flex w-full items-center justify-center rounded-xl bg-white/15 px-3 py-2 text-xs font-semibold text-white ring-1 ring-white/20 hover:bg-white/25"
              >
                Mở hàng chờ duyệt
              </Link>
            </>
          )}
        </div>
      </div>
    </div>
  );
}

export function Topbar({ onOpenMobileMenu }: { onOpenMobileMenu: () => void }) {
  const { user, logout, openChangePassword } = useAuth();
  const navigate = useNavigate();
  const [unreadCount, setUnreadCount] = useState(0);
  const [quickQuery, setQuickQuery] = useState('');

  const loadUnreadCount = useCallback(async () => {
    if (!user) {
      setUnreadCount(0);
      return;
    }
    try {
      const res = await apiClient.get<NotificationPageResponse>('/api/v1/notifications?page=0&size=1');
      setUnreadCount(res.unreadCount ?? 0);
    } catch {
      // keep existing count on transient error
    }
  }, [user]);

  useEffect(() => {
    void loadUnreadCount();
    if (!user) return undefined;

    const timer = window.setInterval(() => {
      void loadUnreadCount();
    }, 30000);
    const onUpdated = () => {
      void loadUnreadCount();
    };
    window.addEventListener('notifications:updated', onUpdated);
    return () => {
      window.clearInterval(timer);
      window.removeEventListener('notifications:updated', onUpdated);
    };
  }, [user, loadUnreadCount]);

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  const handleQuickSearch = (event: FormEvent) => {
    event.preventDefault();
    const trimmed = quickQuery.trim();
    navigate(trimmed ? `/?q=${encodeURIComponent(trimmed)}` : '/');
  };

  const workspaceLabel = !user
    ? 'Khám phá việc làm'
    : user.role === 'CANDIDATE'
      ? 'Không gian Ứng viên'
      : user.role === 'EMPLOYER'
        ? 'Không gian Tuyển dụng'
        : 'Quản trị hệ thống';

  const avatarInitial = user?.email ? user.email.charAt(0).toUpperCase() : 'U';

  return (
    <header className="sticky top-0 z-30 border-b border-[#EAE6F7] bg-white/85 backdrop-blur-md">
      <div className="mx-auto flex h-16 max-w-[1360px] items-center justify-between gap-3 px-4 sm:px-6 lg:px-8">
        {/* Left: Mobile menu + Workspace pill */}
        <div className="flex items-center gap-3">
          <button
            type="button"
            onClick={onOpenMobileMenu}
            aria-label="Mở menu"
            className="flex h-10 w-10 items-center justify-center rounded-xl border border-[#E2DDF4] bg-white text-[#4E4866] hover:bg-[#F4F1FF] hover:text-[#6D4AFF] lg:hidden"
          >
            <Menu className="h-5 w-5" />
          </button>

          <div className="hidden items-center gap-2 rounded-xl border border-[#EAE6F7] bg-[#F8F7FC] px-3 py-1.5 sm:flex">
            <span className="h-2 w-2 rounded-full bg-[#6D4AFF]" />
            <span className="text-xs font-semibold text-[#4E4866]">{workspaceLabel}</span>
          </div>
        </div>

        {/* Center: Quick search bar */}
        <form onSubmit={handleQuickSearch} className="hidden max-w-md flex-1 md:block">
          <div className="relative">
            <Search className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-[#8F89A6]" />
            <input
              type="search"
              value={quickQuery}
              onChange={(e) => setQuickQuery(e.target.value)}
              placeholder="Tìm nhanh việc làm, kỹ năng, vị trí..."
              className="w-full rounded-full border border-[#E6E1F5] bg-[#F8F7FC] py-2 pl-10 pr-4 text-sm text-[#17112B] placeholder:text-[#9690AD] focus:border-[#6D4AFF] focus:bg-white focus:outline-none focus:ring-2 focus:ring-[#6D4AFF]/15"
            />
          </div>
        </form>

        {/* Right: Actions / Account */}
        <div className="flex items-center gap-2.5">
          {!user ? (
            <>
              <Link
                to="/login"
                className="rounded-xl border border-[#E2DDF4] bg-white px-4 py-2 text-sm font-semibold text-[#3C3554] hover:border-[#C9B9FF] hover:bg-[#F4F1FF] hover:text-[#5B35F5]"
              >
                Đăng nhập
              </Link>
              <Link
                to="/register"
                className="ui-btn-primary rounded-xl px-4 py-2 text-sm font-semibold"
              >
                Đăng ký
              </Link>
            </>
          ) : (
            <>
              <Link
                to="/notifications"
                className="relative flex h-10 w-10 items-center justify-center rounded-xl border border-[#EAE6F7] bg-white text-[#4E4866] hover:border-[#D7CCFF] hover:bg-[#F4F1FF] hover:text-[#6D4AFF]"
                aria-label="Thông báo"
                title="Thông báo"
              >
                <Bell className="h-[18px] w-[18px]" />
                {unreadCount > 0 && (
                  <span className="absolute -right-1 -top-1 flex h-5 min-w-5 items-center justify-center rounded-full bg-rose-500 px-1 text-[10px] font-bold text-white ring-2 ring-white">
                    {unreadCount > 99 ? '99+' : unreadCount}
                  </span>
                )}
              </Link>

              <div className="flex items-center gap-2.5 rounded-2xl border border-[#EAE6F7] bg-[#F8F7FC] py-1 pl-1.5 pr-2">
                <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-xl bg-gradient-to-br from-[#7B54FF] to-[#5B35F5] text-xs font-bold text-white shadow-xs">
                  {avatarInitial}
                </div>
                <div className="hidden text-left sm:block">
                  <div className="max-w-40 truncate text-xs font-semibold text-[#17112B]">
                    {user.email}
                  </div>
                  <div className="text-[11px] font-medium text-[#6D4AFF]">
                    {ROLE_LABELS[user.role]}
                  </div>
                </div>
                <div className="flex items-center gap-0.5 border-l border-[#E6E1F5] pl-1.5">
                  <button
                    type="button"
                    onClick={openChangePassword}
                    title="Đổi mật khẩu"
                    aria-label="Đổi mật khẩu"
                    className="rounded-lg p-1.5 text-[#6D6785] hover:bg-white hover:text-[#6D4AFF]"
                  >
                    <KeyRound className="h-4 w-4" />
                  </button>
                  <button
                    type="button"
                    onClick={handleLogout}
                    title="Đăng xuất"
                    aria-label="Đăng xuất"
                    className="rounded-lg p-1.5 text-[#6D6785] hover:bg-white hover:text-rose-600"
                  >
                    <LogOut className="h-4 w-4" />
                  </button>
                </div>
              </div>
            </>
          )}
        </div>
      </div>
    </header>
  );
}

export function Navbar() {
  return <Topbar onOpenMobileMenu={() => {}} />;
}
