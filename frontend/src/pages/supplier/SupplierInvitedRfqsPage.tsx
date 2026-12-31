import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Clock, Download, Lock, Send, UploadCloud } from 'lucide-react';
import { ApiClientError, apiDownloadFile, apiUploadFile } from '../../api/client';
import { listSupplierRfqMessages, sendSupplierRfqMessage } from '../../api/messageApi';
import {
  getInvitedRfqDetail,
  listInvitedRfqs,
  submitSupplierQuotation,
} from '../../api/supplierQuotationApi';
import RfqMessageThreadPanel from '../../components/RfqMessageThreadPanel';
import type { RfqMessage } from '../../types/message';
import { RFQ_STATUS_LABEL } from '../../types/rfq';
import {
  INVITATION_STATUS_LABEL,
  QUOTATION_STATUS_LABEL,
  type SupplierRfqDetail,
  type SupplierRfqSummary,
} from '../../types/supplierQuotation';

const INPUT_CLASS =
  'mt-1.5 w-full rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3.5 py-2.5 text-sm text-[#0F172A] placeholder:text-[#64748B]/70 focus:border-[#2563EB] focus:outline-none focus:ring-2 focus:ring-[#2563EB]/20 disabled:bg-[#F8FAFC] disabled:text-[#64748B]';

const PAYMENT_OPTIONS = [
  'Công nợ 30 ngày',
  'Công nợ 15 ngày',
  'Thanh toán 50% cọc, 50% khi giao hàng',
  'Thanh toán khi giao hàng (COD)',
];
const CUSTOM_PAYMENT = '__custom__';

