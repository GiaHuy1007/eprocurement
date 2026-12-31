import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { Star } from 'lucide-react';
import { ApiClientError } from '../../api/client';
import { getBuyerPoDetail, submitPoReview } from '../../api/poApi';
import { PO_STATUS_LABEL, PO_STEPS, type PurchaseOrder } from '../../types/po';

export default function BuyerPoDetailPage() {
  const { poId } = useParams();
  const id = Number(poId);

  const [po, setPo] = useState<PurchaseOrder | null>(null);
  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState('');
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadPo = useCallback(async () => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const data = await getBuyerPoDetail(id);
      setPo(data);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải thông tin PO.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    void loadPo();
  }, [loadPo]);

  async function handleSubmitReview(e: FormEvent) {
    e.preventDefault();
    if (!po) return;
    setSubmitting(true);
    setFeedback(null);
    setErrorMsg(null);
    try {
      const updated = await submitPoReview(po.id, {
        rating,
        comment: comment.trim() || undefined,
      });
      setPo(updated);
      setComment('');
      setFeedback('Đã gửi đánh giá nhà cung cấp. Điểm uy tín đã được cập nhật vào Danh bạ NCC.');
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể gửi đánh giá.');
    } finally {
      setSubmitting(false);
    }
  }

  if (loading) {
    return <p className="py-10 text-sm text-[#64748B]">Đang tải chi tiết đơn đặt hàng...</p>;
  }

  if (!po) {
    return (
      <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6 text-sm text-[#0F172A]">
        {errorMsg ?? 'Không tìm thấy đơn đặt hàng (PO).'}
      </div>
    );
  }

  const currentIdx = PO_STEPS.findIndex((s) => s.status === po.status);

  return (
    <div className="space-y-6">
      <div>
        <p className="text-xs text-[#64748B]">
          <Link to="/buyer/pos" className="hover:text-[#0F172A]">
            Đơn đặt hàng (PO)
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
        <h2 className="text-sm font-semibold text-[#0F172A]">Thông tin đơn đặt hàng</h2>
        <dl className="mt-4 grid grid-cols-1 gap-x-6 gap-y-4 text-sm sm:grid-cols-2 lg:grid-cols-3">
          <div>
            <dt className="text-xs text-[#64748B]">RFQ liên kết</dt>
            <dd className="mt-0.5">
              <Link
                to={`/buyer/rfqs/${po.rfqId}`}
                className="font-medium tabular-nums text-[#2563EB] hover:underline"
              >
                {po.rfqCode} — {po.rfqTitle}
              </Link>
            </dd>
          </div>
          <div>
            <dt className="text-xs text-[#64748B]">Nhà cung cấp</dt>
            <dd className="mt-0.5 font-semibold text-[#0F172A]">
              {po.supplierOrgName} (MST {po.supplierTaxCode})
            </dd>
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
          <div>
            <dt className="text-xs text-[#64748B]">Người phát hành</dt>
            <dd className="mt-0.5 font-medium text-[#0F172A]">{po.issuedByName}</dd>
          </div>
        </dl>
      </section>

      <section className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6">
        <h2 className="text-sm font-semibold text-[#0F172A]">Đánh giá nhà cung cấp</h2>
        {po.review ? (
          <div className="mt-3 space-y-2 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] p-4">
            <div className="flex items-center gap-1.5 text-sm font-semibold tabular-nums text-[#0F172A]">
              <Star className="h-4 w-4 text-[#2563EB]" aria-hidden="true" />
              {po.review.rating}/5 sao
            </div>
            {po.review.comment && (
              <p className="text-sm text-[#0F172A]">{po.review.comment}</p>
            )}
          </div>
        ) : po.canReview ? (
          <form onSubmit={handleSubmitReview} className="mt-4 space-y-4">
            <div>
              <span className="block text-xs font-medium text-[#0F172A]">Điểm đánh giá (1–5)</span>
              <div className="mt-2 flex flex-wrap items-center gap-2">
                {[1, 2, 3, 4, 5].map((value) => (
                  <button
                    key={value}
                    type="button"
                    onClick={() => setRating(value)}
                    className={`inline-flex items-center gap-1 rounded-lg border px-3 py-1.5 text-sm font-medium tabular-nums transition-colors ${
                      rating === value
                        ? 'border-[#2563EB] bg-[#EFF6FF] text-[#2563EB]'
                        : 'border-[#E2E8F0] bg-[#FFFFFF] text-[#0F172A] hover:bg-[#F8FAFC]'
                    }`}
                  >
                    <Star className="h-3.5 w-3.5" aria-hidden="true" />
                    {value}
                  </button>
                ))}
              </div>
            </div>
            <div>
              <label htmlFor="po-review-comment" className="block text-xs font-medium text-[#0F172A]">
                Nhận xét chất lượng &amp; tiến độ giao hàng
              </label>
              <textarea
                id="po-review-comment"
                rows={3}
                maxLength={2000}
                value={comment}
                onChange={(e) => setComment(e.target.value)}
                placeholder="Ví dụ: Giao đúng tiến độ, hàng hóa đạt quy cách..."
                className="mt-1.5 w-full rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3.5 py-2.5 text-sm text-[#0F172A] placeholder:text-[#64748B]/70 focus:border-[#2563EB] focus:outline-none focus:ring-2 focus:ring-[#2563EB]/20"
              />
            </div>
            <div className="flex justify-end">
              <button
                type="submit"
                disabled={submitting}
                className="rounded-lg bg-[#2563EB] px-5 py-2.5 text-sm font-medium text-white hover:bg-[#1D4ED8] disabled:opacity-60"
              >
                {submitting ? 'Đang gửi...' : 'Gửi đánh giá NCC'}
              </button>
            </div>
          </form>
        ) : (
          <p className="mt-3 text-sm text-[#64748B]">
            Bạn có thể đánh giá nhà cung cấp sau khi đơn hàng được cập nhật sang trạng thái Hoàn tất.
          </p>
        )}
      </section>
    </div>
  );
}
