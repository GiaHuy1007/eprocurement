import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { Lock, UploadCloud } from 'lucide-react';
import { createBuyerRfq, getBuyerRfqDetail, updateBuyerRfq } from '../../api/buyerRfqApi';
import { ApiClientError, apiUploadFile } from '../../api/client';

const INPUT_CLASS =
  'mt-1.5 w-full rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3.5 py-2.5 text-sm text-[#0F172A] placeholder:text-[#64748B]/70 focus:border-[#2563EB] focus:outline-none focus:ring-2 focus:ring-[#2563EB]/20';

function toLocalDateTimeInput(iso: string): string {
  const date = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(
    date.getHours(),
  )}:${pad(date.getMinutes())}`;
}

function defaultDeadlineInput(): string {
  const date = new Date(Date.now() + 7 * 24 * 60 * 60 * 1000);
  date.setHours(17, 0, 0, 0);
  return toLocalDateTimeInput(date.toISOString());
}

export default function BuyerRfqCreatePage() {
  const { rfqId } = useParams();
  const isEdit = Boolean(rfqId);
  const navigate = useNavigate();

  const [title, setTitle] = useState('');
  const [itemName, setItemName] = useState('');
  const [specifications, setSpecifications] = useState('');
  const [quantity, setQuantity] = useState('500');
  const [unit, setUnit] = useState('thùng');
  const [deliveryLocation, setDeliveryLocation] = useState('');
  const [deliveryDeadline, setDeliveryDeadline] = useState('');
  const [quotationDeadline, setQuotationDeadline] = useState(defaultDeadlineInput);
  const [terms, setTerms] = useState('');
  const [targetBudget, setTargetBudget] = useState('');
  const [showBudgetToSupplier, setShowBudgetToSupplier] = useState(false);
  const [specFile, setSpecFile] = useState<File | null>(null);

  const [loading, setLoading] = useState(isEdit);
  const [submitting, setSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    if (!rfqId) return;
    let active = true;
    setLoading(true);
    getBuyerRfqDetail(Number(rfqId))
      .then((rfq) => {
        if (!active) return;
        if (rfq.status !== 'DRAFT') {
          setErrorMsg('Chỉ có thể chỉnh sửa RFQ khi còn ở trạng thái Nháp (DRAFT).');
          return;
        }
        setTitle(rfq.title);
        setItemName(rfq.itemName);
        setSpecifications(rfq.specifications ?? '');
        setQuantity(String(rfq.quantity));
        setUnit(rfq.unit);
        setDeliveryLocation(rfq.deliveryLocation);
        setDeliveryDeadline(rfq.deliveryDeadline ?? '');
        setQuotationDeadline(toLocalDateTimeInput(rfq.quotationDeadline));
        setTerms(rfq.terms ?? '');
        setTargetBudget(rfq.targetBudget !== null ? String(rfq.targetBudget) : '');
        setShowBudgetToSupplier(rfq.showBudgetToSupplier);
      })
      .catch((err) => {
        if (active) {
          setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải RFQ.');
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [rfqId]);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setSubmitting(true);
    setErrorMsg(null);
    try {
      const parsedBudget = targetBudget.trim() ? Number(targetBudget) : null;
      const payload = {
        title,
        itemName,
        specifications: specifications || undefined,
        quantity: Number(quantity),
        unit,
        deliveryLocation,
        deliveryDeadline: deliveryDeadline || undefined,
        quotationDeadline: new Date(quotationDeadline).toISOString(),
        terms: terms || undefined,
        targetBudget: parsedBudget,
        showBudgetToSupplier,
      };
      const saved = isEdit
        ? await updateBuyerRfq(Number(rfqId), payload)
        : await createBuyerRfq(payload);

      if (specFile) {
        await apiUploadFile('RFQ_DOC', saved.id, specFile);
      }
      navigate(`/buyer/rfqs/${saved.id}`, { replace: true });
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể lưu yêu cầu mua hàng.');
    } finally {
      setSubmitting(false);
    }
  }

  if (loading) {
    return <p className="py-10 text-sm text-[#64748B]">Đang tải bản nháp RFQ...</p>;
  }

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div>
        <p className="text-xs text-[#64748B]">
          <Link to="/buyer/rfqs" className="hover:text-[#0F172A]">
            Yêu cầu &amp; RFQ
          </Link>{' '}
          / {isEdit ? 'Chỉnh sửa bản nháp' : 'Tạo mới'}
        </p>
        <h1 className="mt-1 text-2xl font-bold tracking-tight text-[#0F172A]">
          {isEdit ? 'Chỉnh sửa yêu cầu mua hàng (DRAFT)' : 'Tạo yêu cầu mua hàng / RFQ mới'}
        </h1>
        <p className="mt-1 text-sm text-[#64748B]">
          Lưu ở trạng thái Nháp (PR) trước khi chọn nhà cung cấp và phát hành RFQ riêng tư.
        </p>
      </div>

      {errorMsg && (
        <div
          role="alert"
          className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-3 text-sm text-[#0F172A]"
        >
          {errorMsg}
        </div>
      )}

      <form
        onSubmit={handleSubmit}
        className="space-y-6 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6 sm:p-8"
      >
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div className="sm:col-span-2">
            <label htmlFor="rfq-title" className="block text-xs font-medium text-[#0F172A]">
              Tiêu đề yêu cầu *
            </label>
            <input
              id="rfq-title"
              type="text"
              required
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="Ví dụ: Mua 500 thùng carton 5 lớp sóng BC"
              className={INPUT_CLASS}
            />
          </div>

          <div className="sm:col-span-2">
            <label htmlFor="rfq-item" className="block text-xs font-medium text-[#0F172A]">
              Tên hàng hóa / dịch vụ *
            </label>
            <input
              id="rfq-item"
              type="text"
              required
              value={itemName}
              onChange={(e) => setItemName(e.target.value)}
              placeholder="Thùng carton 5 lớp sóng BC"
              className={INPUT_CLASS}
            />
          </div>

          <div className="sm:col-span-2">
            <label htmlFor="rfq-specs" className="block text-xs font-medium text-[#0F172A]">
              Quy cách kỹ thuật
            </label>
            <textarea
              id="rfq-specs"
              rows={3}
              value={specifications}
              onChange={(e) => setSpecifications(e.target.value)}
              placeholder="Kích thước 60 × 40 × 40 cm, giấy kraft nâu, in 1 màu đen..."
              className={INPUT_CLASS}
            />
          </div>

          <div>
            <label htmlFor="rfq-qty" className="block text-xs font-medium text-[#0F172A]">
              Số lượng *
            </label>
            <input
              id="rfq-qty"
              type="number"
              min={1}
              required
              value={quantity}
              onChange={(e) => setQuantity(e.target.value)}
              className={`${INPUT_CLASS} tabular-nums`}
            />
          </div>

          <div>
            <label htmlFor="rfq-unit" className="block text-xs font-medium text-[#0F172A]">
              Đơn vị tính *
            </label>
            <input
              id="rfq-unit"
              type="text"
              required
              value={unit}
              onChange={(e) => setUnit(e.target.value)}
              placeholder="thùng, cái, kg..."
              className={INPUT_CLASS}
            />
          </div>

          <div className="sm:col-span-2">
            <label htmlFor="rfq-location" className="block text-xs font-medium text-[#0F172A]">
              Địa điểm giao hàng *
            </label>
            <input
              id="rfq-location"
              type="text"
              required
              value={deliveryLocation}
              onChange={(e) => setDeliveryLocation(e.target.value)}
              placeholder="Khu công nghiệp Tân Bình, TP.HCM"
              className={INPUT_CLASS}
            />
          </div>

          <div>
            <label htmlFor="rfq-quote-deadline" className="block text-xs font-medium text-[#0F172A]">
              Thời hạn nhận báo giá *
            </label>
            <input
              id="rfq-quote-deadline"
              type="datetime-local"
              required
              value={quotationDeadline}
              onChange={(e) => setQuotationDeadline(e.target.value)}
              className={`${INPUT_CLASS} tabular-nums`}
            />
          </div>

          <div>
            <label htmlFor="rfq-delivery-deadline" className="block text-xs font-medium text-[#0F172A]">
              Ngày giao hàng dự kiến
            </label>
            <input
              id="rfq-delivery-deadline"
              type="date"
              value={deliveryDeadline}
              onChange={(e) => setDeliveryDeadline(e.target.value)}
              className={`${INPUT_CLASS} tabular-nums`}
            />
          </div>

          <div className="sm:col-span-2">
            <label htmlFor="rfq-terms" className="block text-xs font-medium text-[#0F172A]">
              Điều khoản &amp; điều kiện liên quan
            </label>
            <textarea
              id="rfq-terms"
              rows={2}
              value={terms}
              onChange={(e) => setTerms(e.target.value)}
              placeholder="Ví dụ: Công nợ 30 ngày, bao gồm chi phí vận chuyển tận kho..."
              className={INPUT_CLASS}
            />
          </div>
        </div>

        <div className="space-y-3 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] p-4">
          <div className="flex items-center gap-2 text-xs font-semibold text-[#0F172A]">
            <Lock className="h-4 w-4 text-[#2563EB]" aria-hidden="true" />
            Ngân sách / giá mục tiêu nội bộ (mặc định ẩn với Supplier)
          </div>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 sm:items-end">
            <div>
              <label htmlFor="rfq-budget" className="block text-xs font-medium text-[#64748B]">
                Tổng ngân sách dự kiến (VNĐ, tùy chọn)
              </label>
              <input
                id="rfq-budget"
                type="number"
                min={0}
                step="1000"
                value={targetBudget}
                onChange={(e) => setTargetBudget(e.target.value)}
                placeholder="Ví dụ: 10000000"
                className={`${INPUT_CLASS} tabular-nums`}
              />
            </div>

            <label className="flex cursor-pointer items-center gap-2 pb-2.5 text-xs text-[#0F172A]">
              <input
                type="checkbox"
                checked={showBudgetToSupplier}
                onChange={(e) => setShowBudgetToSupplier(e.target.checked)}
                className="h-4 w-4 rounded border-[#E2E8F0] accent-[#2563EB]"
              />
              Cho phép Supplier nhìn thấy ngân sách mục tiêu
            </label>
          </div>
        </div>

        <div>
          <label htmlFor="rfq-doc" className="block text-xs font-medium text-[#0F172A]">
            Tài liệu quy cách đính kèm (PDF/PNG/JPG/XLSX, ≤ 5MB, tùy chọn)
          </label>
          <label
            htmlFor="rfq-doc"
            className="mt-1.5 flex cursor-pointer items-center justify-center gap-2 rounded-lg border border-dashed border-[#E2E8F0] bg-[#F8FAFC] px-4 py-4 text-xs font-medium text-[#0F172A] hover:border-[#2563EB]"
          >
            <UploadCloud className="h-4 w-4 text-[#64748B]" aria-hidden="true" />
            <span>{specFile ? specFile.name : 'Chọn tài liệu đính kèm (chỉ Supplier được mời mới tải được)'}</span>
            <input
              id="rfq-doc"
              type="file"
              accept=".pdf,.png,.jpg,.jpeg,.xlsx"
              className="sr-only"
              onChange={(e) => setSpecFile(e.target.files?.[0] ?? null)}
            />
          </label>
        </div>

        <div className="flex flex-wrap items-center justify-end gap-3 border-t border-[#E2E8F0] pt-5">
          <Link
            to={isEdit ? `/buyer/rfqs/${rfqId}` : '/buyer/rfqs'}
            className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-2.5 text-sm font-medium text-[#0F172A] hover:bg-[#F8FAFC]"
          >
            Hủy
          </Link>
          <button
            type="submit"
            disabled={submitting}
            className="rounded-lg bg-[#2563EB] px-5 py-2.5 text-sm font-medium text-white hover:bg-[#1D4ED8] disabled:opacity-60"
          >
            {submitting
              ? 'Đang lưu...'
              : isEdit
                ? 'Cập nhật bản nháp'
                : 'Lưu nháp & Chọn nhà cung cấp'}
          </button>
        </div>
      </form>
    </div>
  );
}
