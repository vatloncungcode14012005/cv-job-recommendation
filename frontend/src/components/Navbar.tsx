import { useCallback, useEffect, useState } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { Bell, Briefcase, KeyRound, LogOut, Menu, X } from 'lucide-react';
import { ROLE_LABELS } from '../lib/format';
import { apiClient } from '../lib/apiClient';
import { useAuth } from '../contexts/authContext';
import type { NotificationPageResponse } from '../types/api';

interface NavItem {
  to: string;
  label: string;
}

export function Navbar() {
  const { user, logout, openChangePassword } = useAuth();
  const navigate = useNavigate();
  const [unreadCount, setUnreadCount] = useState(0);
  const [mobileOpen, setMobileOpen] = useState(false);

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

  const navItems: NavItem[] = !user
    ? [{ to: '/', label: 'Việc làm' }]
    : user.role === 'CANDIDATE'
      ? [
          { to: '/', label: 'Việc làm & Gợi ý' },
          { to: '/candidate/cvs', label: 'Quản lý CV' },
          { to: '/candidate/profile', label: 'Hồ sơ cá nhân' },
          { to: '/candidate/applications', label: 'Hồ sơ đã nộp' },
        ]
      : user.role === 'EMPLOYER'
        ? [
            { to: '/employer/jobs', label: 'Tin & Hồ sơ ứng tuyển' },
            { to: '/employer/jobs/new', label: 'Đăng tin & Công ty' },
          ]
        : [
            { to: '/admin/jobs', label: 'Duyệt tin' },
            { to: '/admin/dashboard', label: 'Thống kê & Quản trị' },
          ];

  const handleLogout = async () => {
    setMobileOpen(false);
    await logout();
    navigate('/login');
  };

  return (
    <header className="sticky top-0 z-40 border-b border-slate-200 bg-white/95 backdrop-blur">
      <div className="mx-auto flex h-16 max-w-7xl items-center justify-between gap-4 px-4 sm:px-6 lg:px-8">
        <div className="flex items-center gap-6">
          <Link to="/" className="flex items-center gap-2 text-indigo-700">
            <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-indigo-600 text-white shadow-xs">
              <Briefcase className="h-5 w-5" />
            </span>
            <span className="text-base font-bold tracking-tight text-slate-900 sm:text-lg">
              TuyểnDụng<span className="text-indigo-600">AI</span>
            </span>
          </Link>

          <nav className="hidden items-center gap-1 md:flex">
            {navItems.map((item) => (
              <NavLink
                key={item.to}
                to={item.to}
                end={item.to === '/'}
                className={({ isActive }) =>
                  `rounded-lg px-3 py-2 text-sm font-medium transition ${
                    isActive
                      ? 'bg-indigo-50 text-indigo-700'
                      : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
                  }`
                }
              >
                {item.label}
              </NavLink>
            ))}
          </nav>
        </div>

        <div className="hidden items-center gap-3 md:flex">
          {!user ? (
            <>
              <Link
                to="/login"
                className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
              >
                Đăng nhập
              </Link>
              <Link
                to="/register"
                className="rounded-xl bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700"
              >
                Đăng ký
              </Link>
            </>
          ) : (
            <>
              <Link
                to="/notifications"
                className="relative rounded-xl border border-slate-200 p-2 text-slate-600 hover:bg-slate-100 hover:text-slate-900"
                aria-label="Thông báo"
                title="Thông báo (M-06)"
              >
                <Bell className="h-5 w-5" />
                {unreadCount > 0 && (
                  <span className="absolute -right-1.5 -top-1.5 flex h-5 min-w-5 items-center justify-center rounded-full bg-rose-600 px-1 text-[11px] font-bold text-white">
                    {unreadCount > 99 ? '99+' : unreadCount}
                  </span>
                )}
              </Link>

              <div className="flex items-center gap-2 rounded-xl border border-slate-200 bg-slate-50 px-3 py-1.5">
                <div className="text-right">
                  <div className="max-w-44 truncate text-xs font-semibold text-slate-800">
                    {user.email}
                  </div>
                  <div className="text-[11px] text-indigo-600 font-medium">
                    {ROLE_LABELS[user.role]}
                  </div>
                </div>
                <button
                  type="button"
                  onClick={openChangePassword}
                  title="Đổi mật khẩu"
                  className="rounded-lg p-1.5 text-slate-500 hover:bg-white hover:text-indigo-600"
                >
                  <KeyRound className="h-4 w-4" />
                </button>
                <button
                  type="button"
                  onClick={handleLogout}
                  title="Đăng xuất"
                  className="rounded-lg p-1.5 text-slate-500 hover:bg-white hover:text-rose-600"
                >
                  <LogOut className="h-4 w-4" />
                </button>
              </div>
            </>
          )}
        </div>

        <div className="flex items-center gap-2 md:hidden">
          {user && (
            <Link
              to="/notifications"
              className="relative rounded-lg border border-slate-200 p-2 text-slate-600"
              aria-label="Thông báo"
            >
              <Bell className="h-5 w-5" />
              {unreadCount > 0 && (
                <span className="absolute -right-1 -top-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-rose-600 px-1 text-[10px] font-bold text-white">
                  {unreadCount}
                </span>
              )}
            </Link>
          )}
          <button
            type="button"
            onClick={() => setMobileOpen((prev) => !prev)}
            className="rounded-lg border border-slate-200 p-2 text-slate-700"
            aria-label="Mở menu"
          >
            {mobileOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
          </button>
        </div>
      </div>

      {mobileOpen && (
        <div className="border-t border-slate-200 bg-white px-4 py-3 md:hidden">
          <div className="flex flex-col gap-1">
            {navItems.map((item) => (
              <NavLink
                key={item.to}
                to={item.to}
                end={item.to === '/'}
                onClick={() => setMobileOpen(false)}
                className={({ isActive }) =>
                  `rounded-lg px-3 py-2 text-sm font-medium ${
                    isActive ? 'bg-indigo-50 text-indigo-700' : 'text-slate-700 hover:bg-slate-100'
                  }`
                }
              >
                {item.label}
              </NavLink>
            ))}
          </div>

          <div className="mt-3 border-t border-slate-200 pt-3">
            {!user ? (
              <div className="grid grid-cols-2 gap-2">
                <Link
                  to="/login"
                  onClick={() => setMobileOpen(false)}
                  className="rounded-xl border border-slate-300 px-3 py-2 text-center text-sm font-medium text-slate-700"
                >
                  Đăng nhập
                </Link>
                <Link
                  to="/register"
                  onClick={() => setMobileOpen(false)}
                  className="rounded-xl bg-indigo-600 px-3 py-2 text-center text-sm font-medium text-white"
                >
                  Đăng ký
                </Link>
              </div>
            ) : (
              <div className="space-y-2">
                <div className="px-1 text-xs text-slate-500">
                  {user.email} · <strong className="text-indigo-600">{ROLE_LABELS[user.role]}</strong>
                </div>
                <div className="grid grid-cols-2 gap-2">
                  <button
                    type="button"
                    onClick={() => {
                      setMobileOpen(false);
                      openChangePassword();
                    }}
                    className="rounded-xl border border-slate-300 px-3 py-2 text-sm font-medium text-slate-700"
                  >
                    Đổi mật khẩu
                  </button>
                  <button
                    type="button"
                    onClick={handleLogout}
                    className="rounded-xl border border-rose-200 bg-rose-50 px-3 py-2 text-sm font-medium text-rose-700"
                  >
                    Đăng xuất
                  </button>
                </div>
              </div>
            )}
          </div>
        </div>
      )}
    </header>
  );
}

