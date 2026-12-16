import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertTriangle,
  Building2,
  Calendar,
  FileCheck2,
  MapPin,
  Sparkles,
  Undo2,
} from 'lucide-react';
import { ApiClientError, apiClient } from '../../lib/apiClient';
import { APPLICATION_STATUS_META, formatDateTime } from '../../lib/format';
import { useToast } from '../../contexts/toastContext';
import type { CandidateApplicationItem, WithdrawApplicationResponse } from '../../types/api';
import { LoadingSpinner, Modal, PageHeader, StatusBadge } from '../../components/UiPrimitives';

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
      <PageHeader
        title="Hồ sơ"
        highlight="đã nộp"
        subtitle="Theo dõi tiến trình xử lý của nhà tuyển dụng qua 6 trạng thái hoặc rút hồ sơ khi cần."
        actions={
          <div className="inline-flex rounded-2xl border border-[#EAE6F7] bg-white p-1 shadow-xs">
            <button
              type="button"
              onClick={() => setActiveTab('ACTIVE')}
              className={`rounded-xl px-4 py-2 text-xs font-bold transition ${
                activeTab === 'ACTIVE'
                  ? 'bg-[#6D4AFF] text-white shadow-xs'
                  : 'text-[#6E6887] hover:text-[#17112B]'
              }`}
            >
              Đang xử lý ({activeItems.length})
            </button>
            <button
              type="button"
              onClick={() => setActiveTab('WITHDRAWN')}
              className={`rounded-xl px-4 py-2 text-xs font-bold transition ${
                activeTab === 'WITHDRAWN'
                  ? 'bg-[#6D4AFF] text-white shadow-xs'
                  : 'text-[#6E6887] hover:text-[#17112B]'
              }`}
            >
              Đã rút ({withdrawnItems.length})
            </button>
          </div>
        }
      />

      {visibleItems.length === 0 ? (
        <div className="ui-card border-dashed py-14 text-center text-sm text-[#7F7996]">
          <div className="mx-auto mb-3 flex h-12 w-12 items-center justify-center rounded-2xl bg-[#F4F1FF] text-[#6D4AFF]">
            <FileCheck2 className="h-6 w-6" />
          </div>
          {activeTab === 'ACTIVE'
            ? 'Bạn chưa có hồ sơ ứng tuyển nào đang xử lý.'
            : 'Chưa có hồ sơ nào đã rút.'}
        </div>
      ) : (
        <div className="space-y-3.5">
          {visibleItems.map((app) => {
            const meta = APPLICATION_STATUS_META[app.status];
            return (
              <article
                key={app.applicationId}
                className="ui-card ui-card-hover flex flex-wrap items-center justify-between gap-4 p-5 transition"
              >
                <div className="flex min-w-0 items-start gap-3.5">
                  <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl bg-[#F4F1FF] text-sm font-extrabold text-[#6D4AFF]">
                    {app.company.charAt(0).toUpperCase()}
                  </div>
                  <div className="min-w-0 space-y-1.5">
                    <div className="flex flex-wrap items-center gap-2.5">
                      <Link
                        to={`/jobs/${app.jobId}`}
                        className="text-base font-bold text-[#17112B] hover:text-[#6D4AFF]"
                      >
                        {app.jobTitle}
                      </Link>
                      <StatusBadge label={meta.label} className={meta.className} />
                    </div>

                    <div className="flex flex-wrap items-center gap-4 text-xs text-[#6E6887]">
                      <span className="inline-flex items-center gap-1 font-medium text-[#4E4866]">
                        <Building2 className="h-3.5 w-3.5 text-[#8F89A6]" />
                        {app.company}
                      </span>
                      <span className="inline-flex items-center gap-1">
                        <MapPin className="h-3.5 w-3.5 text-[#8F89A6]" />
                        {app.location ?? 'Toàn quốc'}
                      </span>
                      <span className="inline-flex items-center gap-1">
                        <Calendar className="h-3.5 w-3.5 text-[#8F89A6]" />
                        Nộp lúc: {formatDateTime(app.appliedAt)}
                      </span>
                    </div>
                  </div>
                </div>

                <div className="flex items-center gap-2.5">
                  {app.matchScore != null && (
                    <span className="inline-flex items-center gap-1 rounded-full bg-[#F4F1FF] px-3 py-1.5 text-xs font-extrabold text-[#5B35F5] ring-1 ring-[#D7CCFF]">
                      <Sparkles className="h-3 w-3" />
                      {Math.round(app.matchScore)}% phù hợp
                    </span>
                  )}

                  {app.canWithdraw && (
                    <button
                      type="button"
                      onClick={() => setWithdrawTarget(app)}
                      className="inline-flex items-center gap-1.5 rounded-xl border border-rose-200 bg-rose-50 px-3.5 py-2 text-xs font-bold text-rose-700 hover:bg-rose-100"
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
        <div className="space-y-4 text-sm text-[#4E4866]">
          <div className="flex items-start gap-2.5 rounded-2xl border border-amber-200 bg-amber-50 p-3.5 text-amber-900">
            <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0" />
            <p>
              Bạn chắc chắn muốn rút hồ sơ khỏi tin{' '}
              <strong>{withdrawTarget?.jobTitle}</strong>? Nhà tuyển dụng sẽ nhận được thông báo về
              việc này.
            </p>
          </div>
          <div className="flex justify-end gap-2.5">
            <button
              type="button"
              onClick={() => setWithdrawTarget(null)}
              className="rounded-xl border border-[#E2DDF4] bg-white px-4 py-2 text-sm font-semibold text-[#4E4866] hover:bg-[#F4F1FF]"
            >
              Đóng
            </button>
            <button
              type="button"
              disabled={withdrawing}
              onClick={handleConfirmWithdraw}
              className="rounded-xl bg-rose-600 px-4 py-2 text-sm font-bold text-white hover:bg-rose-700 disabled:opacity-60"
            >
              {withdrawing ? 'Đang rút...' : 'Xác nhận rút'}
            </button>
          </div>
        </div>
      </Modal>
    </div>
  );
}
