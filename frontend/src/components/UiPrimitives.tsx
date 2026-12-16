import type { ReactNode } from 'react';
import { ChevronLeft, ChevronRight, Loader2, X } from 'lucide-react';

export function LoadingSpinner({ label = 'Đang tải...' }: { label?: string }) {
  return (
    <div className="flex flex-col items-center justify-center gap-3 py-14 text-sm text-[#7F7996]">
      <div className="flex h-11 w-11 items-center justify-center rounded-2xl bg-[#F4F1FF] text-[#6D4AFF] shadow-xs">
        <Loader2 className="h-5 w-5 animate-spin" />
      </div>
      <span className="font-medium">{label}</span>
    </div>
  );
}

export function StatusBadge({
  label,
  className,
}: {
  label: string;
  className: string;
}) {
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs font-semibold ${className}`}
    >
      {label}
    </span>
  );
}

export function PageHeader({
  title,
  highlight,
  subtitle,
  actions,
}: {
  title: string;
  highlight?: string;
  subtitle?: string;
  actions?: ReactNode;
}) {
  return (
    <div className="flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
      <div>
        <h1 className="text-2xl font-extrabold tracking-tight text-[#17112B] sm:text-3xl">
          {title}
          {highlight && <span className="text-[#6D4AFF]"> {highlight}</span>}
        </h1>
        {subtitle && <p className="mt-1 text-sm text-[#6E6887]">{subtitle}</p>}
      </div>
      {actions && <div className="flex flex-wrap items-center gap-2.5">{actions}</div>}
    </div>
  );
}

export function Pagination({
  page,
  totalPages,
  totalItems,
  onPageChange,
}: {
  page: number;
  totalPages: number;
  totalItems: number;
  onPageChange: (nextPage: number) => void;
}) {
  if (totalPages <= 1) return null;

  return (
    <div className="mt-5 flex flex-wrap items-center justify-between gap-3 border-t border-[#EAE6F7] pt-4 text-sm text-[#6E6887]">
      <span>
        Trang <strong className="text-[#17112B]">{page + 1}</strong> / {totalPages} · Tổng{' '}
        <strong className="text-[#17112B]">{totalItems}</strong> mục
      </span>
      <div className="flex items-center gap-2">
        <button
          type="button"
          disabled={page <= 0}
          onClick={() => onPageChange(page - 1)}
          className="inline-flex items-center gap-1 rounded-xl border border-[#E2DDF4] bg-white px-3.5 py-1.5 text-xs font-semibold text-[#4E4866] hover:border-[#C9B9FF] hover:bg-[#F4F1FF] hover:text-[#5B35F5] disabled:cursor-not-allowed disabled:opacity-45"
        >
          <ChevronLeft className="h-4 w-4" />
          Trước
        </button>
        <button
          type="button"
          disabled={page + 1 >= totalPages}
          onClick={() => onPageChange(page + 1)}
          className="inline-flex items-center gap-1 rounded-xl border border-[#E2DDF4] bg-white px-3.5 py-1.5 text-xs font-semibold text-[#4E4866] hover:border-[#C9B9FF] hover:bg-[#F4F1FF] hover:text-[#5B35F5] disabled:cursor-not-allowed disabled:opacity-45"
        >
          Sau
          <ChevronRight className="h-4 w-4" />
        </button>
      </div>
    </div>
  );
}

export function Modal({
  open,
  title,
  onClose,
  children,
  maxWidth = 'max-w-2xl',
}: {
  open: boolean;
  title: string;
  onClose: () => void;
  children: ReactNode;
  maxWidth?: string;
}) {
  if (!open) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#160D2E]/55 p-4 backdrop-blur-xs">
      <div
        className={`flex max-h-[90vh] w-full ${maxWidth} flex-col overflow-hidden rounded-3xl border border-[#EAE6F7] bg-white shadow-2xl shadow-[#160D2E]/25`}
      >
        <div className="flex items-center justify-between border-b border-[#EAE6F7] px-6 py-4">
          <h3 className="text-lg font-bold text-[#17112B]">{title}</h3>
          <button
            type="button"
            onClick={onClose}
            aria-label="Đóng"
            className="rounded-xl p-1.5 text-[#7F7996] hover:bg-[#F4F1FF] hover:text-[#6D4AFF]"
          >
            <X className="h-5 w-5" />
          </button>
        </div>
        <div className="overflow-y-auto px-6 py-5">{children}</div>
      </div>
    </div>
  );
}
