import { Outlet } from 'react-router-dom';
import { Navbar } from './Navbar';

export function AppLayout() {
  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />
      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-6 sm:px-6 lg:px-8">
        <Outlet />
      </main>
      <footer className="border-t border-slate-200 bg-white py-5 text-center text-xs text-slate-500">
        Hệ thống Tuyển dụng &amp; Gợi ý việc làm từ CV · NFR-06 Tuân thủ Nghị định 13/2023/NĐ-CP
      </footer>
    </div>
  );
}

