import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { listBuyerApprovals } from '../../api/approvalApi';
import { ApiClientError } from '../../api/client';
import {
  APPROVAL_STATUS_LABEL,
  type ApprovalRequestSummary,
  type ApprovalStatus,
} from '../../types/approval';

const FILTER_OPTIONS: { value: '' | ApprovalStatus; label: string }[] = [
  { value: '', label: 'Tất cả' },
  { value: 'PENDING', label: 'Chờ phê duyệt' },
  { value: 'APPROVED', label: 'Đã phê duyệt' },
  { value: 'REJECTED', label: 'Đã từ chối' },
];

export default function BuyerApprovalsPage() {
  const [approvals, setApprovals] = useState<ApprovalRequestSummary[]>([]);
  const [statusFilter, setStatusFilter] = useState<'' | ApprovalStatus>('');
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setErrorMsg(null);
    listBuyerApprovals(statusFilter || undefined)
      .then((data) => {
        if (!cancelled) setApprovals(data);
      })
      .catch((err) => {
        if (!cancelled) {
          setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải danh sách phê duyệt.');
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [statusFilter]);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-[#0F172A]">Phê duyệt nhà cung cấp</h1>
          <p className="mt-1 text-sm text-[#64748B]">
            Quản lý các đề xuất lựa chọn nhà cung cấp từ bảng so sánh báo giá. Quyết định cuối do người có thẩm quyền thực hiện.
          </p>
        </div>
        <Link
          to="/buyer/rfqs"
          className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-2 text-sm font-medium text-[#0F172A] hover:bg-[#F8FAFC]"
        >
          Danh sách RFQ
        </Link>
      </div>

      <div className="flex flex-wrap items-center gap-2">
        {FILTER_OPTIONS.map((opt) => {
          const active = statusFilter === opt.value;
          return (
            <button
              key={opt.value || 'ALL'}
              type="button"
              onClick={() => setStatusFilter(opt.value)}
              className={`whitespace-nowrap rounded-full border px-3.5 py-1.5 text-xs font-medium transition-colors ${
                active
                  ? 'border-[#2563EB] bg-[#EFF6FF] text-[#2563EB]'
                  : 'border-[#E2E8F0] bg-[#FFFFFF] text-[#0F172A] hover:bg-[#F8FAFC]'
              }`}
            >
              {opt.label}
            </button>
          );
        })}
      </div>

      {errorMsg && (
        <div
          role="alert"
          className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-3 text-sm text-[#0F172A]"
        >
          {errorMsg}
        </div>
      )}

      {loading ? (
        <p className="py-10 text-sm text-[#64748B]">Đang tải danh sách phê duyệt...</p>
      ) : approvals.length === 0 ? (
        <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-8 text-center">
          <p className="text-sm font-medium text-[#0F172A]">Chưa có yêu cầu phê duyệt nào phù hợp.</p>
          <p className="mt-1 text-xs text-[#64748B]">
            Vào chi tiết một RFQ → tab So sánh báo giá để chọn nhà cung cấp và gửi trình duyệt.
          </p>
        </div>
      ) : (
        <div className="overflow-x-auto rounded-lg border border-[#E2E8F0] bg-[#FFFFFF]">
          <table className="min-w-full divide-y divide-[#E2E8F0] text-sm">
            <thead className="bg-[#F8FAFC] text-left text-xs font-medium text-[#64748B]">
              <tr>
                <th className="px-4 py-3">RFQ</th>
                <th className="px-4 py-3">NCC đề xuất</th>
                <th className="px-4 py-3 text-right">Tổng giá</th>
                <th className="px-4 py-3">Người trình</th>
                <th className="px-4 py-3">Trạng thái</th>
                <th className="px-4 py-3 text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#E2E8F0]">
              {approvals.map((a) => (
                <tr key={a.id} className="hover:bg-[#F8FAFC]/60">
                  <td className="px-4 py-3">
                    <p className="font-semibold tabular-nums text-[#0F172A]">{a.rfqCode}</p>
                    <p className="max-w-xs truncate text-xs text-[#64748B]">{a.rfqTitle}</p>
                  </td>
                  <td className="px-4 py-3">
                    <p className="font-medium text-[#0F172A]">{a.supplierName}</p>
                    <p className="text-xs text-[#64748B]">
                      {a.deliveryDays} ngày · {a.paymentTerms}
                    </p>
                  </td>
                  <td className="px-4 py-3 text-right font-semibold tabular-nums text-[#0F172A]">
                    {a.totalPrice.toLocaleString('vi-VN')} đ
                  </td>
                  <td className="px-4 py-3 text-[#0F172A]">{a.requestedByName}</td>
                  <td className="px-4 py-3">
                    <span
                      className={`whitespace-nowrap rounded-full border px-2.5 py-0.5 text-xs font-medium ${
                        a.status === 'PENDING' || a.status === 'APPROVED'
                          ? 'border-[#BFDBFE] bg-[#EFF6FF] text-[#2563EB]'
                          : 'border-[#E2E8F0] bg-[#FFFFFF] text-[#0F172A]'
                      }`}
                    >
                      {APPROVAL_STATUS_LABEL[a.status]}
                    </span>
                  </td>
                  <td className="px-4 py-3 text-right">
                    <Link
                      to={`/buyer/approvals/${a.id}`}
                      className="whitespace-nowrap text-xs font-medium text-[#2563EB] hover:underline"
                    >
                      {a.status === 'PENDING' ? 'Xem & Duyệt' : 'Chi tiết'}
                    </Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
