import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Lock, Plus, Search } from 'lucide-react';
import { listBuyerRfqs } from '../../api/buyerRfqApi';
import { ApiClientError } from '../../api/client';
import { RFQ_STATUS_LABEL, type BuyerRfqSummary, type RfqStatus } from '../../types/rfq';

const STATUS_FILTERS: Array<{ value: '' | RfqStatus; label: string }> = [
  { value: '', label: 'Tất cả' },
  { value: 'DRAFT', label: 'Nháp (PR)' },
  { value: 'OPEN', label: 'Đang mở' },
  { value: 'EVALUATING', label: 'Đang đánh giá' },
  { value: 'PENDING_APPROVAL', label: 'Chờ duyệt' },
  { value: 'PO_ISSUED', label: 'Đã phát hành PO' },
  { value: 'CANCELLED', label: 'Đã hủy' },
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
    });
  } catch {
    return iso;
  }
}

export default function BuyerRfqListPage() {
  const [rfqs, setRfqs] = useState<BuyerRfqSummary[]>([]);
  const [statusFilter, setStatusFilter] = useState<'' | RfqStatus>('');
  const [searchInput, setSearchInput] = useState('');
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadRfqs = useCallback(async () => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const data = await listBuyerRfqs({
        status: statusFilter || undefined,
        q: searchInput.trim() || undefined,
      });
      setRfqs(data);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải danh sách RFQ.');
    } finally {
      setLoading(false);
    }
  }, [statusFilter, searchInput]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadRfqs();
    }, 180);
    return () => window.clearTimeout(timer);
  }, [loadRfqs]);

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-[#0F172A]">Yêu cầu &amp; RFQ</h1>
          <p className="mt-1 text-sm text-[#64748B]">
            Mỗi RFQ mặc định ở chế độ riêng tư — chỉ các nhà cung cấp được mời mới xem được chi tiết.
          </p>
        </div>

        <Link
          to="/buyer/rfqs/new"
          className="inline-flex shrink-0 items-center justify-center gap-2 rounded-lg bg-[#2563EB] px-4 py-2.5 text-sm font-medium text-white hover:bg-[#1D4ED8]"
        >
          <Plus className="h-4 w-4" aria-hidden="true" />
          Tạo yêu cầu / RFQ
        </Link>
      </div>

      <div className="flex flex-col gap-3 xl:flex-row xl:items-center xl:justify-between">
        <div className="relative w-full sm:min-w-[260px] xl:max-w-sm">
          <Search
            className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#64748B]"
            aria-hidden="true"
          />
          <input
            type="search"
            value={searchInput}
            onChange={(e) => setSearchInput(e.target.value)}
            placeholder="Tìm mã RFQ, tiêu đề, mặt hàng..."
            aria-label="Tìm RFQ"
            className="w-full rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] py-2 pl-9 pr-3 text-sm text-[#0F172A] focus:border-[#2563EB] focus:outline-none focus:ring-2 focus:ring-[#2563EB]/20"
          />
        </div>

        <div
          className="flex flex-wrap items-center gap-1 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-1"
          role="tablist"
          aria-label="Lọc trạng thái RFQ"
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
                <th className="px-5 py-3">Mã / Yêu cầu</th>
                <th className="px-4 py-3">Số lượng</th>
                <th className="px-4 py-3">Hạn báo giá</th>
                <th className="px-4 py-3 text-right">Đã mời / Báo giá</th>
                <th className="px-5 py-3 text-right">Trạng thái</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#E2E8F0]">
              {loading ? (
                <tr>
                  <td colSpan={5} className="px-5 py-8 text-center text-sm text-[#64748B]">
                    Đang tải danh sách RFQ...
                  </td>
                </tr>
              ) : rfqs.length === 0 ? (
                <tr>
                  <td colSpan={5} className="px-5 py-10 text-center text-sm text-[#64748B]">
                    Chưa có yêu cầu mua hàng / RFQ nào. Hãy bấm{' '}
                    <Link to="/buyer/rfqs/new" className="font-medium text-[#2563EB] hover:underline">
                      Tạo yêu cầu / RFQ
                    </Link>{' '}
                    để bắt đầu.
                  </td>
                </tr>
              ) : (
                rfqs.map((rfq) => (
                  <tr key={rfq.id} className="hover:bg-[#F8FAFC]">
                    <td className="px-5 py-3.5">
                      <Link
                        to={`/buyer/rfqs/${rfq.id}`}
                        className="font-semibold text-[#0F172A] hover:text-[#2563EB]"
                      >
                        {rfq.code} — {rfq.title}
                      </Link>
                      <p className="mt-0.5 flex items-center gap-1.5 text-xs text-[#64748B]">
                        <Lock className="h-3 w-3" aria-hidden="true" />
                        <span>Riêng tư</span>
                        <span>·</span>
                        <span>{rfq.itemName}</span>
                        {rfq.isDemoData && <span>· Dữ liệu demo</span>}
                      </p>
                    </td>
                    <td className="whitespace-nowrap px-4 py-3.5 tabular-nums text-[#0F172A]">
                      {rfq.quantity.toLocaleString('vi-VN')} {rfq.unit}
                    </td>
                    <td className="whitespace-nowrap px-4 py-3.5 text-xs tabular-nums text-[#64748B]">
                      {formatDateTime(rfq.quotationDeadline)}
                    </td>
                    <td className="whitespace-nowrap px-4 py-3.5 text-right text-xs font-medium tabular-nums text-[#0F172A]">
                      {rfq.invitedCount} / {rfq.quotedCount}
                    </td>
                    <td className="px-5 py-3.5 text-right">
                      <span
                        className={`inline-flex whitespace-nowrap rounded-full border px-2.5 py-0.5 text-xs font-medium ${
                          rfq.status === 'OPEN'
                            ? 'border-[#BFDBFE] bg-[#EFF6FF] text-[#2563EB]'
                            : 'border-[#E2E8F0] bg-[#F8FAFC] text-[#0F172A]'
                        }`}
                      >
                        {RFQ_STATUS_LABEL[rfq.status]}
                      </span>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
