import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { Star } from 'lucide-react';
import { ApiClientError } from '../../api/client';
import { getSupplierPoDetail, updateSupplierPoStatus } from '../../api/poApi';
import { PO_STATUS_LABEL, PO_STEPS, type PoStatus, type PurchaseOrder } from '../../types/po';

const NEXT_ACTION: Partial<Record<PoStatus, { nextStatus: PoStatus; label: string }>> = {
  ISSUED: { nextStatus: 'CONFIRMED', label: 'Xác nhận đơn hàng' },
  CONFIRMED: { nextStatus: 'DELIVERING', label: 'Bắt đầu giao hàng' },
  DELIVERING: { nextStatus: 'COMPLETED', label: 'Xác nhận hoàn tất' },
};

export default function SupplierPoDetailPage() {
  const { poId } = useParams();
  const id = Number(poId);

  const [po, setPo] = useState<PurchaseOrder | null>(null);
  const [loading, setLoading] = useState(true);
  const [updating, setUpdating] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadPo = useCallback(async () => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const data = await getSupplierPoDetail(id);
      setPo(data);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải thông tin đơn hàng.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    void loadPo();
  }, [loadPo]);

  async function handleAdvance(nextStatus: PoStatus) {
    if (!po) return;
    setUpdating(true);
    setFeedback(null);
    setErrorMsg(null);
    try {
      const updated = await updateSupplierPoStatus(po.id, nextStatus);
      setPo(updated);
      setFeedback(`Đã cập nhật trạng thái đơn hàng sang: ${PO_STATUS_LABEL[updated.status]}.`);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể cập nhật trạng thái đơn hàng.');
    } finally {
      setUpdating(false);
    }
  }

  if (loading) {
    return <p className="py-10 text-sm text-[#64748B]">Đang tải chi tiết đơn hàng...</p>;
  }

  if (!po) {
    return (
      <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6 text-sm text-[#0F172A]">
        {errorMsg ?? 'Không tìm thấy đơn đặt hàng (PO).'}
      </div>
    );
  }

  const currentIdx = PO_STEPS.findIndex((s) => s.status === po.status);
  const action = NEXT_ACTION[po.status];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <p className="text-xs text-[#64748B]">
            <Link to="/supplier/pos" className="hover:text-[#0F172A]">
              PO nhận được
            </Link>{' '}
            / {po.poNumber}
          </p>
          <div className="mt-1 flex flex-wrap items-center gap-3">
            <h1 className="text-2xl font-bold tracking-tight tabular-nums text-[#0F172A]">
              {po.poNumber}
            </h1>
            <span
              className={`whitespace-nowrap rounded-full border px-2.5 py-0.5 text-xs font-medium ${
                po.status === 'COMPLETED'
                  ? 'border-[#BFDBFE] bg-[#EFF6FF] text-[#2563EB]'
                  : 'border-[#E2E8F0] bg-[#FFFFFF] text-[#0F172A]'
              }`}
            >
              {PO_STATUS_LABEL[po.status]}
            </span>
          </div>
        </div>

        {action && (
          <button
            type="button"
            disabled={updating}
            onClick={() => void handleAdvance(action.nextStatus)}
            className="rounded-lg bg-[#2563EB] px-5 py-2.5 text-sm font-medium text-white hover:bg-[#1D4ED8] disabled:opacity-60"
          >
            {updating ? 'Đang cập nhật...' : action.label}
          </button>
        )}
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

      <section className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6">
        <h2 className="text-sm font-semibold text-[#0F172A]">Tiến độ thực hiện đơn hàng</h2>
        <div className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-4">
          {PO_STEPS.map((step, idx) => {
            const done = currentIdx >= idx;
            return (
              <div
                key={step.status}
                className={`rounded-lg border px-3.5 py-3 text-center text-xs font-medium ${
                  done
                    ? 'border-[#2563EB] bg-[#EFF6FF] text-[#2563EB]'
                    : 'border-[#E2E8F0] bg-[#F8FAFC] text-[#64748B]'
                }`}
              >
                <p className="tabular-nums">Bước {idx + 1}</p>
                <p className="mt-0.5 font-semibold">{step.label}</p>
              </div>
            );
          })}
        </div>
      </section>

      <section className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6">
        <h2 className="text-sm font-semibold text-[#0F172A]">Thông tin đơn hàng từ Buyer</h2>
        <dl className="mt-4 grid grid-cols-1 gap-x-6 gap-y-4 text-sm sm:grid-cols-2 lg:grid-cols-3">
          <div>
            <dt className="text-xs text-[#64748B]">Bên mua</dt>
            <dd className="mt-0.5 font-semibold text-[#0F172A]">{po.buyerOrgName}</dd>
          </div>
          <div>
            <dt className="text-xs text-[#64748B]">Mã RFQ</dt>
            <dd className="mt-0.5 font-medium tabular-nums text-[#0F172A]">{po.rfqCode}</dd>
          </div>
          <div>
            <dt className="text-xs text-[#64748B]">Tổng giá trị PO</dt>
            <dd className="mt-0.5 text-lg font-bold tabular-nums text-[#0F172A]">
              {po.totalAmount.toLocaleString('vi-VN')} đ
            </dd>
          </div>
          <div>
            <dt className="text-xs text-[#64748B]">Hàng hóa / Số lượng</dt>
            <dd className="mt-0.5 font-medium text-[#0F172A]">
              {po.itemName} ({po.quantity.toLocaleString('vi-VN')} {po.unit})
            </dd>
          </div>
          <div>
            <dt className="text-xs text-[#64748B]">Địa điểm giao hàng</dt>
            <dd className="mt-0.5 font-medium text-[#0F172A]">{po.deliveryLocation}</dd>
          </div>
          <div>
            <dt className="text-xs text-[#64748B]">Dự kiến giao hàng</dt>
            <dd className="mt-0.5 font-medium tabular-nums text-[#0F172A]">
              {po.expectedDeliveryDate ?? '—'}
            </dd>
          </div>
          <div>
            <dt className="text-xs text-[#64748B]">Điều khoản thanh toán</dt>
            <dd className="mt-0.5 font-medium text-[#0F172A]">{po.paymentTerms ?? '—'}</dd>
          </div>
        </dl>
      </section>

      {po.review && (
        <section className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6">
          <h2 className="text-sm font-semibold text-[#0F172A]">Đánh giá từ Buyer</h2>
          <div className="mt-3 space-y-2 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] p-4">
            <div className="flex items-center gap-1.5 text-sm font-semibold tabular-nums text-[#0F172A]">
              <Star className="h-4 w-4 text-[#2563EB]" aria-hidden="true" />
              {po.review.rating}/5 sao
            </div>
            {po.review.comment && <p className="text-sm text-[#0F172A]">{po.review.comment}</p>}
          </div>
        </section>
      )}
    </div>
  );
}
