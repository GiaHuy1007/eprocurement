import { useCallback, useEffect, useState } from 'react';
import { ChevronLeft, ChevronRight, RefreshCw } from 'lucide-react';
import { listAdminAuditLogs } from '../../api/adminApi';
import { ApiClientError } from '../../api/client';
import type { AdminAuditLog, PageResponse } from '../../types/admin';

const AUDIT_ACTIONS = [
  'LOGIN_SUCCESS',
  'LOGIN_FAILED',
  'LOGOUT',
  'REGISTER_ORG',
  'PASSWORD_RESET_REQUESTED',
  'PASSWORD_RESET_COMPLETED',
  'ORG_APPROVED',
  'ORG_REJECTED',
  'ORG_SUSPENDED',
  'USER_LOCKED',
  'USER_UNLOCKED',
  'DOCUMENT_DOWNLOADED',
  'RFQ_CREATED',
  'RFQ_PUBLISHED',
  'QUOTATION_SUBMITTED',
  'APPROVAL_SUBMITTED',
  'APPROVAL_APPROVED',
  'APPROVAL_REJECTED',
  'PO_ISSUED',
];

function formatDateTime(iso: string): string {
  try {
    return new Date(iso).toLocaleString('vi-VN', {
      hour12: false,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
    });
  } catch {
    return iso;
  }
}

export default function AdminAuditLogsPage() {
  const [actionFilter, setActionFilter] = useState('');
  const [page, setPage] = useState(0);
  const [data, setData] = useState<PageResponse<AdminAuditLog> | null>(null);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadLogs = useCallback(async () => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const res = await listAdminAuditLogs({
        action: actionFilter || undefined,
        page,
        size: 20,
      });
      setData(res);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải lịch sử hoạt động.');
    } finally {
      setLoading(false);
    }
  }, [actionFilter, page]);

  useEffect(() => {
    void loadLogs();
  }, [loadLogs]);

  const items = data?.items ?? [];
  const totalPages = Math.max(data?.totalPages ?? 1, 1);

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-[#0F172A]">Lịch sử hoạt động</h1>
          <p className="mt-1 text-sm text-[#64748B]">
            Nhật ký truy vết các thao tác quan trọng (đăng nhập, xác minh, khóa tài khoản, tải tài liệu).
          </p>
        </div>

        <div className="flex items-center gap-3">
          <select
            value={actionFilter}
            onChange={(e) => {
              setActionFilter(e.target.value);
              setPage(0);
            }}
            aria-label="Lọc theo hành động"
            className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3 py-2 text-sm text-[#0F172A] focus:border-[#2563EB] focus:outline-none"
          >
            <option value="">Tất cả hành động</option>
            {AUDIT_ACTIONS.map((action) => (
              <option key={action} value={action}>
                {action}
              </option>
            ))}
          </select>

          <button
            type="button"
            onClick={() => void loadLogs()}
            className="inline-flex items-center gap-1.5 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3 py-2 text-sm font-medium text-[#0F172A] hover:bg-[#F8FAFC]"
          >
            <RefreshCw className="h-4 w-4" aria-hidden="true" />
            Làm mới
          </button>
        </div>
      </div>

      {errorMsg && (
        <div
          role="alert"
          className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-3 text-sm text-[#0F172A]"
        >
          {errorMsg}
        </div>
      )}

      <div className="overflow-hidden rounded-lg border border-[#E2E8F0] bg-[#FFFFFF]">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-[#E2E8F0] bg-[#F8FAFC] text-xs font-medium text-[#64748B]">
              <tr>
                <th className="px-5 py-3">Thời gian</th>
                <th className="px-4 py-3">Người thực hiện</th>
                <th className="px-4 py-3">Hành động</th>
                <th className="px-4 py-3">Đối tượng</th>
                <th className="px-4 py-3">Chi tiết</th>
                <th className="px-5 py-3">IP</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#E2E8F0]">
              {loading ? (
                <tr>
                  <td colSpan={6} className="px-5 py-8 text-center text-sm text-[#64748B]">
                    Đang tải lịch sử...
                  </td>
                </tr>
              ) : items.length === 0 ? (
                <tr>
                  <td colSpan={6} className="px-5 py-8 text-center text-sm text-[#64748B]">
                    Chưa có bản ghi nhật ký nào.
                  </td>
                </tr>
              ) : (
                items.map((log) => (
                  <tr key={log.id} className="align-top hover:bg-[#F8FAFC]">
                    <td className="whitespace-nowrap px-5 py-3 text-xs tabular-nums text-[#64748B]">
                      {formatDateTime(log.createdAt)}
                    </td>
                    <td className="px-4 py-3">
                      <p className="text-xs font-medium text-[#0F172A]">
                        {log.actorEmail ?? 'Hệ thống / Ẩn danh'}
                      </p>
                      <p className="text-[11px] text-[#64748B]">
                        {log.actorOrgName ?? '—'}
                        {log.actorRole ? ` · ${log.actorRole}` : ''}
                      </p>
                    </td>
                    <td className="px-4 py-3">
                      <span className="inline-flex whitespace-nowrap rounded-full border border-[#E2E8F0] bg-[#F8FAFC] px-2.5 py-0.5 text-[11px] font-medium text-[#0F172A]">
                        {log.action}
                      </span>
                    </td>
                    <td className="whitespace-nowrap px-4 py-3 text-xs tabular-nums text-[#64748B]">
                      {log.targetType ? `${log.targetType}${log.targetId ? ` #${log.targetId}` : ''}` : '—'}
                    </td>
                    <td className="max-w-xs break-all px-4 py-3 font-mono text-[11px] text-[#64748B]">
                      {log.metadataJson ?? '—'}
                    </td>
                    <td className="whitespace-nowrap px-5 py-3 text-xs tabular-nums text-[#64748B]">
                      {log.ipAddress ?? '—'}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        <div className="flex items-center justify-between border-t border-[#E2E8F0] px-5 py-3 text-xs text-[#64748B]">
          <span className="tabular-nums">
            Tổng {data?.totalElements ?? 0} bản ghi · Trang {page + 1}/{totalPages}
          </span>
          <div className="flex items-center gap-2">
            <button
              type="button"
              disabled={page <= 0 || loading}
              onClick={() => setPage((p) => Math.max(0, p - 1))}
              className="inline-flex items-center gap-1 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-2.5 py-1.5 font-medium text-[#0F172A] disabled:opacity-40"
            >
              <ChevronLeft className="h-3.5 w-3.5" aria-hidden="true" />
              Trước
            </button>
            <button
              type="button"
              disabled={page + 1 >= totalPages || loading}
              onClick={() => setPage((p) => p + 1)}
              className="inline-flex items-center gap-1 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-2.5 py-1.5 font-medium text-[#0F172A] disabled:opacity-40"
            >
              Sau
              <ChevronRight className="h-3.5 w-3.5" aria-hidden="true" />
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
