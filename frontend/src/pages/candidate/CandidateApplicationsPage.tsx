import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, Building2, Calendar, FileCheck2, MapPin, Undo2 } from 'lucide-react';
import { ApiClientError, apiClient } from '../../lib/apiClient';
import { APPLICATION_STATUS_META, formatDateTime } from '../../lib/format';
import { useToast } from '../../contexts/toastContext';
import type { CandidateApplicationItem, WithdrawApplicationResponse } from '../../types/api';
import { LoadingSpinner, Modal, StatusBadge } from '../../components/UiPrimitives';

export function CandidateApplicationsPage() {
  const { showToast } = useToast();
  const [loading, setLoading] = useState(true);
  const [items, setItems] = useState<CandidateApplicationItem[]>([]);
  const [activeTab, setActiveTab] = useState<'ACTIVE' | 'WITHDRAWN'>('ACTIVE');
  const [withdrawTarget, setWithdrawTarget] = useState<CandidateApplicationItem | null>(null);
  const [withdrawing, setWithdrawing] = useState(false);

  const loadApplications = useCallback(async () => {
    setLoading(true);
    try {
      const data = await apiClient.get<CandidateApplicationItem[]>(
        '/api/v1/candidates/me/applications'
      );
      setItems(data);
    } catch (err) {
      if (err instanceof ApiClientError && err.code === 'HOSO_NOT_FOUND') {
        setItems([]);
      } else {
        showToast(
          'error',
          err instanceof ApiClientError ? err.userMessage : 'Không tải được hồ sơ đã nộp.'
        );
      }
    } finally {
      setLoading(false);
    }
  }, [showToast]);

  useEffect(() => {
    void loadApplications();
  }, [loadApplications]);

  const handleConfirmWithdraw = async () => {
    if (!withdrawTarget) return;
    setWithdrawing(true);
    try {
      await apiClient.del<WithdrawApplicationResponse>(
        `/api/v1/candidates/me/applications/${withdrawTarget.applicationId}`
      );
      setItems((prev) =>
        prev.map((app) =>
          app.applicationId === withdrawTarget.applicationId
            ? { ...app, status: 'WITHDRAWN', canWithdraw: false }
            : app
        )
      );
      showToast('success', 'Đã rút hồ sơ ứng tuyển.');
      setWithdrawTarget(null);
    } catch (err) {
      showToast(
        'error',
        err instanceof ApiClientError ? err.userMessage : 'Không thể rút hồ sơ.'
      );
    } finally {
      setWithdrawing(false);
    }
  };

  const activeItems = items.filter((item) => item.status !== 'WITHDRAWN');
  const withdrawnItems = items.filter((item) => item.status === 'WITHDRAWN');
  const visibleItems = activeTab === 'ACTIVE' ? activeItems : withdrawnItems;

  if (loading) {
    return <LoadingSpinner label="Đang tải danh sách hồ sơ đã nộp..." />;
  }

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Hồ sơ đã nộp (M-05)</h1>
        <p className="mt-1 text-sm text-slate-500">
          Theo dõi tiến trình xử lý của nhà tuyển dụng qua 6 trạng thái hoặc rút hồ sơ khi cần.
        </p>
      </div>

      <div className="flex gap-2 border-b border-slate-200">
        <button
          type="button"
          onClick={() => setActiveTab('ACTIVE')}
          className={`border-b-2 px-4 py-2.5 text-sm font-semibold transition ${
            activeTab === 'ACTIVE'
              ? 'border-indigo-600 text-indigo-700'
              : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          Đang xử lý ({activeItems.length})
        </button>
        <button
          type="button"
          onClick={() => setActiveTab('WITHDRAWN')}
          className={`border-b-2 px-4 py-2.5 text-sm font-semibold transition ${
            activeTab === 'WITHDRAWN'
              ? 'border-indigo-600 text-indigo-700'
              : 'border-transparent text-slate-500 hover:text-slate-800'
          }`}
        >
          Đã rút ({withdrawnItems.length})
        </button>
      </div>

      {visibleItems.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white py-12 text-center text-sm text-slate-500">
          <FileCheck2 className="mx-auto mb-2 h-8 w-8 text-slate-400" />
          {activeTab === 'ACTIVE'
            ? 'Bạn chưa có hồ sơ ứng tuyển nào đang xử lý.'
            : 'Chưa có hồ sơ nào đã rút.'}
        </div>
      ) : (
        <div className="space-y-3">
          {visibleItems.map((app) => {
            const meta = APPLICATION_STATUS_META[app.status];
            return (
              <article
                key={app.applicationId}
                className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-5 shadow-xs"
              >
                <div className="space-y-1.5">
                  <div className="flex flex-wrap items-center gap-2.5">
                    <Link
                      to={`/jobs/${app.jobId}`}
                      className="text-base font-bold text-slate-900 hover:text-indigo-600"
                    >
                      {app.jobTitle}
                    </Link>
                    <StatusBadge label={meta.label} className={meta.className} />
                  </div>

                  <div className="flex flex-wrap items-center gap-4 text-xs text-slate-500">
                    <span className="inline-flex items-center gap-1">
                      <Building2 className="h-3.5 w-3.5" />
                      {app.company}
                    </span>
                    <span className="inline-flex items-center gap-1">
                      <MapPin className="h-3.5 w-3.5" />
                      {app.location ?? 'Toàn quốc'}
                    </span>
                    <span className="inline-flex items-center gap-1">
                      <Calendar className="h-3.5 w-3.5" />
                      Nộp lúc: {formatDateTime(app.appliedAt)}
                    </span>
                  </div>
                </div>

                <div className="flex items-center gap-3">
                  {app.matchScore != null && (
                    <span className="rounded-xl bg-indigo-50 px-3 py-1.5 text-xs font-bold text-indigo-700">
                      {Math.round(app.matchScore)}% phù hợp
                    </span>
                  )}

                  {app.canWithdraw && (
                    <button
                      type="button"
                      onClick={() => setWithdrawTarget(app)}
                      className="inline-flex items-center gap-1.5 rounded-xl border border-rose-200 bg-rose-50 px-3.5 py-2 text-xs font-semibold text-rose-700 hover:bg-rose-100"
                    >
                      <Undo2 className="h-3.5 w-3.5" />
                      Rút hồ sơ
                    </button>
                  )}
                </div>
              </article>
            );
          })}
        </div>
      )}

      <Modal
        open={withdrawTarget !== null}
        title="Xác nhận rút hồ sơ"
        onClose={() => setWithdrawTarget(null)}
        maxWidth="max-w-md"
      >
        <div className="space-y-4 text-sm text-slate-700">
          <div className="flex items-start gap-2.5 rounded-xl border border-amber-200 bg-amber-50 p-3.5 text-amber-900">
            <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0" />
            <p>
              Bạn chắc chắn muốn rút hồ sơ khỏi tin{' '}
              <strong>{withdrawTarget?.jobTitle}</strong>? Nhà tuyển dụng sẽ nhận được thông báo về
              việc này.
            </p>
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setWithdrawTarget(null)}
              className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700"
            >
              Đóng
            </button>
            <button
              type="button"
              disabled={withdrawing}
              onClick={handleConfirmWithdraw}
              className="rounded-xl bg-rose-600 px-4 py-2 text-sm font-semibold text-white hover:bg-rose-700 disabled:opacity-60"
            >
              {withdrawing ? 'Đang rút...' : 'Xác nhận rút'}
            </button>
          </div>
        </div>
      </Modal>
    </div>
  );
}

