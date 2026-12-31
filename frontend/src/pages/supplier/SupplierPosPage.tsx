import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ApiClientError } from '../../api/client';
import { listSupplierPos } from '../../api/poApi';
import { PO_STATUS_LABEL, type PoStatus, type PurchaseOrder } from '../../types/po';

const FILTER_OPTIONS: { value: '' | PoStatus; label: string }[] = [
  { value: '', label: 'Tất cả' },
  { value: 'ISSUED', label: 'Mới phát hành' },
  { value: 'CONFIRMED', label: 'Đã xác nhận' },
  { value: 'DELIVERING', label: 'Đang giao hàng' },
  { value: 'COMPLETED', label: 'Hoàn tất' },
];

export default function SupplierPosPage() {
  const [pos, setPos] = useState<PurchaseOrder[]>([]);
  const [statusFilter, setStatusFilter] = useState<'' | PoStatus>('');
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setErrorMsg(null);
    listSupplierPos(statusFilter || undefined)
      .then((data) => {
        if (!cancelled) setPos(data);
      })
      .catch((err) => {
        if (!cancelled) {
          setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải danh sách PO nhận được.');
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
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-[#0F172A]">PO nhận được</h1>
        <p className="mt-1 text-sm text-[#64748B]">
          Danh sách các đơn đặt hàng doanh nghiệp của bạn đã trúng thầu và cập nhật tiến độ giao hàng.
        </p>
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
        <p className="py-10 text-sm text-[#64748B]">Đang tải danh sách đơn hàng...</p>
      ) : pos.length === 0 ? (
        <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-8 text-center">
          <p className="text-sm font-medium text-[#0F172A]">Chưa có đơn đặt hàng (PO) nào được phát hành cho bạn.</p>
        </div>
      ) : (
        <div className="overflow-x-auto rounded-lg border border-[#E2E8F0] bg-[#FFFFFF]">
          <table className="min-w-full divide-y divide-[#E2E8F0] text-sm">
            <thead className="bg-[#F8FAFC] text-left text-xs font-medium text-[#64748B]">
              <tr>
                <th className="px-4 py-3">Mã PO</th>
                <th className="px-4 py-3">Bên mua</th>
                <th className="px-4 py-3">Hàng hóa</th>
                <th className="px-4 py-3 text-right">Tổng giá trị</th>
                <th className="px-4 py-3">Dự kiến giao</th>
                <th className="px-4 py-3">Trạng thái</th>
                <th className="px-4 py-3 text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#E2E8F0]">
              {pos.map((po) => (
                <tr key={po.id} className="hover:bg-[#F8FAFC]/60">
                  <td className="px-4 py-3 font-semibold tabular-nums text-[#0F172A]">
                    {po.poNumber}
                  </td>
                  <td className="px-4 py-3 text-[#0F172A]">{po.buyerOrgName}</td>
                  <td className="px-4 py-3">
                    <p className="font-medium text-[#0F172A]">{po.itemName}</p>
                    <p className="text-xs tabular-nums text-[#64748B]">
                      {po.quantity.toLocaleString('vi-VN')} {po.unit}
                    </p>
                  </td>
                  <td className="px-4 py-3 text-right font-semibold tabular-nums text-[#0F172A]">
                    {po.totalAmount.toLocaleString('vi-VN')} đ
                  </td>
                  <td className="px-4 py-3 tabular-nums text-[#64748B]">
                    {po.expectedDeliveryDate ?? '—'}
                  </td>
                  <td className="px-4 py-3">
                    <span
                      className={`whitespace-nowrap rounded-full border px-2.5 py-0.5 text-xs font-medium ${
                        po.status === 'ISSUED' || po.status === 'COMPLETED'
                          ? 'border-[#BFDBFE] bg-[#EFF6FF] text-[#2563EB]'
                          : 'border-[#E2E8F0] bg-[#FFFFFF] text-[#0F172A]'
                      }`}
                    >
                      {PO_STATUS_LABEL[po.status]}
                    </span>
                  </td>
                  <td className="px-4 py-3 text-right">
                    <Link
                      to={`/supplier/pos/${po.id}`}
                      className="whitespace-nowrap text-xs font-medium text-[#2563EB] hover:underline"
                    >
                      Cập nhật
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
