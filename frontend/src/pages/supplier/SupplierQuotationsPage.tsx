import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Download } from 'lucide-react';
import { ApiClientError, apiDownloadFile } from '../../api/client';
import { listMyQuotations } from '../../api/supplierQuotationApi';
import {
  QUOTATION_STATUS_LABEL,
  type QuotationStatus,
  type SupplierQuotation,
} from '../../types/supplierQuotation';

const FILTER_OPTIONS: { value: '' | QuotationStatus; label: string }[] = [
  { value: '', label: 'Tất cả' },
  { value: 'SUBMITTED', label: 'Đã gửi' },
  { value: 'UNDER_REVIEW', label: 'Đang xem xét' },
  { value: 'SELECTED', label: 'Được chọn' },
  { value: 'NOT_SELECTED', label: 'Không được chọn' },
];

export default function SupplierQuotationsPage() {
  const [quotations, setQuotations] = useState<SupplierQuotation[]>([]);
  const [filterStatus, setFilterStatus] = useState<'' | QuotationStatus>('');
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    listMyQuotations()
      .then((data) => {
        if (!cancelled) setQuotations(data);
      })
      .catch((err) => {
        if (!cancelled) {
          setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải lịch sử báo giá.');
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  async function handleDownload(fileId: number, filename: string) {
    setErrorMsg(null);
    try {
      await apiDownloadFile(fileId, filename);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải tài liệu.');
    }
  }

  const filtered = filterStatus
    ? quotations.filter((q) => q.status === filterStatus)
    : quotations;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-[#0F172A]">Báo giá của tôi</h1>
          <p className="mt-1 text-sm text-[#64748B]">
            Theo dõi lịch sử và trạng thái các báo giá doanh nghiệp của bạn đã gửi.
          </p>
        </div>
        <Link
          to="/supplier/rfqs"
          className="rounded-lg bg-[#2563EB] px-4 py-2 text-sm font-medium text-white hover:bg-[#1D4ED8]"
        >
          Xem RFQ được mời
        </Link>
      </div>

      <div className="flex flex-wrap items-center gap-2">
        {FILTER_OPTIONS.map((opt) => {
          const active = filterStatus === opt.value;
          return (
            <button
              key={opt.value || 'ALL'}
              type="button"
              onClick={() => setFilterStatus(opt.value)}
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
        <p className="py-10 text-sm text-[#64748B]">Đang tải lịch sử báo giá...</p>
      ) : filtered.length === 0 ? (
        <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-8 text-center">
          <p className="text-sm font-medium text-[#0F172A]">
            {quotations.length === 0
              ? 'Bạn chưa gửi báo giá nào.'
              : 'Không có báo giá phù hợp bộ lọc hiện tại.'}
          </p>
          {quotations.length === 0 && (
            <Link
              to="/supplier/rfqs"
              className="mt-4 inline-flex rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-2 text-xs font-medium text-[#0F172A] hover:bg-[#F8FAFC]"
            >
              Đi tới danh sách RFQ được mời
            </Link>
          )}
        </div>
      ) : (
        <div className="overflow-x-auto rounded-lg border border-[#E2E8F0] bg-[#FFFFFF]">
          <table className="min-w-full divide-y divide-[#E2E8F0] text-sm">
            <thead className="bg-[#F8FAFC] text-left text-xs font-medium text-[#64748B]">
              <tr>
                <th className="px-4 py-3">RFQ</th>
                <th className="px-4 py-3">Bên mua</th>
                <th className="px-4 py-3 text-right">Tổng giá</th>
                <th className="px-4 py-3 text-right">Giao hàng</th>
                <th className="px-4 py-3">Hiệu lực</th>
                <th className="px-4 py-3">Tài liệu</th>
                <th className="px-4 py-3">Trạng thái</th>
                <th className="px-4 py-3 text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#E2E8F0]">
              {filtered.map((q) => (
                <tr key={q.id} className="hover:bg-[#F8FAFC]/60">
                  <td className="px-4 py-3">
                    <p className="font-semibold tabular-nums text-[#0F172A]">{q.rfqCode}</p>
                    <p className="max-w-xs truncate text-xs text-[#64748B]">{q.rfqTitle}</p>
                  </td>
                  <td className="px-4 py-3 text-[#0F172A]">{q.buyerOrgName}</td>
                  <td className="px-4 py-3 text-right font-semibold tabular-nums text-[#0F172A]">
                    {q.totalPrice.toLocaleString('vi-VN')} đ
                  </td>
                  <td className="px-4 py-3 text-right tabular-nums text-[#0F172A]">
                    {q.deliveryDays} ngày
                  </td>
                  <td className="px-4 py-3 tabular-nums text-[#64748B]">{q.validUntil}</td>
                  <td className="px-4 py-3">
                    {q.attachments.length === 0 ? (
                      <span className="text-xs text-[#64748B]">—</span>
                    ) : (
                      <div className="flex flex-col gap-1">
                        {q.attachments.map((doc) => (
                          <button
                            key={doc.id}
                            type="button"
                            onClick={() => void handleDownload(doc.id, doc.originalFilename)}
                            className="inline-flex max-w-[160px] items-center gap-1 truncate text-xs font-medium text-[#2563EB] hover:underline"
                          >
                            <Download className="h-3 w-3 shrink-0" aria-hidden="true" />
                            <span className="truncate">{doc.originalFilename}</span>
                          </button>
                        ))}
                      </div>
                    )}
                  </td>
                  <td className="px-4 py-3">
                    <span
                      className={`whitespace-nowrap rounded-full border px-2.5 py-0.5 text-xs font-medium ${
                        q.status === 'SELECTED'
                          ? 'border-[#BFDBFE] bg-[#EFF6FF] text-[#2563EB]'
                          : 'border-[#E2E8F0] bg-[#FFFFFF] text-[#0F172A]'
                      }`}
                    >
                      {QUOTATION_STATUS_LABEL[q.status]}
                    </span>
                  </td>
                  <td className="px-4 py-3 text-right">
                    <Link
                      to={`/supplier/rfqs?rfqId=${q.rfqId}`}
                      className="whitespace-nowrap text-xs font-medium text-[#2563EB] hover:underline"
                    >
                      Xem RFQ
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