function formatCountdown(deadlineIso: string, nowMs: number): { label: string; expired: boolean } {
  const diffMs = new Date(deadlineIso).getTime() - nowMs;
  if (Number.isNaN(diffMs) || diffMs <= 0) {
    return { label: 'Đã hết hạn', expired: true };
  }
  const totalMinutes = Math.floor(diffMs / 60_000);
  const days = Math.floor(totalMinutes / (60 * 24));
  const hours = Math.floor((totalMinutes % (60 * 24)) / 60);
  const minutes = totalMinutes % 60;
  if (days > 0) {
    return { label: `Còn ${days} ngày ${hours} giờ`, expired: false };
  }
  if (hours > 0) {
    return { label: `Còn ${hours} giờ ${minutes} phút`, expired: false };
  }
  return { label: minutes > 0 ? `Còn ${minutes} phút` : 'Còn < 1 phút', expired: false };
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

function defaultValidUntil(): string {
  const date = new Date();
  date.setDate(date.getDate() + 15);
  return date.toISOString().slice(0, 10);
}

export default function SupplierInvitedRfqsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const paramRfqId = Number(searchParams.get('rfqId')) || null;

  const [rfqs, setRfqs] = useState<SupplierRfqSummary[]>([]);
  const [selectedRfqId, setSelectedRfqId] = useState<number | null>(paramRfqId);
  const [detail, setDetail] = useState<SupplierRfqDetail | null>(null);
  const [loadingList, setLoadingList] = useState(true);
  const [loadingDetail, setLoadingDetail] = useState(false);
  const [nowMs, setNowMs] = useState(() => Date.now());

  const [unitPrice, setUnitPrice] = useState('');
  const [quantity, setQuantity] = useState('');
  const [deliveryDays, setDeliveryDays] = useState('');
  const [paymentChoice, setPaymentChoice] = useState(PAYMENT_OPTIONS[0]);
  const [customPaymentTerms, setCustomPaymentTerms] = useState('');
  const [validUntil, setValidUntil] = useState(defaultValidUntil);
  const [notes, setNotes] = useState('');
  const [pendingFile, setPendingFile] = useState<File | null>(null);

  const [submitting, setSubmitting] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [rightTab, setRightTab] = useState<'quote' | 'messages'>('quote');
  const [messages, setMessages] = useState<RfqMessage[]>([]);
  const [loadingMessages, setLoadingMessages] = useState(false);
  const [refreshingMessages, setRefreshingMessages] = useState(false);
  const [messageError, setMessageError] = useState<string | null>(null);

  useEffect(() => {
    const id = window.setInterval(() => setNowMs(Date.now()), 30_000);
    return () => window.clearInterval(id);
  }, []);

  const hydrateForm = useCallback((d: SupplierRfqDetail) => {
    setPendingFile(null);
    if (d.myQuotation) {
      const q = d.myQuotation;
      setUnitPrice(String(q.unitPrice));
      setQuantity(String(q.quantity));
      setDeliveryDays(String(q.deliveryDays));
      if (PAYMENT_OPTIONS.includes(q.paymentTerms)) {
        setPaymentChoice(q.paymentTerms);
        setCustomPaymentTerms('');
      } else {
        setPaymentChoice(CUSTOM_PAYMENT);
        setCustomPaymentTerms(q.paymentTerms);
      }
      setValidUntil(q.validUntil);
      setNotes(q.notes ?? '');
    } else {
      setUnitPrice('');
      setQuantity(String(d.quantity));
      setDeliveryDays('5');
      setPaymentChoice(PAYMENT_OPTIONS[0]);
      setCustomPaymentTerms('');
      setValidUntil(defaultValidUntil());
      setNotes('');
    }
  }, []);

  const loadList = useCallback(async () => {
    setLoadingList(true);
    try {
      const list = await listInvitedRfqs();
      setRfqs(list);
      setSelectedRfqId((prev) => {
        if (prev && list.some((r) => r.rfqId === prev)) return prev;
        if (paramRfqId && list.some((r) => r.rfqId === paramRfqId)) return paramRfqId;
        return list.length > 0 ? list[0].rfqId : null;
      });
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải danh sách RFQ.');
    } finally {
      setLoadingList(false);
    }
  }, [paramRfqId]);

  useEffect(() => {
    void loadList();
  }, [loadList]);

  useEffect(() => {
    if (!selectedRfqId) {
      setDetail(null);
      return;
    }
    let cancelled = false;
    setLoadingDetail(true);
    setFeedback(null);
    setErrorMsg(null);
    getInvitedRfqDetail(selectedRfqId)
      .then((data) => {
        if (cancelled) return;
        setDetail(data);
        hydrateForm(data);
        setRfqs((prev) =>
          prev.map((item) =>
            item.rfqId === data.rfqId
              ? { ...item, invitationStatus: data.invitationStatus, viewedAt: data.viewedAt }
              : item,
          ),
        );
      })
      .catch((err) => {
        if (cancelled) return;
        setDetail(null);
        setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải chi tiết RFQ.');
      })
      .finally(() => {
        if (!cancelled) setLoadingDetail(false);
      });
    return () => {
      cancelled = true;
    };
  }, [selectedRfqId, hydrateForm]);

  const loadSupplierMessages = useCallback(async (rfqId: number, silent = false) => {
    if (!silent) setLoadingMessages(true);
    else setRefreshingMessages(true);
    try {
      const data = await listSupplierRfqMessages(rfqId);
      setMessages(data);
      if (!silent) setMessageError(null);
    } catch (err) {
      if (!silent) {
        setMessageError(err instanceof ApiClientError ? err.message : 'Không thể tải tin nhắn làm rõ.');
      }
    } finally {
      if (!silent) setLoadingMessages(false);
      else setRefreshingMessages(false);
    }
  }, []);

  useEffect(() => {
    if (!selectedRfqId) {
      setMessages([]);
      return;
    }
    let cancelled = false;
    setLoadingMessages(true);
    listSupplierRfqMessages(selectedRfqId)
      .then((data) => {
        if (!cancelled) {
          setMessages(data);
          setMessageError(null);
        }
      })
      .catch((err) => {
        if (!cancelled) {
          setMessageError(err instanceof ApiClientError ? err.message : 'Không thể tải tin nhắn làm rõ.');
        }
      })
      .finally(() => {
        if (!cancelled) setLoadingMessages(false);
      });

    const intervalId = window.setInterval(() => {
      void loadSupplierMessages(selectedRfqId, true);
    }, 12_000);

    return () => {
      cancelled = true;
      window.clearInterval(intervalId);
    };
  }, [selectedRfqId, loadSupplierMessages]);

  async function handleSendSupplierMessage(content: string) {
    if (!detail) return;
    setMessageError(null);
    try {
      await sendSupplierRfqMessage(detail.rfqId, content);
      await loadSupplierMessages(detail.rfqId, true);
    } catch (err) {
      setMessageError(err instanceof ApiClientError ? err.message : 'Không thể gửi tin nhắn.');
      throw err;
    }
  }

  function selectRfq(rfqId: number) {
    setSelectedRfqId(rfqId);
    setSearchParams({ rfqId: String(rfqId) }, { replace: true });
  }

  async function refreshAll(rfqId: number) {
    const [list, freshDetail] = await Promise.all([
      listInvitedRfqs(),
      getInvitedRfqDetail(rfqId),
    ]);
    setRfqs(list);
    setDetail(freshDetail);
    hydrateForm(freshDetail);
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!detail) return;
    const parsedUnitPrice = Number(unitPrice);
    const parsedQty = Number(quantity);
    const parsedDays = Number(deliveryDays);
    const resolvedTerms =
      paymentChoice === CUSTOM_PAYMENT ? customPaymentTerms.trim() : paymentChoice;

    if (!Number.isFinite(parsedUnitPrice) || parsedUnitPrice <= 0) {
      setErrorMsg('Đơn giá phải lớn hơn 0.');
      return;
    }
    if (!Number.isInteger(parsedQty) || parsedQty <= 0) {
      setErrorMsg('Số lượng phải là số nguyên lớn hơn 0.');
      return;
    }
    if (!Number.isInteger(parsedDays) || parsedDays <= 0) {
      setErrorMsg('Thời gian giao hàng phải ít nhất 1 ngày.');
      return;
    }
    if (!resolvedTerms) {
      setErrorMsg('Vui lòng nhập điều khoản thanh toán.');
      return;
    }

    setSubmitting(true);
    setFeedback(null);
    setErrorMsg(null);
    try {
      const saved = await submitSupplierQuotation(detail.rfqId, {
        unitPrice: parsedUnitPrice,
        quantity: parsedQty,
        deliveryDays: parsedDays,
        paymentTerms: resolvedTerms,
        validUntil,
        notes: notes.trim() || undefined,
      });

      let uploadWarning: string | null = null;
      if (pendingFile) {
        try {
          await apiUploadFile('QUOTATION_DOC', saved.id, pendingFile);
        } catch (uploadErr) {
          uploadWarning =
            uploadErr instanceof ApiClientError
              ? uploadErr.message
              : 'Đã lưu báo giá nhưng chưa tải được tệp đính kèm.';
        }
      }

      await refreshAll(detail.rfqId);
      if (uploadWarning) {
        setErrorMsg(uploadWarning);
      } else {
        setFeedback(
          detail.myQuotation
            ? `Đã cập nhật báo giá cho ${detail.code}.`
            : `Đã gửi báo giá chính thức cho ${detail.code}.`,
        );
      }
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể gửi báo giá.');
    } finally {
      setSubmitting(false);
    }
  }

  async function handleUploadExistingDoc(file: File | null) {
    if (!file || !detail?.myQuotation) return;
    setUploading(true);
    setFeedback(null);
    setErrorMsg(null);
    try {
      await apiUploadFile('QUOTATION_DOC', detail.myQuotation.id, file);
      await refreshAll(detail.rfqId);
      setFeedback('Đã đính kèm tài liệu báo giá.');
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải tệp lên.');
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

  const parsedPrice = Number(unitPrice);
  const parsedQty = Number(quantity);
  const previewTotal =
    Number.isFinite(parsedPrice) && parsedPrice > 0 && Number.isFinite(parsedQty) && parsedQty > 0
      ? Math.round(parsedPrice * parsedQty * 100) / 100
      : null;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-[#0F172A]">RFQ được mời</h1>
        <p className="mt-1 text-sm text-[#64748B]">
          Xem yêu cầu mời báo giá riêng tư dành cho doanh nghiệp của bạn và gửi báo giá chính thức trước hạn nộp.
        </p>
      </div>

      {loadingList ? (
        <p className="py-10 text-sm text-[#64748B]">Đang tải danh sách RFQ được mời...</p>
      ) : rfqs.length === 0 ? (
        <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-8 text-center">
          <p className="text-sm font-medium text-[#0F172A]">Chưa có RFQ nào mời doanh nghiệp của bạn.</p>
          <p className="mt-1 text-xs text-[#64748B]">
            Khi Buyer mời bạn tham gia một yêu cầu báo giá riêng tư, RFQ sẽ hiển thị tại đây.
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-5 xl:grid-cols-12">
          <aside className="space-y-2.5 xl:col-span-4">
            {rfqs.map((item) => {
              const active = item.rfqId === selectedRfqId;
              const countdown = formatCountdown(item.quotationDeadline, nowMs);
              const badgeText = item.quotationStatus
                ? QUOTATION_STATUS_LABEL[item.quotationStatus]
                : INVITATION_STATUS_LABEL[item.invitationStatus];
              const isHighlighted = item.quotationStatus === 'SELECTED' || item.invitationStatus === 'INVITED';

              return (
                <button
                  key={item.rfqId}
                  type="button"
                  onClick={() => selectRfq(item.rfqId)}
                  className={`w-full rounded-lg border p-4 text-left transition-colors ${
                    active
                      ? 'border-[#2563EB] bg-[#EFF6FF]/60'
                      : 'border-[#E2E8F0] bg-[#FFFFFF] hover:bg-[#F8FAFC]'
                  }`}
                >
                  <div className="flex items-start justify-between gap-2">
                    <span className="text-xs font-semibold tabular-nums text-[#64748B]">
                      {item.code}
                    </span>
                    <span
                      className={`whitespace-nowrap rounded-full border px-2 py-0.5 text-[11px] font-medium ${
                        isHighlighted
                          ? 'border-[#BFDBFE] bg-[#EFF6FF] text-[#2563EB]'
                          : 'border-[#E2E8F0] bg-[#FFFFFF] text-[#0F172A]'
                      }`}
                    >
                      {badgeText}
                    </span>
                  </div>
                  <p className="mt-1.5 line-clamp-2 text-sm font-semibold text-[#0F172A]">
                    {item.title}
                  </p>
                  <p className="mt-1 text-xs tabular-nums text-[#64748B]">
                    {item.quantity.toLocaleString('vi-VN')} {item.unit}
                    {item.myTotalPrice !== null
                      ? ` · Đã chào ${item.myTotalPrice.toLocaleString('vi-VN')} đ`
                      : ''}
                  </p>
                  <div className="mt-2.5 flex items-center justify-between gap-2 text-xs">
                    <span
                      className={`inline-flex items-center gap-1 tabular-nums ${
                        countdown.expired ? 'text-[#64748B]' : 'font-medium text-[#2563EB]'
                      }`}
                    >
                      <Clock className="h-3.5 w-3.5" aria-hidden="true" />
                      {countdown.label}
                    </span>
                    <span className="text-[#64748B]">{RFQ_STATUS_LABEL[item.rfqStatus]}</span>
                  </div>
                </button>
              );
            })}
          </aside>

          <section className="space-y-5 xl:col-span-8">
            {loadingDetail ? (
              <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-8 text-sm text-[#64748B]">
                Đang tải chi tiết RFQ...
              </div>
            ) : !detail ? (
              <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6 text-sm text-[#0F172A]">
                {errorMsg ?? 'Chọn một RFQ ở danh sách bên trái để xem chi tiết.'}
              </div>
            ) : (
              <>
                <div className="flex gap-6 overflow-x-auto border-b border-[#E2E8F0] text-sm">
                  <button
                    type="button"
                    onClick={() => setRightTab('quote')}
                    className={`whitespace-nowrap border-b-2 pb-2.5 font-medium transition-colors ${
                      rightTab === 'quote'
                        ? 'border-[#2563EB] text-[#2563EB]'
                        : 'border-transparent text-[#64748B] hover:text-[#0F172A]'
                    }`}
                  >
                    Yêu cầu &amp; Báo giá
                  </button>
                  <button
                    type="button"
                    onClick={() => setRightTab('messages')}
                    className={`whitespace-nowrap border-b-2 pb-2.5 font-medium transition-colors ${
                      rightTab === 'messages'
                        ? 'border-[#2563EB] text-[#2563EB]'
                        : 'border-transparent text-[#64748B] hover:text-[#0F172A]'
                    }`}
                  >
                    Trao đổi làm rõ ({messages.length})
                  </button>
                </div>

                {rightTab === 'messages' ? (
                  <RfqMessageThreadPanel
                    title={`Trao đổi làm rõ — ${detail.code}`}
                    subtitle={`Riêng tư giữa doanh nghiệp bạn và ${detail.buyerOrgName}`}
                    messages={messages}
                    loading={loadingMessages}
                    refreshing={refreshingMessages}
                    canSend={detail.rfqStatus !== 'CANCELLED' && detail.rfqStatus !== 'CLOSED'}
                    disabledReason="Không thể gửi tin nhắn mới khi RFQ đã đóng hoặc đã hủy."
                    errorMsg={messageError}
                    onRefresh={() => void loadSupplierMessages(detail.rfqId, true)}
                    onSend={handleSendSupplierMessage}
                  />
                ) : (
                  <>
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

                <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6">
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div>
                      <p className="text-xs font-medium text-[#64748B]">
                        {detail.code} · {detail.buyerOrgName}
                      </p>
                      <h2 className="mt-1 text-xl font-bold tracking-tight text-[#0F172A]">
                        {detail.title}
                      </h2>
                    </div>
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="whitespace-nowrap rounded-full border border-[#E2E8F0] bg-[#F8FAFC] px-2.5 py-0.5 text-xs font-medium text-[#0F172A]">
                        {RFQ_STATUS_LABEL[detail.rfqStatus]}
                      </span>
                      {(() => {
                        const cd = formatCountdown(detail.quotationDeadline, nowMs);
                        return (
                          <span
                            className={`inline-flex items-center gap-1 whitespace-nowrap rounded-full border px-2.5 py-0.5 text-xs font-medium tabular-nums ${
                              cd.expired
                                ? 'border-[#E2E8F0] bg-[#F8FAFC] text-[#64748B]'
                                : 'border-[#BFDBFE] bg-[#EFF6FF] text-[#2563EB]'
                            }`}
                          >
                            <Clock className="h-3 w-3" aria-hidden="true" />
                            {cd.label}
                          </span>
                        );
                      })()}
                      {detail.isDemoData && (
                        <span className="whitespace-nowrap rounded-full border border-[#E2E8F0] bg-[#F8FAFC] px-2.5 py-0.5 text-xs font-medium text-[#64748B]">
                          Dữ liệu demo
                        </span>
                      )}
                    </div>
                  </div>

                  <dl className="mt-5 grid grid-cols-1 gap-x-6 gap-y-3 border-t border-[#E2E8F0] pt-4 text-sm sm:grid-cols-2">
                    <div>
                      <dt className="text-xs text-[#64748B]">Hàng hóa / dịch vụ</dt>
                      <dd className="mt-0.5 font-medium text-[#0F172A]">{detail.itemName}</dd>
                    </div>
                    <div>
                      <dt className="text-xs text-[#64748B]">Số lượng yêu cầu</dt>
                      <dd className="mt-0.5 font-medium tabular-nums text-[#0F172A]">
                        {detail.quantity.toLocaleString('vi-VN')} {detail.unit}
                      </dd>
                    </div>
                    <div>
                      <dt className="text-xs text-[#64748B]">Địa điểm giao hàng</dt>
                      <dd className="mt-0.5 font-medium text-[#0F172A]">{detail.deliveryLocation}</dd>
                    </div>
                    <div>
                      <dt className="text-xs text-[#64748B]">Hạn nộp báo giá</dt>
                      <dd className="mt-0.5 font-medium tabular-nums text-[#0F172A]">
                        {formatDateTime(detail.quotationDeadline)}
                      </dd>
                    </div>
                    {detail.deliveryDeadline && (
                      <div>
                        <dt className="text-xs text-[#64748B]">Ngày giao dự kiến</dt>
                        <dd className="mt-0.5 font-medium tabular-nums text-[#0F172A]">
                          {detail.deliveryDeadline}
                        </dd>
                      </div>
                    )}
                    {detail.showBudgetToSupplier && detail.targetBudget !== undefined && (
                      <div>
                        <dt className="text-xs text-[#64748B]">Ngân sách tham khảo (Buyer công bố)</dt>
                        <dd className="mt-0.5 font-semibold tabular-nums text-[#2563EB]">
                          {detail.targetBudget.toLocaleString('vi-VN')} đ
                        </dd>
                      </div>
                    )}
                  </dl>

                  {detail.specifications && (
                    <div className="mt-4 border-t border-[#E2E8F0] pt-3">
                      <p className="text-xs text-[#64748B]">Quy cách kỹ thuật</p>
                      <p className="mt-1 whitespace-pre-line text-sm text-[#0F172A]">
                        {detail.specifications}
                      </p>
                    </div>
                  )}

                  {detail.terms && (
                    <div className="mt-3 border-t border-[#E2E8F0] pt-3">
                      <p className="text-xs text-[#64748B]">Điều khoản Buyer yêu cầu</p>
                      <p className="mt-1 whitespace-pre-line text-sm text-[#0F172A]">
                        {detail.terms}
                      </p>
                    </div>
                  )}

                  {detail.rfqAttachments.length > 0 && (
                    <div className="mt-4 border-t border-[#E2E8F0] pt-3">
                      <p className="mb-2 text-xs font-medium text-[#64748B]">
                        Tài liệu quy cách từ Buyer (RFQ_DOC)
                      </p>
                      <ul className="space-y-2">
                        {detail.rfqAttachments.map((doc) => (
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
                              Tải về
                            </button>
                          </li>
                        ))}
                      </ul>
                    </div>
                  )}
                </div>

                <div className="flex items-start gap-2.5 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] px-4 py-3 text-xs text-[#0F172A]">
                  <Lock className="mt-0.5 h-4 w-4 shrink-0 text-[#2563EB]" aria-hidden="true" />
                  <p>
                    <strong>Bảo mật báo giá:</strong> Báo giá của bạn chỉ hiển thị cho doanh nghiệp bạn và Buyer tạo RFQ này. Bạn không thể xem báo giá hay danh tính của nhà cung cấp cạnh tranh.
                  </p>
                </div>

                <form
                  onSubmit={handleSubmit}
                  className="space-y-5 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6"
                >
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <h3 className="text-base font-semibold text-[#0F172A]">
                      {detail.myQuotation ? 'Báo giá của bạn' : 'Gửi báo giá chính thức'}
                    </h3>
                    {detail.myQuotation && (
                      <span className="whitespace-nowrap rounded-full border border-[#BFDBFE] bg-[#EFF6FF] px-2.5 py-0.5 text-xs font-medium text-[#2563EB]">
                        {QUOTATION_STATUS_LABEL[detail.myQuotation.status]}
                      </span>
                    )}
                  </div>

                  {!detail.canSubmitQuotation && (
                    <p className="rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] px-3.5 py-2.5 text-xs text-[#64748B]">
                      {detail.myQuotation && detail.myQuotation.status !== 'SUBMITTED'
                        ? 'Báo giá đang được Buyer xem xét hoặc đã chốt kết quả nên không thể chỉnh sửa.'
                        : 'RFQ này đã hết hạn hoặc không còn mở nhận báo giá.'}
                    </p>
                  )}

                  <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                    <div>
                      <label htmlFor="q-unit-price" className="block text-xs font-medium text-[#0F172A]">
                        Đơn giá (VND / {detail.unit}) *
                      </label>
                      <input
                        id="q-unit-price"
                        type="number"
                        min="0.01"
                        step="any"
                        required
                        disabled={!detail.canSubmitQuotation}
                        value={unitPrice}
                        onChange={(e) => setUnitPrice(e.target.value)}
                        placeholder="Ví dụ: 19000"
                        className={`${INPUT_CLASS} tabular-nums`}
                      />
                    </div>

                    <div>
                      <label htmlFor="q-quantity" className="block text-xs font-medium text-[#0F172A]">
                        Số lượng chào ({detail.unit}) *
                      </label>
                      <input
                        id="q-quantity"
                        type="number"
                        min="1"
                        step="1"
                        required
                        disabled={!detail.canSubmitQuotation}
                        value={quantity}
                        onChange={(e) => setQuantity(e.target.value)}
                        className={`${INPUT_CLASS} tabular-nums`}
                      />
                    </div>

                    <div className="rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] px-4 py-3 sm:col-span-2">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <span className="text-xs font-medium text-[#64748B]">
                          Tổng giá tạm tính (đơn giá × số lượng)
                        </span>
                        <span className="text-lg font-bold tabular-nums text-[#0F172A]">
                          {previewTotal !== null
                            ? `${previewTotal.toLocaleString('vi-VN')} đ`
                            : '—'}
                        </span>
                      </div>
                      <p className="mt-1 text-[11px] text-[#64748B]">
                        Hệ thống máy chủ sẽ tự tính và khóa tổng giá chính thức khi lưu báo giá.
                      </p>
                    </div>

                    <div>
                      <label htmlFor="q-delivery-days" className="block text-xs font-medium text-[#0F172A]">
                        Thời gian giao hàng (ngày) *
                      </label>
                      <input
                        id="q-delivery-days"
                        type="number"
                        min="1"
                        step="1"
                        required
                        disabled={!detail.canSubmitQuotation}
                        value={deliveryDays}
                        onChange={(e) => setDeliveryDays(e.target.value)}
                        className={`${INPUT_CLASS} tabular-nums`}
                      />
                    </div>

                    <div>
                      <label htmlFor="q-valid-until" className="block text-xs font-medium text-[#0F172A]">
                        Hiệu lực báo giá đến ngày *
                      </label>
                      <input
                        id="q-valid-until"
                        type="date"
                        required
                        disabled={!detail.canSubmitQuotation}
                        value={validUntil}
                        onChange={(e) => setValidUntil(e.target.value)}
                        className={`${INPUT_CLASS} tabular-nums`}
                      />
                    </div>

                    <div className="sm:col-span-2">
                      <label htmlFor="q-payment-choice" className="block text-xs font-medium text-[#0F172A]">
                        Điều khoản thanh toán *
                      </label>
                      <select
                        id="q-payment-choice"
                        disabled={!detail.canSubmitQuotation}
                        value={paymentChoice}
                        onChange={(e) => setPaymentChoice(e.target.value)}
                        className={INPUT_CLASS}
                      >
                        {PAYMENT_OPTIONS.map((opt) => (
                          <option key={opt} value={opt}>
                            {opt}
                          </option>
                        ))}
                        <option value={CUSTOM_PAYMENT}>Khác (tự nhập)</option>
                      </select>
                      {paymentChoice === CUSTOM_PAYMENT && (
                        <input
                          type="text"
                          required
                          maxLength={255}
                          disabled={!detail.canSubmitQuotation}
                          value={customPaymentTerms}
                          onChange={(e) => setCustomPaymentTerms(e.target.value)}
                          placeholder="Nhập điều khoản thanh toán cụ thể..."
                          aria-label="Điều khoản thanh toán tùy chỉnh"
                          className={`${INPUT_CLASS} mt-2`}
                        />
                      )}
                    </div>

                    <div className="sm:col-span-2">
                      <label htmlFor="q-notes" className="block text-xs font-medium text-[#0F172A]">
                        Ghi chú bổ sung
                      </label>
                      <textarea
                        id="q-notes"
                        rows={3}
                        maxLength={2000}
                        disabled={!detail.canSubmitQuotation}
                        value={notes}
                        onChange={(e) => setNotes(e.target.value)}
                        placeholder="Ví dụ: Đã bao gồm chi phí vận chuyển nội thành, hỗ trợ xuất hóa đơn VAT..."
                        className={INPUT_CLASS}
                      />
                    </div>
                  </div>

                  <div className="space-y-3 border-t border-[#E2E8F0] pt-4">
                    <p className="text-xs font-medium text-[#0F172A]">
                      Tài liệu báo giá đính kèm (QUOTATION_DOC — PDF, PNG, JPG, XLSX ≤ 5MB)
                    </p>

                    {detail.myQuotation && detail.myQuotation.attachments.length > 0 && (
                      <ul className="space-y-2">
                        {detail.myQuotation.attachments.map((doc) => (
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

                    {detail.myQuotation ? (
                      detail.canSubmitQuotation && (
                        <label className="inline-flex cursor-pointer items-center gap-2 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3.5 py-2 text-xs font-medium text-[#0F172A] hover:bg-[#F8FAFC]">
                          <UploadCloud className="h-4 w-4 text-[#64748B]" aria-hidden="true" />
                          {uploading ? 'Đang tải lên...' : 'Thêm tệp báo giá'}
                          <input
                            type="file"
                            accept=".pdf,.png,.jpg,.jpeg,.xlsx"
                            disabled={uploading}
                            className="sr-only"
                            onChange={(e) => {
                              const file = e.target.files?.[0] ?? null;
                              e.target.value = '';
                              void handleUploadExistingDoc(file);
                            }}
                          />
                        </label>
                      )
                    ) : (
                      detail.canSubmitQuotation && (
                        <div className="flex flex-wrap items-center gap-3">
                          <label className="inline-flex cursor-pointer items-center gap-2 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3.5 py-2 text-xs font-medium text-[#0F172A] hover:bg-[#F8FAFC]">
                            <UploadCloud className="h-4 w-4 text-[#64748B]" aria-hidden="true" />
                            Chọn tệp đính kèm khi gửi
                            <input
                              type="file"
                              accept=".pdf,.png,.jpg,.jpeg,.xlsx"
                              className="sr-only"
                              onChange={(e) => {
                                const file = e.target.files?.[0] ?? null;
                                e.target.value = '';
                                setPendingFile(file);
                              }}
                            />
                          </label>
                          {pendingFile && (
                            <span className="text-xs text-[#64748B]">
                              Sẽ tải lên: <strong className="text-[#0F172A]">{pendingFile.name}</strong>
                            </span>
                          )}
                        </div>
                      )
                    )}
                  </div>

                  {detail.canSubmitQuotation && (
                    <div className="flex justify-end border-t border-[#E2E8F0] pt-4">
                      <button
                        type="submit"
                        disabled={submitting}
                        className="inline-flex items-center gap-2 rounded-lg bg-[#2563EB] px-5 py-2.5 text-sm font-medium text-white hover:bg-[#1D4ED8] disabled:opacity-60"
                      >
                        <Send className="h-4 w-4" aria-hidden="true" />
                        {submitting
                          ? 'Đang gửi...'
                          : detail.myQuotation
                            ? 'Cập nhật báo giá'
                            : 'Gửi báo giá chính thức'}
                      </button>
                    </div>
                  )}
                </form>
                  </>
                )}
              </>
            )}
          </section>
        </div>
      )}
    </div>
  );
}
