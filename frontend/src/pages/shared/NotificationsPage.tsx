import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Bell, CheckCheck } from 'lucide-react';
import { ApiClientError, apiClient } from '../../lib/apiClient';
import { formatDateTime } from '../../lib/format';
import { useAuth } from '../../contexts/authContext';
import { useToast } from '../../contexts/toastContext';
import type {
  NotificationItem,
  NotificationPageResponse,
  NotificationReadResponse,
} from '../../types/api';
import { LoadingSpinner, Pagination } from '../../components/UiPrimitives';

export function NotificationsPage() {
  const { user } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();

  const [loading, setLoading] = useState(true);
  const [unreadOnly, setUnreadOnly] = useState(false);
  const [pageData, setPageData] = useState<NotificationPageResponse | null>(null);

  const loadNotifications = useCallback(
    async (targetPage: number, onlyUnread: boolean) => {
      setLoading(true);
      try {
        const res = await apiClient.get<NotificationPageResponse>(
          `/api/v1/notifications?unreadOnly=${onlyUnread}&page=${targetPage}&size=15`
        );
        setPageData(res);
      } catch (err) {
        showToast(
          'error',
          err instanceof ApiClientError ? err.userMessage : 'Không tải được thông báo.'
        );
      } finally {
        setLoading(false);
      }
    },
    [showToast]
  );

  useEffect(() => {
    void loadNotifications(0, unreadOnly);
  }, [loadNotifications, unreadOnly]);

  const markAsRead = async (notifId: number) => {
    const res = await apiClient.put<NotificationReadResponse>(
      `/api/v1/notifications/${notifId}/read`
    );
    setPageData((prev) => {
      if (!prev) return prev;
      return {
        ...prev,
        unreadCount: Math.max(0, prev.unreadCount - 1),
        items: prev.items.map((item) =>
          item.notifId === notifId ? { ...item, unread: false, readAt: res.readAt } : item
        ),
      };
    });
    window.dispatchEvent(new Event('notifications:updated'));
  };

  const handleOpenNotification = async (item: NotificationItem) => {
    if (item.unread) {
      try {
        await markAsRead(item.notifId);
      } catch {
        // still allow navigation
      }
    }

    if (user?.role === 'CANDIDATE') {
      if (item.applicationId) {
        navigate('/candidate/applications');
      } else if (item.jobId) {
        navigate(`/jobs/${item.jobId}`);
      }
    } else if (user?.role === 'EMPLOYER') {
      navigate(item.jobId ? `/employer/jobs?jobId=${item.jobId}` : '/employer/jobs');
    } else if (user?.role === 'ADMIN') {
      navigate('/admin/jobs');
    }
  };

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Thông báo (M-06)</h1>
          <p className="mt-1 text-sm text-slate-500">
            Cập nhật trạng thái hồ sơ, rút hồ sơ và phản hồi duyệt tin.
            {pageData ? ` Hiện có ${pageData.unreadCount} thông báo chưa đọc.` : ''}
          </p>
        </div>

        <div className="flex rounded-xl border border-slate-200 bg-white p-1">
          <button
            type="button"
            onClick={() => setUnreadOnly(false)}
            className={`rounded-lg px-3.5 py-1.5 text-xs font-semibold ${
              !unreadOnly ? 'bg-indigo-600 text-white' : 'text-slate-600 hover:bg-slate-100'
            }`}
          >
            Tất cả
          </button>
          <button
            type="button"
            onClick={() => setUnreadOnly(true)}
            className={`rounded-lg px-3.5 py-1.5 text-xs font-semibold ${
              unreadOnly ? 'bg-indigo-600 text-white' : 'text-slate-600 hover:bg-slate-100'
            }`}
          >
            Chưa đọc
          </button>
        </div>
      </div>

      {loading ? (
        <LoadingSpinner label="Đang tải thông báo..." />
      ) : !pageData || pageData.items.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white py-12 text-center text-sm text-slate-500">
          <Bell className="mx-auto mb-2 h-8 w-8 text-slate-400" />
          {unreadOnly ? 'Không còn thông báo chưa đọc.' : 'Chưa có thông báo nào.'}
        </div>
      ) : (
        <div className="space-y-3">
          {pageData.items.map((item) => (
            <div
              key={item.notifId}
              className={`flex flex-wrap items-start justify-between gap-3 rounded-2xl border p-4 transition ${
                item.unread
                  ? 'border-indigo-200 bg-indigo-50/40'
                  : 'border-slate-200 bg-white'
              }`}
            >
              <button
                type="button"
                onClick={() => handleOpenNotification(item)}
                className="flex-1 text-left"
              >
                <div className="flex items-center gap-2">
                  {item.unread && <span className="h-2.5 w-2.5 rounded-full bg-indigo-600" />}
                  <span className="text-sm font-bold text-slate-900 hover:text-indigo-600">
                    {item.title}
                  </span>
                </div>
                <p className="mt-1 whitespace-pre-line text-sm text-slate-700">{item.content}</p>
                <div className="mt-2 text-xs text-slate-400">{formatDateTime(item.createdAt)}</div>
              </button>

              {item.unread && (
                <button
                  type="button"
                  onClick={() => void markAsRead(item.notifId)}
                  className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
                >
                  <CheckCheck className="h-3.5 w-3.5 text-indigo-600" />
                  Đánh dấu đã đọc
                </button>
              )}
            </div>
          ))}

          <Pagination
            page={pageData.page}
            totalPages={pageData.totalPages}
            totalItems={pageData.totalItems}
            onPageChange={(nextPage) => void loadNotifications(nextPage, unreadOnly)}
          />
        </div>
      )}
    </div>
  );
}

