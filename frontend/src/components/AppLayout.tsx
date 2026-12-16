import { useState } from 'react';
import { Link, Outlet, useLocation } from 'react-router-dom';
import { ArrowLeft, Sparkles } from 'lucide-react';
import { Sidebar, Topbar } from './Navbar';

const AUTH_PATHS = ['/login', '/register', '/forgot-password', '/reset-password', '/verify-email'];

export function AppLayout() {
  const { pathname } = useLocation();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  const isAuthPage = AUTH_PATHS.some((path) => pathname === path || pathname.startsWith(`${path}/`));

  if (isAuthPage) {
    return (
      <div className="flex min-h-screen flex-col bg-[#F6F5FB]">
        <header className="border-b border-[#EAE6F7] bg-white/85 backdrop-blur-md">
          <div className="mx-auto flex h-16 max-w-7xl items-center justify-between px-4 sm:px-6 lg:px-8">
            <Link to="/" className="flex items-center gap-2.5">
              <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-[#7A56FF] to-[#5B35F5] text-white shadow-md shadow-[#6D4AFF]/30">
                <Sparkles className="h-4 w-4" />
              </span>
              <span className="text-base font-extrabold tracking-tight text-[#17112B]">
                TuyểnDụng<span className="text-[#6D4AFF]">AI</span>
              </span>
            </Link>
            <Link
              to="/"
              className="inline-flex items-center gap-1.5 rounded-xl border border-[#E2DDF4] bg-white px-3.5 py-2 text-xs font-semibold text-[#4E4866] hover:border-[#C9B9FF] hover:bg-[#F4F1FF] hover:text-[#5B35F5]"
            >
              <ArrowLeft className="h-3.5 w-3.5" />
              Về trang việc làm
            </Link>
          </div>
        </header>
        <main className="flex flex-1 flex-col">
          <Outlet />
        </main>
      </div>
    );
  }

  return (
    <div className="flex min-h-screen bg-[#F6F5FB] text-[#17112B]">
      {/* Desktop Sidebar */}
      <aside className="ui-sidebar-bg hidden w-[264px] shrink-0 lg:sticky lg:top-0 lg:flex lg:h-screen lg:flex-col">
        <Sidebar />
      </aside>

      {/* Mobile Drawer */}
      {mobileMenuOpen && (
        <div className="fixed inset-0 z-50 flex lg:hidden">
          <button
            type="button"
            aria-label="Đóng menu"
            onClick={() => setMobileMenuOpen(false)}
            className="fixed inset-0 bg-[#160D2E]/60 backdrop-blur-xs"
          />
          <aside className="ui-sidebar-bg relative z-10 flex h-full w-[276px] max-w-[85vw] flex-col shadow-2xl">
            <Sidebar onNavigate={() => setMobileMenuOpen(false)} onClose={() => setMobileMenuOpen(false)} />
          </aside>
        </div>
      )}

      {/* Main Column */}
      <div className="flex min-w-0 flex-1 flex-col">
        <Topbar onOpenMobileMenu={() => setMobileMenuOpen(true)} />
        <main className="mx-auto w-full max-w-[1360px] flex-1 px-4 py-6 sm:px-6 lg:px-8">
          <Outlet />
        </main>
        <footer className="border-t border-[#EAE6F7] bg-white/70 px-4 py-4 text-center text-xs text-[#7F7996]">
          Hệ thống Tuyển dụng &amp; Gợi ý việc làm từ CV · NFR-06 Tuân thủ Nghị định 13/2023/NĐ-CP
        </footer>
      </div>
    </div>
  );
}
