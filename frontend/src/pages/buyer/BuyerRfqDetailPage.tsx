import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { Download, Lock, ReceiptText, Search, Send, UploadCloud } from 'lucide-react';
import {
  cancelBuyerRfq,
  getBuyerRfqDetail,
  inviteRfqSuppliers,
  publishBuyerRfq,
} from '../../api/buyerRfqApi';
import { ApiClientError, apiDownloadFile, apiUploadFile } from '../../api/client';
import { issueBuyerPo } from '../../api/poApi';
import { listBuyerSuppliers, listSupplierCategories } from '../../api/supplierDirectoryApi';
import { RFQ_STATUS_LABEL, type BuyerRfqDetail } from '../../types/rfq';
import type { BuyerSupplierSummary } from '../../types/supplierDirectory';
import BuyerRfqCompareTab from './BuyerRfqCompareTab';
import BuyerRfqMessagesTab from './BuyerRfqMessagesTab';

type TabKey = 'overview' | 'compare' | 'messages';

function formatCurrency(val: number | null): string {
  if (val === null) return 'Chưa thiết lập';
  return `${val.toLocaleString('vi-VN')} đ`;
}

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

export default function BuyerRfqDetailPage() {
  const { rfqId } = useParams();
  const navigate = useNavigate();
  const id = Number(rfqId);

  const [rfq, setRfq] = useState<BuyerRfqDetail | null>(null);
  const [suppliers, setSuppliers] = useState<BuyerSupplierSummary[]>([]);
  const [categories, setCategories] = useState<string[]>([]);
  const [supQuery, setSupQuery] = useState('');
  const [supCategory, setSupCategory] = useState('');
  const [selectedSupplierIds, setSelectedSupplierIds] = useState<number[]>([]);
  const [tab, setTab] = useState<TabKey>('overview');

  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadRfq = useCallback(async () => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const detail = await getBuyerRfqDetail(id);
      setRfq(detail);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải thông tin RFQ.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  const loadSuppliers = useCallback(async () => {
    try {
      const [list, cats] = await Promise.all([
        listBuyerSuppliers({
          category: supCategory || undefined,
          q: supQuery.trim() || undefined,
        }),
        listSupplierCategories(),
      ]);
      setSuppliers(list);
      setCategories(cats);
    } catch {
      // Errors surface via RFQ action area if needed.
    }
  }, [supCategory, supQuery]);

  useEffect(() => {
    void loadRfq();
  }, [loadRfq]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadSuppliers();
    }, 180);
    return () => window.clearTimeout(timer);
  }, [loadSuppliers]);

  function toggleSupplier(supplierId: number) {
    setSelectedSupplierIds((prev) =>
      prev.includes(supplierId) ? prev.filter((x) => x !== supplierId) : [...prev, supplierId],
    );
  }

  async function handlePublishOrInvite() {
    if (!rfq) return;
    if (selectedSupplierIds.length === 0) {
      setErrorMsg('Vui lòng chọn ít nhất 1 nhà cung cấp đã xác minh.');
      return;
    }
    setBusy(true);
    setFeedback(null);
    setErrorMsg(null);
    try {
      const updated =
        rfq.status === 'DRAFT'
          ? await publishBuyerRfq(rfq.id, selectedSupplierIds)
          : await inviteRfqSuppliers(rfq.id, selectedSupplierIds);
      setRfq(updated);
      setSelectedSupplierIds([]);
      setFeedback(
        rfq.status === 'DRAFT'
          ? `Đã phát hành ${updated.code} và gửi lời mời tới ${updated.invitations.length} nhà cung cấp.`
          : 'Đã gửi thêm lời mời báo giá tới các nhà cung cấp đã chọn.',
      );
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể thực hiện thao tác.');
    } finally {
      setBusy(false);
    }
  }

  async function handleIssuePo() {
    if (!rfq) return;
    setBusy(true);
    setErrorMsg(null);
    try {
      const po = await issueBuyerPo(rfq.id);
      navigate(`/buyer/pos/${po.id}`);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể phát hành PO.');
    } finally {
      setBusy(false);
    }
  }

  async function handleCancel() {
    if (!rfq) return;
    setBusy(true);
    setFeedback(null);
    setErrorMsg(null);
    try {
      const updated = await cancelBuyerRfq(rfq.id);
      setRfq(updated);
      setFeedback(`Đã hủy ${updated.code}.`);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể hủy RFQ.');
    } finally {
      setBusy(false);
    }
  }

  async function handleUploadDoc(file: File | null) {
    if (!file || !rfq) return;
    setUploading(true);
    setFeedback(null);
    setErrorMsg(null);
    try {
      await apiUploadFile('RFQ_DOC', rfq.id, file);
      await loadRfq();
      setFeedback('Đã đính kèm tài liệu RFQ.');
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải tài liệu lên.');
    } finally {
      setUploading(false);
    }
  }

  async function handleDownload(fileId: number, filename: string) {
    setErrorMsg(null);
    try {
      await apiDownloadFile(fileId, filename);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải tài liệu.');
    }
  }

  if (loading) {
    return <p className="py-10 text-sm text-[#64748B]">Đang tải chi tiết RFQ...</p>;
  }

  if (!rfq) {
    return (
      <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6 text-sm text-[#0F172A]">
        {errorMsg ?? 'Không tìm thấy RFQ.'}
      </div>
    );
  }

  const invitedIds = new Set(rfq.invitations.map((i) => i.supplierOrgId));
  const candidateSuppliers = suppliers.filter((s) => !invitedIds.has(s.id));
  const canInvite = rfq.status === 'DRAFT' || rfq.status === 'OPEN';

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 lg:flex-row lg:items-start lg:justify-between">
        <div>
          <p className="text-xs text-[#64748B]">
            <Link to="/buyer/rfqs" className="hover:text-[#0F172A]">
              Yêu cầu &amp; RFQ
            </Link>{' '}
            / {rfq.code}
          </p>
          <h1 className="mt-1 text-2xl font-bold tracking-tight text-[#0F172A]">
            {rfq.code} — {rfq.title}
          </h1>
          <div className="mt-2.5 flex flex-wrap items-center gap-2">
            <span className="inline-flex items-center gap-1 rounded-full border border-[#E2E8F0] bg-[#FFFFFF] px-2.5 py-0.5 text-xs font-medium text-[#0F172A]">
              <Lock className="h-3 w-3" aria-hidden="true" />
              {rfq.visibility === 'PRIVATE' ? 'Riêng tư' : 'Công khai'}
            </span>
            <span
              className={`rounded-full border px-2.5 py-0.5 text-xs font-medium ${
                rfq.status === 'OPEN'
                  ? 'border-[#BFDBFE] bg-[#EFF6FF] text-[#2563EB]'
                  : 'border-[#E2E8F0] bg-[#FFFFFF] text-[#0F172A]'
              }`}
            >
              {RFQ_STATUS_LABEL[rfq.status]}
            </span>
            {rfq.isDemoData && (
              <span className="rounded-full border border-[#E2E8F0] bg-[#F8FAFC] px-2.5 py-0.5 text-xs font-medium text-[#64748B]">
                Dữ liệu demo
              </span>
            )}
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {rfq.status === 'APPROVED' && (
            <button
              type="button"
              disabled={busy}
              onClick={() => void handleIssuePo()}
              className="inline-flex items-center gap-2 rounded-lg bg-[#2563EB] px-4 py-2 text-sm font-medium text-white hover:bg-[#1D4ED8] disabled:opacity-50"
            >
              <ReceiptText className="h-4 w-4" aria-hidden="true" />
              Phát hành PO
            </button>
          )}
          {rfq.status === 'PO_ISSUED' && (
            <Link
              to="/buyer/pos"
              className="inline-flex items-center gap-2 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-2 text-sm font-medium text-[#0F172A] hover:bg-[#F8FAFC]"
            >
              <ReceiptText className="h-4 w-4" aria-hidden="true" />
              Xem PO
            </Link>
          )}
          {(rfq.status === 'PENDING_APPROVAL' || rfq.status === 'APPROVED') && (
            <Link
              to="/buyer/approvals"
              className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-2 text-sm font-medium text-[#0F172A] hover:bg-[#F8FAFC]"
            >
              Xem phê duyệt
            </Link>
          )}
          {rfq.status === 'DRAFT' && (
            <Link
              to={`/buyer/rfqs/${rfq.id}/edit`}
              className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-2 text-sm font-medium text-[#0F172A] hover:bg-[#F8FAFC]"
            >
              Chỉnh sửa bản nháp
            </Link>
          )}
          {canInvite && (
            <button
              type="button"
              disabled={busy}
              onClick={() => void handleCancel()}
              className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-2 text-sm font-medium text-[#0F172A] hover:bg-[#F8FAFC] disabled:opacity-50"
            >
              Hủy RFQ
            </button>
          )}
        </div>
      </div>

      <div className="flex gap-6 overflow-x-auto border-b border-[#E2E8F0] text-sm">
        {[
          { key: 'overview' as const, label: 'Tổng quan & Mời NCC' },
          { key: 'compare' as const, label: `So sánh báo giá (${rfq.quotedCount})` },
          { key: 'messages' as const, label: 'Trao đổi làm rõ' },
        ].map((item) => (
          <button
            key={item.key}
            type="button"
            onClick={() => setTab(item.key)}
            className={`whitespace-nowrap border-b-2 pb-3 font-medium transition-colors ${
              tab === item.key
                ? 'border-[#2563EB] text-[#2563EB]'
                : 'border-transparent text-[#64748B] hover:text-[#0F172A]'
            }`}
          >
            {item.label}
          </button>
        ))}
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

      {tab === 'compare' && (
        <BuyerRfqCompareTab rfqId={rfq.id} unit={rfq.unit} onRfqUpdated={() => void loadRfq()} />
      )}

      {tab === 'messages' && <BuyerRfqMessagesTab rfqId={rfq.id} rfqStatus={rfq.status} />}

      {tab === 'overview' && (
        <div className="grid grid-cols-1 gap-5 xl:grid-cols-12">
          <div className="space-y-5 xl:col-span-6">
            <section className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6">
              <h2 className="text-sm font-semibold text-[#0F172A]">Thông tin yêu cầu mua hàng</h2>
              <dl className="mt-4 space-y-3 text-sm">
                <div className="flex justify-between gap-4">
                  <dt className="text-[#64748B]">Hàng hóa / dịch vụ</dt>
                  <dd className="text-right font-medium text-[#0F172A]">{rfq.itemName}</dd>
                </div>
                <div className="flex justify-between gap-4">
                  <dt className="text-[#64748B]">Số lượng</dt>
                  <dd className="font-medium tabular-nums text-[#0F172A]">
                    {rfq.quantity.toLocaleString('vi-VN')} {rfq.unit}
                  </dd>
                </div>
                <div className="flex justify-between gap-4">
                  <dt className="shrink-0 text-[#64748B]">Địa điểm giao</dt>
                  <dd className="text-right font-medium text-[#0F172A]">{rfq.deliveryLocation}</dd>
                </div>
                <div className="flex justify-between gap-4">
                  <dt className="text-[#64748B]">Hạn nhận báo giá</dt>
                  <dd className="font-medium tabular-nums text-[#0F172A]">
                    {formatDateTime(rfq.quotationDeadline)}
                  </dd>
                </div>
                {rfq.deliveryDeadline && (
                  <div className="flex justify-between gap-4">
                    <dt className="text-[#64748B]">Ngày giao dự kiến</dt>
                    <dd className="font-medium tabular-nums text-[#0F172A]">
                      {rfq.deliveryDeadline}
                    </dd>
                  </div>
                )}
                {rfq.specifications && (
                  <div className="border-t border-[#E2E8F0] pt-3">
                    <dt className="text-xs text-[#64748B]">Quy cách kỹ thuật</dt>
                    <dd className="mt-1 whitespace-pre-line text-sm text-[#0F172A]">
                      {rfq.specifications}
                    </dd>
                  </div>
                )}
                {rfq.terms && (
                  <div className="border-t border-[#E2E8F0] pt-3">
                    <dt className="text-xs text-[#64748B]">Điều khoản liên quan</dt>
                    <dd className="mt-1 whitespace-pre-line text-sm text-[#0F172A]">{rfq.terms}</dd>
                  </div>
                )}
                <div className="rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] p-3.5">
                  <div className="flex items-center justify-between gap-3">
                    <span className="text-xs font-medium text-[#64748B]">Ngân sách nội bộ</span>
                    <span className="text-sm font-semibold tabular-nums text-[#0F172A]">
                      {formatCurrency(rfq.targetBudget)}
                    </span>
                  </div>
                  <p className="mt-1 text-[11px] text-[#64748B]">
                    {rfq.showBudgetToSupplier
                      ? 'Đang bật hiển thị ngân sách cho Supplier được mời.'
                      : 'Đang ẩn — Supplier tuyệt đối không nhìn thấy ngân sách mục tiêu này.'}
                  </p>
                </div>
              </dl>
            </section>

            <section className="space-y-3 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6">
              <h2 className="text-sm font-semibold text-[#0F172A]">Tài liệu đính kèm (RFQ_DOC)</h2>
              {rfq.attachments.length === 0 ? (
                <p className="text-xs text-[#64748B]">Chưa có tài liệu quy cách đính kèm.</p>
              ) : (
                <ul className="space-y-2">
                  {rfq.attachments.map((doc) => (
                    <li
                      key={doc.id}
                      className="flex items-center justify-between rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] px-3.5 py-2 text-xs"
                    >
                      <span className="truncate font-medium text-[#0F172A]">
                        {doc.originalFilename}
                      </span>
                      <button
                        type="button"
                        onClick={() => void handleDownload(doc.id, doc.originalFilename)}
                        className="ml-3 inline-flex shrink-0 items-center gap-1 font-medium text-[#2563EB] hover:underline"
                      >
                        <Download className="h-3.5 w-3.5" aria-hidden="true" />
                        Tải
                      </button>
                    </li>
                  ))}
                </ul>
              )}
              {canInvite && (
                <label className="inline-flex cursor-pointer items-center gap-2 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3.5 py-2 text-xs font-medium text-[#0F172A] hover:bg-[#F8FAFC]">
                  <UploadCloud className="h-4 w-4 text-[#64748B]" aria-hidden="true" />
                  {uploading ? 'Đang tải lên...' : 'Thêm tài liệu quy cách'}
                  <input
                    type="file"
                    accept=".pdf,.png,.jpg,.jpeg,.xlsx"
                    disabled={uploading}
                    className="sr-only"
                    onChange={(e) => {
                      const f = e.target.files?.[0] ?? null;
                      e.target.value = '';
                      void handleUploadDoc(f);
                    }}
                  />
                </label>
              )}
            </section>
          </div>

          <div className="space-y-5 xl:col-span-6">
            <section className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6">
              <div className="flex items-center justify-between">
                <h2 className="text-sm font-semibold text-[#0F172A]">Nhà cung cấp đã mời</h2>
                <span className="text-xs tabular-nums text-[#64748B]">
                  {rfq.invitations.length} NCC
                </span>
              </div>
              {rfq.invitations.length === 0 ? (
                <p className="mt-3 text-xs text-[#64748B]">
                  Chưa mời nhà cung cấp nào. Hãy chọn tối thiểu 1 (khuyên dùng 3) NCC đã xác minh bên dưới để phát hành RFQ.
                </p>
              ) : (
                <ul className="mt-3 divide-y divide-[#E2E8F0]">
                  {rfq.invitations.map((inv) => (
                    <li key={inv.id} className="flex items-center justify-between gap-3 py-2.5 text-sm">
                      <div className="min-w-0">
                        <p className="truncate font-medium text-[#0F172A]">{inv.supplierName}</p>
                        <p className="text-xs text-[#64748B]">
                          MST {inv.taxCode}
                          {inv.categories ? ` · ${inv.categories}` : ''}
                        </p>
                      </div>
                      <span className="whitespace-nowrap rounded-full border border-[#E2E8F0] bg-[#F8FAFC] px-2.5 py-0.5 text-[11px] font-medium text-[#0F172A]">
                        {inv.status}
                      </span>
                    </li>
                  ))}
                </ul>
              )}
            </section>

            {canInvite && (
              <section className="space-y-4 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6">
                <div className="flex items-center justify-between">
                  <h2 className="text-sm font-semibold text-[#0F172A]">
                    {rfq.status === 'DRAFT'
                      ? 'Chọn nhà cung cấp để phát hành RFQ'
                      : 'Mời thêm nhà cung cấp'}
                  </h2>
                  <span className="text-xs font-medium tabular-nums text-[#2563EB]">
                    Đã chọn: {selectedSupplierIds.length}
                  </span>
                </div>

                <div className="flex flex-col gap-2 sm:flex-row">
                  <div className="relative flex-1">
                    <Search
                      className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#64748B]"
                      aria-hidden="true"
                    />
                    <input
                      type="search"
                      value={supQuery}
                      onChange={(e) => setSupQuery(e.target.value)}
                      placeholder="Tìm nhà cung cấp đã duyệt..."
                      aria-label="Tìm nhà cung cấp để mời"
                      className="w-full rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] py-2 pl-9 pr-3 text-sm text-[#0F172A] focus:border-[#2563EB] focus:outline-none"
                    />
                  </div>
                  <select
                    value={supCategory}
                    onChange={(e) => setSupCategory(e.target.value)}
                    aria-label="Lọc nhóm hàng nhà cung cấp"
                    className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3 py-2 text-sm text-[#0F172A] focus:border-[#2563EB] focus:outline-none"
                  >
                    <option value="">Tất cả nhóm hàng</option>
                    {categories.map((c) => (
                      <option key={c} value={c}>
                        {c}
                      </option>
                    ))}
                  </select>
                </div>

                <div className="max-h-72 space-y-2 overflow-y-auto pr-1">
                  {candidateSuppliers.length === 0 ? (
                    <p className="rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] p-4 text-center text-xs text-[#64748B]">
                      Không còn nhà cung cấp đã xác minh phù hợp để mời thêm.
                    </p>
                  ) : (
                    candidateSuppliers.map((sup) => {
                      const checked = selectedSupplierIds.includes(sup.id);
                      return (
                        <label
                          key={sup.id}
                          className={`flex cursor-pointer items-start gap-3 rounded-lg border p-3 text-sm transition-colors ${
                            checked
                              ? 'border-[#2563EB] bg-[#EFF6FF]/60'
                              : 'border-[#E2E8F0] bg-[#FFFFFF] hover:bg-[#F8FAFC]'
                          }`}
                        >
                          <input
                            type="checkbox"
                            checked={checked}
                            onChange={() => toggleSupplier(sup.id)}
                            className="mt-1 h-4 w-4 accent-[#2563EB]"
                          />
                          <div className="min-w-0 flex-1">
                            <p className="font-medium text-[#0F172A]">{sup.name}</p>
                            <p className="text-xs text-[#64748B]">
                              MST {sup.taxCode}
                              {sup.categories ? ` · ${sup.categories}` : ''}
                              {sup.averageRating !== null ? ` · ${sup.averageRating.toFixed(1)}/5` : ''}
                            </p>
                          </div>
                        </label>
                      );
                    })
                  )}
                </div>

                <button
                  type="button"
                  disabled={busy || selectedSupplierIds.length === 0}
                  onClick={() => void handlePublishOrInvite()}
                  className="inline-flex w-full items-center justify-center gap-2 rounded-lg bg-[#2563EB] px-4 py-2.5 text-sm font-medium text-white hover:bg-[#1D4ED8] disabled:opacity-50"
                >
                  <Send className="h-4 w-4" aria-hidden="true" />
                  {rfq.status === 'DRAFT'
                    ? `Phát hành RFQ & Gửi lời mời (${selectedSupplierIds.length})`
                    : `Mời thêm nhà cung cấp (${selectedSupplierIds.length})`}
                </button>
              </section>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
