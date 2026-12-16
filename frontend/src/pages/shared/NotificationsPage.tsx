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
import { LoadingSpinner, PageHeader, Pagination } from '../../components/UiPrimitives';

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
    <div className="mx-auto max-w-4xl space-y-6">
      <PageHeader
        title="Trung tâm"
        highlight="thông báo"
        subtitle={`Cập nhật trạng thái hồ sơ, rút hồ sơ và phản hồi duyệt tin.${
          pageData ? ` Hiện có ${pageData.unreadCount} thông báo chưa đọc.` : ''
        }`}
        actions={
          <div className="inline-flex rounded-2xl border border-[#EAE6F7] bg-white p-1 shadow-xs">
            <button
              type="button"
              onClick={() => setUnreadOnly(false)}
              className={`rounded-xl px-4 py-2 text-xs font-bold transition ${
                !unreadOnly
                  ? 'bg-[#6D4AFF] text-white shadow-xs'
                  : 'text-[#6E6887] hover:text-[#17112B]'
              }`}
            >
              Tất cả
            </button>
            <button
              type="button"
              onClick={() => setUnreadOnly(true)}
              className={`rounded-xl px-4 py-2 text-xs font-bold transition ${
                unreadOnly
                  ? 'bg-[#6D4AFF] text-white shadow-xs'
                  : 'text-[#6E6887] hover:text-[#17112B]'
              }`}
            >
              Chưa đọc
            </button>
          </div>
        }
      />

      {loading ? (
        <LoadingSpinner label="Đang tải thông báo..." />
      ) : !pageData || pageData.items.length === 0 ? (
        <div className="ui-card border-dashed py-14 text-center text-sm text-[#7F7996]">
          <div className="mx-auto mb-3 flex h-12 w-12 items-center justify-center rounded-2xl bg-[#F4F1FF] text-[#6D4AFF]">
            <Bell className="h-6 w-6" />
          </div>
          {unreadOnly ? 'Không còn thông báo chưa đọc.' : 'Chưa có thông báo nào.'}
        </div>
      ) : (
        <div className="space-y-3">
          {pageData.items.map((item) => (
            <div
              key={item.notifId}
              className={`flex flex-wrap items-start justify-between gap-3 rounded-2xl border p-4 transition ${
                item.unread
                  ? 'border-[#D7CCFF] bg-[#FAF8FF] shadow-xs'
                  : 'border-[#EAE6F7] bg-white hover:border-[#D7CCFF]'
              }`}
            >
              <button
                type="button"
                onClick={() => handleOpenNotification(item)}
                className="flex-1 text-left"
              >
                <div className="flex items-center gap-2.5">
                  {item.unread && <span className="h-2.5 w-2.5 shrink-0 rounded-full bg-[#6D4AFF]" />}
                  <span className="text-sm font-bold text-[#17112B] hover:text-[#6D4AFF]">
                    {item.title}
                  </span>
                </div>
                <p className="mt-1.5 whitespace-pre-line text-sm text-[#4E4866]">{item.content}</p>
                <div className="mt-2 text-xs font-medium text-[#8F89A6]">
                  {formatDateTime(item.createdAt)}
                </div>
              </button>

              {item.unread && (
                <button
                  type="button"
                  onClick={() => void markAsRead(item.notifId)}
                  className="inline-flex items-center gap-1.5 rounded-xl border border-[#E2DDF4] bg-white px-3 py-1.5 text-xs font-semibold text-[#4E4866] hover:border-[#C9B9FF] hover:bg-[#F4F1FF] hover:text-[#5B35F5]"
                >
                  <CheckCheck className="h-3.5 w-3.5 text-[#6D4AFF]" />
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
