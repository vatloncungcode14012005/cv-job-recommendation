import { useCallback, useState } from 'react';
import type { ReactNode } from 'react';
import { AlertCircle, CheckCircle2, Info, X } from 'lucide-react';
import { ToastContext } from './toastContext';
import type { ToastKind } from './toastContext';

interface ToastItem {
  id: number;
  kind: ToastKind;
  message: string;
}

let nextToastId = 1;

const KIND_STYLES: Record<ToastKind, string> = {
  success: 'border-emerald-200/80 bg-white text-emerald-900 shadow-emerald-950/10',
  error: 'border-rose-200/80 bg-white text-rose-900 shadow-rose-950/10',
  warning: 'border-amber-200/80 bg-white text-amber-900 shadow-amber-950/10',
  info: 'border-[#D7CCFF] bg-white text-[#2A166B] shadow-[#6D4AFF]/15',
};

const ICON_STYLES: Record<ToastKind, string> = {
  success: 'bg-emerald-50 text-emerald-600',
  error: 'bg-rose-50 text-rose-600',
  warning: 'bg-amber-50 text-amber-600',
  info: 'bg-[#F4F1FF] text-[#6D4AFF]',
};

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<ToastItem[]>([]);

  const showToast = useCallback((kind: ToastKind, message: string) => {
    const id = nextToastId++;
    setToasts((prev) => [...prev, { id, kind, message }]);
    window.setTimeout(() => {
      setToasts((prev) => prev.filter((item) => item.id !== id));
    }, 4500);
  }, []);

  const dismiss = (id: number) => {
    setToasts((prev) => prev.filter((item) => item.id !== id));
  };

  return (
    <ToastContext.Provider value={{ showToast }}>
      {children}
      <div className="pointer-events-none fixed right-4 top-20 z-50 flex w-full max-w-sm flex-col gap-2">
        {toasts.map((toast) => (
            <div
              key={toast.id}
              role="alert"
              className={`pointer-events-auto flex items-start gap-3 rounded-2xl border px-4 py-3 text-sm shadow-xl ${KIND_STYLES[toast.kind]}`}
            >
              <span className={`mt-0.5 flex h-6 w-6 shrink-0 items-center justify-center rounded-lg ${ICON_STYLES[toast.kind]}`}>
                {toast.kind === 'success' && <CheckCircle2 className="h-4 w-4" />}
                {toast.kind === 'error' && <AlertCircle className="h-4 w-4" />}
                {(toast.kind === 'warning' || toast.kind === 'info') && (
                  <Info className="h-4 w-4" />
                )}
              </span>
              <p className="flex-1 pt-0.5 font-medium leading-snug">{toast.message}</p>
              <button
                type="button"
                onClick={() => dismiss(toast.id)}
                aria-label="Đóng thông báo"
                className="rounded-lg p-1 opacity-60 hover:bg-black/5 hover:opacity-100"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
        ))}
      </div>
    </ToastContext.Provider>
  );
}

