import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { BarChart3, CheckCircle2, Download, Info, ReceiptText, XCircle } from 'lucide-react';
import {
  approveApprovalRequest,
  getBuyerApprovalDetail,
  rejectApprovalRequest,
} from '../../api/approvalApi';
import { ApiClientError, apiDownloadFile } from '../../api/client';
import { issueBuyerPo } from '../../api/poApi';
import { APPROVAL_STATUS_LABEL, type ApprovalRequestDetail } from '../../types/approval';
import type { AiQuotationScore } from '../../types/buyerComparison';

function formatDateTime(iso: string | null): string {
  if (!iso) return '—';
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

export default function BuyerApprovalDetailPage() {
  const { approvalId } = useParams();
  const navigate = useNavigate();
  const id = Number(approvalId);

  const [detail, setDetail] = useState<ApprovalRequestDetail | null>(null);
  const [decisionNote, setDecisionNote] = useState('');
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [issuingPo, setIssuingPo] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  async function handleIssuePo() {
    if (!detail) return;
    setIssuingPo(true);
    setErrorMsg(null);
    try {
      const po = await issueBuyerPo(detail.approval.rfqId);
      navigate(`/buyer/pos/${po.id}`);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể phát hành PO.');
    } finally {
      setIssuingPo(false);
    }
  }

  const loadDetail = useCallback(async () => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const data = await getBuyerApprovalDetail(id);
      setDetail(data);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải yêu cầu phê duyệt.');
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    void loadDetail();
  }, [loadDetail]);

  const scoreByQuoteId = useMemo(() => {
    const map = new Map<number, AiQuotationScore>();
    detail?.aiEvaluation.scores.forEach((s) => map.set(s.quotationId, s));
    return map;
  }, [detail]);

  async function handleApprove() {
    if (!detail) return;
    setBusy(true);
    setFeedback(null);
    setErrorMsg(null);
    try {
      const updated = await approveApprovalRequest(detail.approval.id, decisionNote);
      setDetail(updated);
      setDecisionNote('');
      setFeedback(
        `Đã phê duyệt ${updated.approval.supplierName}. Các báo giá còn lại đã chuyển sang Không được chọn.`,
      );
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể phê duyệt yêu cầu.');
    } finally {
      setBusy(false);
    }
  }

  async function handleReject() {
    if (!detail) return;
    if (!decisionNote.trim()) {
      setErrorMsg('Bắt buộc nhập lý do / ghi chú khi từ chối phê duyệt.');
      return;
    }
    setBusy(true);
    setFeedback(null);
    setErrorMsg(null);
    try {
      const updated = await rejectApprovalRequest(detail.approval.id, decisionNote.trim());
      setDetail(updated);
      setDecisionNote('');
      setFeedback(
        'Đã từ chối yêu cầu phê duyệt. RFQ đã chuyển về trạng thái Đang đánh giá để chọn lại báo giá.',
      );
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể từ chối yêu cầu.');
    } finally {
      setBusy(false);
    }
  }

  async function handleDownload(fileId: number, filename: string) {
    setErrorMsg(null);
    try {
      await apiDownloadFile(fileId, filename);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải tài liệu đính kèm.');
    }
  }

  if (loading) {
    return <p className="py-10 text-sm text-[#64748B]">Đang tải chi tiết phê duyệt...</p>;
  }

  if (!detail) {
    return (
      <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6 text-sm text-[#0F172A]">
        {errorMsg ?? 'Không tìm thấy yêu cầu phê duyệt.'}
      </div>
    );
  }

  const { approval, comparison, aiEvaluation } = detail;

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
        <div>
          <p className="text-xs text-[#64748B]">
            <Link to="/buyer/approvals" className="hover:text-[#0F172A]">
              Phê duyệt
            </Link>{' '}
            / {approval.rfqCode}
          </p>
          <h1 className="mt-1 text-2xl font-bold tracking-tight text-[#0F172A]">
            Phê duyệt: {approval.rfqCode} — {approval.rfqTitle}
          </h1>
          <div className="mt-2 flex flex-wrap items-center gap-2">
            <span
              className={`whitespace-nowrap rounded-full border px-2.5 py-0.5 text-xs font-medium ${
                approval.status === 'PENDING' || approval.status === 'APPROVED'
                  ? 'border-[#BFDBFE] bg-[#EFF6FF] text-[#2563EB]'
                  : 'border-[#E2E8F0] bg-[#FFFFFF] text-[#0F172A]'
              }`}
            >
              {APPROVAL_STATUS_LABEL[approval.status]}
            </span>
            <Link
              to={`/buyer/rfqs/${approval.rfqId}`}
              className="text-xs font-medium text-[#2563EB] hover:underline"
            >
              Mở chi tiết RFQ
            </Link>
          </div>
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
        <h2 className="text-sm font-semibold text-[#0F172A]">Đề xuất lựa chọn nhà cung cấp</h2>
        <dl className="mt-4 grid grid-cols-1 gap-x-6 gap-y-3 text-sm sm:grid-cols-2 lg:grid-cols-4">
          <div>
            <dt className="text-xs text-[#64748B]">Nhà cung cấp đề xuất</dt>
            <dd className="mt-0.5 font-semibold text-[#0F172A]">{approval.supplierName}</dd>
          </div>
          <div>
            <dt className="text-xs text-[#64748B]">Tổng giá chào</dt>
            <dd className="mt-0.5 font-semibold tabular-nums text-[#0F172A]">
              {approval.totalPrice.toLocaleString('vi-VN')} đ
            </dd>
          </div>
          <div>
            <dt className="text-xs text-[#64748B]">Giao hàng / Thanh toán</dt>
            <dd className="mt-0.5 font-medium text-[#0F172A]">
              {approval.deliveryDays} ngày · {approval.paymentTerms}
            </dd>
          </div>
          <div>
            <dt className="text-xs text-[#64748B]">Người trình duyệt</dt>
            <dd className="mt-0.5 font-medium text-[#0F172A]">
              {approval.requestedByName} ({formatDateTime(approval.createdAt)})
            </dd>
          </div>
        </dl>
        {approval.justification && (
          <div className="mt-4 border-t border-[#E2E8F0] pt-3">
            <p className="text-xs text-[#64748B]">Lý do đề xuất</p>
            <p className="mt-1 whitespace-pre-line text-sm text-[#0F172A]">
              {approval.justification}
            </p>
          </div>
        )}
        {approval.aiSummarySnapshot && (
          <div className="mt-3 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] p-3 text-xs text-[#0F172A]">
            <span className="font-semibold">Tóm tắt AI mô phỏng lúc trình: </span>
            {approval.aiSummarySnapshot}
          </div>
        )}
      </section>

      <section className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF]">
        <div className="border-b border-[#E2E8F0] px-6 py-4">
          <h2 className="text-base font-semibold text-[#0F172A]">Bảng so sánh báo giá</h2>
        </div>
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-[#E2E8F0] text-sm">
            <thead className="bg-[#F8FAFC] text-left text-xs font-medium text-[#64748B]">
              <tr>
                <th className="px-4 py-3">Nhà cung cấp</th>
                <th className="px-4 py-3 text-right">Đơn giá</th>
                <th className="px-4 py-3 text-right">Tổng giá</th>
                <th className="px-4 py-3 text-right">Giao hàng</th>
                <th className="px-4 py-3">Thanh toán</th>
                <th className="px-4 py-3">Tài liệu</th>
                <th className="px-4 py-3 text-right">Điểm AI</th>
                <th className="px-4 py-3">Trạng thái</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#E2E8F0]">
              {comparison.quotations.map((q) => {
                const isProposed = q.id === approval.quotationId;
                const score = scoreByQuoteId.get(q.id);
                return (
                  <tr key={q.id} className={isProposed ? 'bg-[#EFF6FF]/40' : ''}>
                    <td className="px-4 py-3">
                      <div className="flex flex-wrap items-center gap-2">
                        <span className="font-semibold text-[#0F172A]">{q.supplierName}</span>
                        {isProposed && (
                          <span className="whitespace-nowrap rounded-full border border-[#BFDBFE] bg-[#EFF6FF] px-2 py-0.5 text-[11px] font-medium text-[#2563EB]">
                            Đề xuất
                          </span>
                        )}
                      </div>
                    </td>
                    <td className="px-4 py-3 text-right tabular-nums text-[#0F172A]">
                      {q.unitPrice.toLocaleString('vi-VN')} đ
                    </td>
                    <td className="px-4 py-3 text-right font-semibold tabular-nums text-[#0F172A]">
                      {q.totalPrice.toLocaleString('vi-VN')} đ
                    </td>
                    <td className="px-4 py-3 text-right tabular-nums text-[#0F172A]">
                      {q.deliveryDays} ngày
                    </td>
                    <td className="px-4 py-3 text-[#0F172A]">{q.paymentTerms}</td>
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
                              className="inline-flex max-w-[160px] items-center gap-1 text-left text-xs font-medium text-[#2563EB] hover:underline"
                            >
                              <Download className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
                              <span className="truncate">{doc.originalFilename}</span>
                            </button>
                          ))}
                        </div>
                      )}
                    </td>
                    <td className="px-4 py-3 text-right font-bold tabular-nums text-[#0F172A]">
                      {score ? `${score.totalScore}/100` : '—'}
                    </td>
                    <td className="px-4 py-3">
                      <span className="whitespace-nowrap rounded-full border border-[#E2E8F0] bg-[#FFFFFF] px-2.5 py-0.5 text-xs font-medium text-[#0F172A]">
                        {q.status}
                      </span>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </section>

      <section className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF]">
        <div className="flex flex-wrap items-center gap-2 border-b border-[#E2E8F0] px-6 py-4">
          <BarChart3 className="h-4 w-4 text-[#2563EB]" aria-hidden="true" />
          <h2 className="text-base font-semibold text-[#0F172A]">AI Hỗ trợ đánh giá (Mô phỏng)</h2>
          <span className="whitespace-nowrap rounded-full border border-[#BFDBFE] bg-[#EFF6FF] px-2.5 py-0.5 text-[11px] font-medium text-[#2563EB]">
            {aiEvaluation.disclaimer}
          </span>
        </div>
        <div className="space-y-4 p-6">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            {aiEvaluation.scores.map((s) => (
              <div
                key={s.quotationId}
                className={`rounded-lg border p-3.5 ${
                  s.recommended
                    ? 'border-[#BFDBFE] bg-[#EFF6FF]/60'
                    : 'border-[#E2E8F0] bg-[#FFFFFF]'
                }`}
              >
                <p className="truncate text-xs font-medium text-[#64748B]">
                  #{s.rank} · {s.supplierName}
                </p>
                <p className="mt-1 text-2xl font-bold tabular-nums text-[#0F172A]">
                  {s.totalScore}/100
                </p>
                <p className={`mt-1 text-[11px] ${s.recommended ? 'font-medium text-[#2563EB]' : 'text-[#64748B]'}`}>
                  {s.badgeText}
                </p>
              </div>
            ))}
          </div>
          <p className="rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] p-4 text-sm text-[#0F172A]">
            {aiEvaluation.summary}
          </p>
        </div>
        <div className="flex items-start gap-2 border-t border-[#E2E8F0] bg-[#F8FAFC] px-6 py-3 text-xs text-[#64748B]">
          <Info className="mt-0.5 h-3.5 w-3.5 shrink-0 text-[#2563EB]" aria-hidden="true" />
          <span>
            <strong className="text-[#0F172A]">{aiEvaluation.disclaimer}.</strong>{' '}
            {aiEvaluation.methodology}.
          </span>
        </div>
      </section>

      <section className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6">
        <h2 className="text-sm font-semibold text-[#0F172A]">Quyết định phê duyệt</h2>
        {detail.canDecide ? (
          <div className="mt-4 space-y-4">
            <div>
              <label htmlFor="approval-note" className="block text-xs font-medium text-[#0F172A]">
                Ghi chú quyết định (bắt buộc nhập khi từ chối)
              </label>
              <textarea
                id="approval-note"
                rows={3}
                maxLength={2000}
                value={decisionNote}
                onChange={(e) => setDecisionNote(e.target.value)}
                placeholder="Nhập ý kiến phê duyệt hoặc lý do từ chối..."
                className="mt-1.5 w-full rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3.5 py-2.5 text-sm text-[#0F172A] placeholder:text-[#64748B]/70 focus:border-[#2563EB] focus:outline-none focus:ring-2 focus:ring-[#2563EB]/20"
              />
            </div>
            <div className="flex flex-wrap justify-end gap-2.5">
              <button
                type="button"
                disabled={busy}
                onClick={() => void handleReject()}
                className="inline-flex items-center gap-2 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-2.5 text-sm font-medium text-[#0F172A] hover:bg-[#F8FAFC] disabled:opacity-50"
              >
                <XCircle className="h-4 w-4" aria-hidden="true" />
                Từ chối
              </button>
              <button
                type="button"
                disabled={busy}
                onClick={() => void handleApprove()}
                className="inline-flex items-center gap-2 rounded-lg bg-[#2563EB] px-5 py-2.5 text-sm font-medium text-white hover:bg-[#1D4ED8] disabled:opacity-50"
              >
                <CheckCircle2 className="h-4 w-4" aria-hidden="true" />
                Phê duyệt nhà cung cấp
              </button>
            </div>
          </div>
        ) : approval.status === 'PENDING' ? (
          <p className="mt-3 text-sm text-[#64748B]">
            Yêu cầu đang chờ xử lý. Chỉ tài khoản có quyền <strong>BUYER_APPROVER</strong> hoặc{' '}
            <strong>BUYER_ADMIN</strong> mới có thể phê duyệt hoặc từ chối.
          </p>
        ) : (
          <div className="mt-3 space-y-2 text-sm text-[#0F172A]">
            <p>
              <strong>Kết quả:</strong> {APPROVAL_STATUS_LABEL[approval.status]} bởi{' '}
              {approval.approverName ?? '—'} lúc {formatDateTime(approval.decidedAt)}
            </p>
            {approval.decisionNote && (
              <p className="text-[#64748B]">
                <strong>Ghi chú:</strong> {approval.decisionNote}
              </p>
            )}
            {approval.status === 'APPROVED' && (
              <div className="pt-2">
                {approval.rfqStatus === 'APPROVED' ? (
                  <button
                    type="button"
                    disabled={issuingPo}
                    onClick={() => void handleIssuePo()}
                    className="inline-flex items-center gap-2 rounded-lg bg-[#2563EB] px-4 py-2 text-sm font-medium text-white hover:bg-[#1D4ED8] disabled:opacity-50"
                  >
                    <ReceiptText className="h-4 w-4" aria-hidden="true" />
                    {issuingPo ? 'Đang phát hành PO...' : 'Phát hành đơn đặt hàng (PO)'}
                  </button>
                ) : approval.rfqStatus === 'PO_ISSUED' ? (
                  <Link
                    to="/buyer/pos"
                    className="inline-flex items-center gap-2 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-2 text-sm font-medium text-[#0F172A] hover:bg-[#F8FAFC]"
                  >
                    <ReceiptText className="h-4 w-4" aria-hidden="true" />
                    Xem đơn đặt hàng (PO)
                  </Link>
                ) : null}
              </div>
            )}
          </div>
        )}
      </section>
    </div>
  );
}
