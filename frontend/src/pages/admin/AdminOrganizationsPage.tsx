import { useCallback, useEffect, useState } from 'react';
import { CheckCircle2, ClipboardList, Download, Search, Users } from 'lucide-react';
import {
  approveOrganization,
  getAdminSummary,
  listAdminOrganizations,
  rejectOrganization,
  suspendOrganization,
} from '../../api/adminApi';
import { ApiClientError, apiDownloadFile } from '../../api/client';
import type { AdminOrganization, AdminSummary } from '../../types/admin';
import type { OrganizationStatus } from '../../types/auth';

const STATUS_FILTERS: Array<{ value: '' | OrganizationStatus; label: string }> = [
  { value: '', label: 'Tất cả' },
  { value: 'PENDING', label: 'Chờ xác minh' },
  { value: 'APPROVED', label: 'Đã duyệt' },
  { value: 'REJECTED', label: 'Từ chối' },
  { value: 'SUSPENDED', label: 'Tạm ngưng' },
];

const STATUS_LABEL: Record<OrganizationStatus, string> = {
  PENDING: 'Chờ xác minh',
  APPROVED: 'Đã duyệt',
  REJECTED: 'Từ chối',
  SUSPENDED: 'Tạm ngưng',
};

function StatusPill({ status }: { status: OrganizationStatus }) {
  const styles =
    status === 'APPROVED'
      ? 'border-[#BFDBFE] bg-[#EFF6FF] text-[#2563EB]'
      : status === 'PENDING'
        ? 'border-[#E2E8F0] bg-[#F8FAFC] text-[#0F172A]'
        : 'border-[#E2E8F0] bg-[#FFFFFF] text-[#64748B]';
  return (
    <span
      className={`inline-flex whitespace-nowrap rounded-full border px-2.5 py-0.5 text-xs font-medium ${styles}`}
    >
      {STATUS_LABEL[status]}
    </span>
  );
}

export default function AdminOrganizationsPage() {
  const [summary, setSummary] = useState<AdminSummary | null>(null);
  const [orgs, setOrgs] = useState<AdminOrganization[]>([]);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [statusFilter, setStatusFilter] = useState<'' | OrganizationStatus>('');
  const [searchInput, setSearchInput] = useState('');
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const [rejectMode, setRejectMode] = useState(false);
  const [rejectReason, setRejectReason] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const [sum, list] = await Promise.all([
        getAdminSummary(),
        listAdminOrganizations({
          status: statusFilter || undefined,
          q: searchInput.trim() || undefined,
        }),
      ]);
      setSummary(sum);
      setOrgs(list);
      setSelectedId((prev) =>
        prev && list.some((o) => o.id === prev) ? prev : (list[0]?.id ?? null),
      );
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải danh sách doanh nghiệp.');
    } finally {
      setLoading(false);
    }
  }, [statusFilter, searchInput]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadData();
    }, 180);
    return () => window.clearTimeout(timer);
  }, [loadData]);

  const selected = orgs.find((o) => o.id === selectedId) ?? null;

  async function handleApprove() {
    if (!selected) return;
    setBusy(true);
    setFeedback(null);
    setErrorMsg(null);
    try {
      const updated = await approveOrganization(selected.id);
      setRejectMode(false);
      setRejectReason('');
      setFeedback(`Đã duyệt doanh nghiệp "${updated.name}".`);
      await loadData();
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể duyệt doanh nghiệp.');
    } finally {
      setBusy(false);
    }
  }

  async function handleRejectConfirm() {
    if (!selected) return;
    if (!rejectReason.trim()) {
      setErrorMsg('Vui lòng nhập lý do từ chối.');
      return;
    }
    setBusy(true);
    setFeedback(null);
    setErrorMsg(null);
    try {
      const updated = await rejectOrganization(selected.id, rejectReason.trim());
      setRejectMode(false);
      setRejectReason('');
      setFeedback(`Đã từ chối doanh nghiệp "${updated.name}".`);
      await loadData();
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể từ chối doanh nghiệp.');
    } finally {
      setBusy(false);
    }
  }

  async function handleSuspend() {
    if (!selected) return;
    setBusy(true);
    setFeedback(null);
    setErrorMsg(null);
    try {
      const updated = await suspendOrganization(selected.id);
      setRejectMode(false);
      setFeedback(`Đã tạm khóa doanh nghiệp "${updated.name}".`);
      await loadData();
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tạm khóa doanh nghiệp.');
    } finally {
      setBusy(false);
    }
  }

  async function handleDownload(fileId: number, filename: string) {
    setErrorMsg(null);
    try {
      await apiDownloadFile(fileId, filename);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải tệp chứng nhận.');
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 xl:flex-row xl:items-center xl:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-[#0F172A]">
            Xác minh doanh nghiệp
          </h1>
          <p className="mt-1 text-sm text-[#64748B]">
            Kiểm tra hồ sơ pháp lý, mã số thuế và phê duyệt tài khoản Buyer / Supplier.
          </p>
        </div>

        <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
          <div className="relative w-full sm:min-w-[260px]">
            <Search
              className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#64748B]"
              aria-hidden="true"
            />
            <input
              type="search"
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              placeholder="Tìm tên doanh nghiệp hoặc MST..."
              aria-label="Tìm doanh nghiệp hoặc mã số thuế"
              className="w-full rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] py-2 pl-9 pr-3 text-sm text-[#0F172A] placeholder:text-[#64748B]/75 focus:border-[#2563EB] focus:outline-none focus:ring-2 focus:ring-[#2563EB]/20"
            />
          </div>

          <div
            className="flex flex-wrap items-center gap-1 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-1"
            role="tablist"
            aria-label="Lọc trạng thái doanh nghiệp"
          >
            {STATUS_FILTERS.map((item) => (
              <button
                key={item.value || 'ALL'}
                type="button"
                role="tab"
                aria-selected={statusFilter === item.value}
                onClick={() => setStatusFilter(item.value)}
                className={`whitespace-nowrap rounded-md px-3 py-1.5 text-xs font-medium transition-colors ${
                  statusFilter === item.value
                    ? 'bg-[#EFF6FF] text-[#2563EB]'
                    : 'text-[#64748B] hover:text-[#0F172A]'
                }`}
              >
                {item.label}
              </button>
            ))}
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <div className="flex items-center justify-between rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-5">
          <div>
            <p className="text-xs font-medium text-[#64748B]">Chờ xác minh</p>
            <p className="mt-1 text-2xl font-bold tabular-nums text-[#0F172A]">
              {summary?.pendingOrganizations ?? '—'}
            </p>
          </div>
          <ClipboardList className="h-5 w-5 text-[#64748B]" aria-hidden="true" />
        </div>
        <div className="flex items-center justify-between rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-5">
          <div>
            <p className="text-xs font-medium text-[#64748B]">Doanh nghiệp đã duyệt</p>
            <p className="mt-1 text-2xl font-bold tabular-nums text-[#0F172A]">
              {summary?.approvedOrganizations ?? '—'}
            </p>
          </div>
          <CheckCircle2 className="h-5 w-5 text-[#2563EB]" aria-hidden="true" />
        </div>
        <div className="flex items-center justify-between rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-5">
          <div>
            <p className="text-xs font-medium text-[#64748B]">Tài khoản đang hoạt động</p>
            <p className="mt-1 text-2xl font-bold tabular-nums text-[#0F172A]">
              {summary?.activeUsers ?? '—'}
            </p>
          </div>
          <Users className="h-5 w-5 text-[#64748B]" aria-hidden="true" />
        </div>
      </div>

      {feedback && (
        <div
          role="status"
          className="rounded-lg border border-[#BFDBFE] bg-[#EFF6FF] px-4 py-3 text-sm text-[#0F172A]"
        >
          {feedback}
        </div>
      )}

      {errorMsg && (
        <div
          role="alert"
          className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-3 text-sm text-[#0F172A]"
        >
          {errorMsg}
        </div>
      )}

      <div className="grid grid-cols-1 gap-5 xl:grid-cols-12">
        <section className="overflow-hidden rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] xl:col-span-7">
          <div className="flex items-center justify-between border-b border-[#E2E8F0] px-5 py-3.5">
            <h2 className="text-sm font-semibold text-[#0F172A]">Danh sách doanh nghiệp đăng ký</h2>
            <span className="text-xs tabular-nums text-[#64748B]">{orgs.length} doanh nghiệp</span>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-[#E2E8F0] bg-[#F8FAFC] text-xs font-medium text-[#64748B]">
                <tr>
                  <th className="px-5 py-3">Doanh nghiệp</th>
                  <th className="px-4 py-3">Vai trò</th>
                  <th className="px-4 py-3">Mã số thuế</th>
                  <th className="px-5 py-3 text-right">Trạng thái</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#E2E8F0]">
                {loading ? (
                  <tr>
                    <td colSpan={4} className="px-5 py-8 text-center text-sm text-[#64748B]">
                      Đang tải dữ liệu...
                    </td>
                  </tr>
                ) : orgs.length === 0 ? (
                  <tr>
                    <td colSpan={4} className="px-5 py-8 text-center text-sm text-[#64748B]">
                      Không có doanh nghiệp nào phù hợp bộ lọc.
                    </td>
                  </tr>
                ) : (
                  orgs.map((org) => {
                    const isSelected = org.id === selectedId;
                    return (
                      <tr
                        key={org.id}
                        onClick={() => {
                          setSelectedId(org.id);
                          setRejectMode(false);
                          setRejectReason('');
                          setFeedback(null);
                        }}
                        className={`cursor-pointer transition-colors ${
                          isSelected ? 'bg-[#EFF6FF]/70' : 'hover:bg-[#F8FAFC]'
                        }`}
                      >
                        <td className="px-5 py-3.5 font-medium text-[#0F172A]">{org.name}</td>
                        <td className="px-4 py-3.5 text-[#64748B]">
                          {org.type === 'BUYER' ? 'Buyer' : 'Supplier'}
                        </td>
                        <td className="px-4 py-3.5 tabular-nums text-[#64748B]">{org.taxCode}</td>
                        <td className="px-5 py-3.5 text-right">
                          <StatusPill status={org.status} />
                        </td>
                      </tr>
                    );
                  })
                )}
              </tbody>
            </table>
          </div>
        </section>

        <section className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6 xl:col-span-5">
          {!selected ? (
            <p className="py-12 text-center text-sm text-[#64748B]">
              Chọn một doanh nghiệp ở danh sách bên trái để xem chi tiết và xác minh.
            </p>
          ) : (
            <div>
              <div className="flex items-start justify-between gap-3">
                <div>
                  <p className="text-xs font-medium text-[#64748B]">
                    {selected.type === 'BUYER' ? 'Buyer' : 'Supplier'}
                    {selected.isDemoData ? ' · Dữ liệu demo' : ''}
                  </p>
                  <h2 className="mt-1 text-lg font-bold text-[#0F172A]">{selected.name}</h2>
                </div>
                <StatusPill status={selected.status} />
              </div>

              <dl className="mt-5 space-y-3 border-t border-[#E2E8F0] pt-4 text-sm">
                <div className="flex justify-between gap-4">
                  <dt className="text-[#64748B]">Mã số thuế</dt>
                  <dd className="font-medium tabular-nums text-[#0F172A]">{selected.taxCode}</dd>
                </div>
                <div className="flex justify-between gap-4">
                  <dt className="shrink-0 text-[#64748B]">Địa chỉ</dt>
                  <dd className="text-right font-medium text-[#0F172A]">
                    {selected.address || '—'}
                  </dd>
                </div>
                <div className="flex justify-between gap-4">
                  <dt className="text-[#64748B]">Người liên hệ</dt>
                  <dd className="font-medium text-[#0F172A]">{selected.contactPerson || '—'}</dd>
                </div>
                <div className="flex justify-between gap-4">
                  <dt className="text-[#64748B]">Email công ty</dt>
                  <dd className="truncate font-medium text-[#0F172A]">{selected.email}</dd>
                </div>
                <div className="flex justify-between gap-4">
                  <dt className="text-[#64748B]">Số điện thoại</dt>
                  <dd className="font-medium tabular-nums text-[#0F172A]">
                    {selected.phone || '—'}
                  </dd>
                </div>
                {selected.type === 'SUPPLIER' && (
                  <>
                    <div className="flex justify-between gap-4">
                      <dt className="shrink-0 text-[#64748B]">Nhóm hàng</dt>
                      <dd className="text-right font-medium text-[#0F172A]">
                        {selected.categories || '—'}
                      </dd>
                    </div>
                    {selected.capabilities && (
                      <div className="flex justify-between gap-4">
                        <dt className="shrink-0 text-[#64748B]">Năng lực</dt>
                        <dd className="text-right font-medium text-[#0F172A]">
                          {selected.capabilities}
                        </dd>
                      </div>
                    )}
                  </>
                )}
              </dl>

              {selected.rejectionReason && (
                <div className="mt-4 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] px-3.5 py-2.5 text-xs text-[#0F172A]">
                  <span className="font-semibold">Lý do từ chối / tạm ngưng: </span>
                  {selected.rejectionReason}
                </div>
              )}

              <div className="mt-5 space-y-2 border-t border-[#E2E8F0] pt-4">
                <p className="text-xs font-medium text-[#64748B]">Hồ sơ chứng nhận đính kèm</p>
                {selected.certificates.length === 0 ? (
                  <p className="text-xs text-[#64748B]">Chưa có tệp chứng nhận.</p>
                ) : (
                  selected.certificates.map((cert) => (
                    <button
                      key={cert.id}
                      type="button"
                      onClick={() => void handleDownload(cert.id, cert.originalFilename)}
                      className="flex w-full items-center justify-between rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3.5 py-2.5 text-left text-sm font-medium text-[#0F172A] hover:bg-[#F8FAFC]"
                    >
                      <span className="truncate">{cert.originalFilename}</span>
                      <Download className="ml-3 h-4 w-4 shrink-0 text-[#64748B]" aria-hidden="true" />
                    </button>
                  ))
                )}
              </div>

              <div className="mt-5 space-y-3 border-t border-[#E2E8F0] pt-4">
                {selected.status !== 'APPROVED' && (
                  <button
                    type="button"
                    disabled={busy}
                    onClick={() => void handleApprove()}
                    className="w-full rounded-lg bg-[#2563EB] px-4 py-2.5 text-sm font-medium text-white hover:bg-[#1D4ED8] disabled:opacity-60"
                  >
                    {selected.status === 'PENDING' ? 'Duyệt doanh nghiệp' : 'Kích hoạt lại doanh nghiệp'}
                  </button>
                )}

                {rejectMode ? (
                  <div className="space-y-2 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] p-3">
                    <label htmlFor="reject-reason" className="block text-xs font-medium text-[#0F172A]">
                      Lý do từ chối *
                    </label>
                    <textarea
                      id="reject-reason"
                      rows={2}
                      value={rejectReason}
                      onChange={(e) => setRejectReason(e.target.value)}
                      placeholder="Nhập lý do để doanh nghiệp biết và bổ sung hồ sơ..."
                      className="w-full rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3 py-2 text-sm text-[#0F172A] focus:border-[#2563EB] focus:outline-none focus:ring-2 focus:ring-[#2563EB]/20"
                    />
                    <div className="flex justify-end gap-2">
                      <button
                        type="button"
                        onClick={() => {
                          setRejectMode(false);
                          setRejectReason('');
                        }}
                        className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3 py-1.5 text-xs font-medium text-[#0F172A]"
                      >
                        Hủy
                      </button>
                      <button
                        type="button"
                        disabled={busy}
                        onClick={() => void handleRejectConfirm()}
                        className="rounded-lg bg-[#0F172A] px-3 py-1.5 text-xs font-medium text-white disabled:opacity-60"
                      >
                        Xác nhận từ chối
                      </button>
                    </div>
                  </div>
                ) : (
                  <div className="grid grid-cols-2 gap-3">
                    <button
                      type="button"
                      disabled={busy}
                      onClick={() => setRejectMode(true)}
                      className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-2 text-sm font-medium text-[#0F172A] hover:bg-[#F8FAFC] disabled:opacity-60"
                    >
                      Từ chối
                    </button>
                    <button
                      type="button"
                      disabled={busy || selected.status === 'SUSPENDED'}
                      onClick={() => void handleSuspend()}
                      className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-2 text-sm font-medium text-[#0F172A] hover:bg-[#F8FAFC] disabled:opacity-50"
                    >
                      Tạm khóa
                    </button>
                  </div>
                )}
              </div>
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
