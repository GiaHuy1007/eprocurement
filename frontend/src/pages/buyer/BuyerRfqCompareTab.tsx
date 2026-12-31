import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { BarChart3, Download, Info, RefreshCw, Send } from 'lucide-react';
import { listRfqApprovals, submitRfqApprovalRequest } from '../../api/approvalApi';
import { evaluateBuyerRfqAi, getBuyerRfqQuotations } from '../../api/buyerComparisonApi';
import { ApiClientError, apiDownloadFile } from '../../api/client';
import { APPROVAL_STATUS_LABEL, type ApprovalRequestSummary } from '../../types/approval';
import type {
  AiEvaluation,
  AiQuotationScore,
  BuyerQuotationComparison,
} from '../../types/buyerComparison';

type SortKey = 'score' | 'price' | 'delivery';

const DEFAULT_DISCLAIMER = 'AI Mô phỏng — Quyết định cuối do người có thẩm quyền';

export default function BuyerRfqCompareTab({
  rfqId,
  unit,
  onRfqUpdated,
}: {
  rfqId: number;
  unit: string;
  onRfqUpdated?: () => void;
}) {
  const [comparison, setComparison] = useState<BuyerQuotationComparison | null>(null);
  const [aiEval, setAiEval] = useState<AiEvaluation | null>(null);
  const [approvals, setApprovals] = useState<ApprovalRequestSummary[]>([]);
  const [selectedQuoteId, setSelectedQuoteId] = useState<number | null>(null);
  const [justification, setJustification] = useState('');
  const [submittingApproval, setSubmittingApproval] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [sortBy, setSortBy] = useState<SortKey>('score');
  const [loading, setLoading] = useState(true);
  const [evaluating, setEvaluating] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const [comp, approvalList] = await Promise.all([
        getBuyerRfqQuotations(rfqId),
        listRfqApprovals(rfqId),
      ]);
      setComparison(comp);
      setApprovals(approvalList);
      if (comp.quotations.length > 0) {
        const evalRes = await evaluateBuyerRfqAi(rfqId);
        setAiEval(evalRes);
        setSelectedQuoteId((prev) =>
          prev && comp.quotations.some((q) => q.id === prev)
            ? prev
            : (evalRes.recommendedQuotationId ?? comp.quotations[0].id),
        );
      } else {
        setAiEval(null);
        setSelectedQuoteId(null);
      }
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải bảng so sánh báo giá.');
    } finally {
      setLoading(false);
    }
  }, [rfqId]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  async function handleSubmitApproval() {
    if (!selectedQuoteId) return;
    setSubmittingApproval(true);
    setFeedback(null);
    setErrorMsg(null);
    try {
      const created = await submitRfqApprovalRequest(rfqId, {
        quotationId: selectedQuoteId,
        justification: justification.trim() || undefined,
      });
      setJustification('');
      setFeedback(`Đã gửi yêu cầu phê duyệt #${created.id} cho ${created.supplierName}.`);
      await loadData();
      onRfqUpdated?.();
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể gửi yêu cầu phê duyệt.');
    } finally {
      setSubmittingApproval(false);
    }
  }

  async function handleReEvaluate() {
    setEvaluating(true);
    setErrorMsg(null);
    try {
      const evalRes = await evaluateBuyerRfqAi(rfqId);
      setAiEval(evalRes);
      if (!selectedQuoteId && evalRes.recommendedQuotationId) {
        setSelectedQuoteId(evalRes.recommendedQuotationId);
      }
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể phân tích lại báo giá.');
    } finally {
      setEvaluating(false);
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

  const scoreByQuoteId = useMemo(() => {
    const map = new Map<number, AiQuotationScore>();
    aiEval?.scores.forEach((s) => map.set(s.quotationId, s));
    return map;
  }, [aiEval]);

  const sortedQuotations = useMemo(() => {
    const list = comparison ? [...comparison.quotations] : [];
    list.sort((a, b) => {
      if (sortBy === 'score') {
        const sa = scoreByQuoteId.get(a.id)?.totalScore ?? -1;
        const sb = scoreByQuoteId.get(b.id)?.totalScore ?? -1;
        if (sb !== sa) return sb - sa;
      }
      if (sortBy === 'delivery') {
        if (a.deliveryDays !== b.deliveryDays) return a.deliveryDays - b.deliveryDays;
      }
      return a.totalPrice - b.totalPrice;
    });
    return list;
  }, [comparison, sortBy, scoreByQuoteId]);

  if (loading) {
    return <p className="py-10 text-sm text-[#64748B]">Đang tải báo giá và chạy phân tích AI mô phỏng...</p>;
  }

  if (errorMsg && !comparison) {
    return (
      <div
        role="alert"
        className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6 text-sm text-[#0F172A]"
      >
        {errorMsg}
      </div>
    );
  }

  if (!comparison || comparison.quotations.length === 0) {
    return (
      <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-8 text-center">
        <p className="text-sm font-medium text-[#0F172A]">Chưa có báo giá nào được gửi cho RFQ này.</p>
        <p className="mt-1 text-xs text-[#64748B]">
          Khi các nhà cung cấp được mời nộp báo giá, bảng so sánh và phân tích AI mô phỏng sẽ tự động hiển thị tại đây.
        </p>
      </div>
    );
  }

  const selectedQuote =
    comparison.quotations.find((q) => q.id === selectedQuoteId) ?? sortedQuotations[0];
  const selectedScore = selectedQuote ? scoreByQuoteId.get(selectedQuote.id) ?? null : null;
  const disclaimerText = aiEval?.disclaimer ?? DEFAULT_DISCLAIMER;
  const latestApproval = approvals[0] ?? null;
  const canSubmitApproval =
    comparison.rfqStatus === 'OPEN' || comparison.rfqStatus === 'EVALUATING';

  const criteriaRows = aiEval && selectedScore
    ? [
        { label: 'Giá', weight: aiEval.weights.price, score: selectedScore.priceScore },
        { label: 'Thời gian giao', weight: aiEval.weights.delivery, score: selectedScore.deliveryScore },
        { label: 'Điều khoản thanh toán', weight: aiEval.weights.payment, score: selectedScore.paymentScore },
        { label: 'Uy tín lịch sử', weight: aiEval.weights.reputation, score: selectedScore.reputationScore },
      ]
    : [];

  return (
    <div className="space-y-5">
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

      {latestApproval && (
        <div
          className={`flex flex-wrap items-center justify-between gap-3 rounded-lg border px-4 py-3 text-sm ${
            latestApproval.status === 'REJECTED'
              ? 'border-[#E2E8F0] bg-[#F8FAFC]'
              : 'border-[#BFDBFE] bg-[#EFF6FF]'
          }`}
        >
          <div className="space-y-0.5">
            <p className="font-medium text-[#0F172A]">
              Yêu cầu phê duyệt gần nhất: {latestApproval.supplierName} —{' '}
              <span className="text-[#2563EB]">
                {APPROVAL_STATUS_LABEL[latestApproval.status]}
              </span>
            </p>
            {latestApproval.decisionNote && (
              <p className="text-xs text-[#64748B]">
                Ghi chú quyết định: {latestApproval.decisionNote}
              </p>
            )}
          </div>
          <Link
            to={`/buyer/approvals/${latestApproval.id}`}
            className="whitespace-nowrap rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3 py-1.5 text-xs font-medium text-[#0F172A] hover:bg-[#F8FAFC]"
          >
            Xem phê duyệt
          </Link>
        </div>
      )}

      <section className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF]">
        <div className="flex flex-col gap-3 border-b border-[#E2E8F0] px-6 py-4 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h2 className="text-base font-semibold text-[#0F172A]">Bảng so sánh báo giá</h2>
            <p className="mt-0.5 text-xs text-[#64748B]">
              Chọn 01 nhà cung cấp để xem phân tích chi tiết và gửi yêu cầu phê duyệt.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2.5">
            <select
              value={sortBy}
              onChange={(e) => setSortBy(e.target.value as SortKey)}
              aria-label="Sắp xếp bảng so sánh báo giá"
              className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3 py-1.5 text-xs font-medium text-[#0F172A] focus:border-[#2563EB] focus:outline-none"
            >
              <option value="score">Sắp xếp: Điểm AI mô phỏng</option>
              <option value="price">Sắp xếp: Tổng giá thấp nhất</option>
              <option value="delivery">Sắp xếp: Giao hàng nhanh nhất</option>
            </select>
            {selectedQuote && (
              <span className="whitespace-nowrap rounded-lg border border-[#BFDBFE] bg-[#EFF6FF] px-3 py-1.5 text-xs font-medium text-[#2563EB]">
                Đang chọn: {selectedQuote.supplierName}
              </span>
            )}
          </div>
        </div>

        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-[#E2E8F0] text-sm">
            <thead className="bg-[#F8FAFC] text-left text-xs font-medium text-[#64748B]">
              <tr>
                <th className="px-4 py-3 text-center">Chọn</th>
                <th className="px-4 py-3">Nhà cung cấp</th>
                <th className="px-4 py-3 text-right">Đơn giá</th>
                <th className="px-4 py-3 text-right">
                  Tổng giá ({comparison.quantity.toLocaleString('vi-VN')} {unit})
                </th>
                <th className="px-4 py-3 text-right">Giao hàng</th>
                <th className="px-4 py-3">Thanh toán</th>
                <th className="px-4 py-3 text-right">Đánh giá lịch sử</th>
                <th className="px-4 py-3">File đính kèm</th>
                <th className="px-4 py-3 text-right">Điểm AI</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#E2E8F0]">
              {sortedQuotations.map((q) => {
                const score = scoreByQuoteId.get(q.id);
                const selected = selectedQuote?.id === q.id;
                return (
                  <tr
                    key={q.id}
                    onClick={() => setSelectedQuoteId(q.id)}
                    className={`cursor-pointer transition-colors ${
                      selected ? 'bg-[#EFF6FF]/40' : 'hover:bg-[#F8FAFC]/70'
                    }`}
                  >
                    <td className="px-4 py-3.5 text-center">
                      <input
                        type="radio"
                        name="selectedQuotation"
                        checked={selected}
                        onChange={() => setSelectedQuoteId(q.id)}
                        aria-label={`Chọn báo giá của ${q.supplierName}`}
                        className="h-4 w-4 accent-[#2563EB]"
                      />
                    </td>
                    <td className="px-4 py-3.5">
                      <div className="flex flex-wrap items-center gap-2">
                        <span className="font-semibold text-[#0F172A]">{q.supplierName}</span>
                        {score?.recommended && (
                          <span className="whitespace-nowrap rounded-full border border-[#BFDBFE] bg-[#EFF6FF] px-2 py-0.5 text-[11px] font-medium text-[#2563EB]">
                            Gợi ý
                          </span>
                        )}
                      </div>
                      <p className="text-xs text-[#64748B]">MST {q.supplierTaxCode}</p>
                    </td>
                    <td className="px-4 py-3.5 text-right tabular-nums text-[#0F172A]">
                      {q.unitPrice.toLocaleString('vi-VN')} đ
                    </td>
                    <td className="px-4 py-3.5 text-right">
                      <p className="font-semibold tabular-nums text-[#0F172A]">
                        {q.totalPrice.toLocaleString('vi-VN')} đ
                      </p>
                      {q.withinBudget !== null && (
                        <p
                          className={`text-[11px] font-medium ${
                            q.withinBudget ? 'text-[#2563EB]' : 'text-[#64748B]'
                          }`}
                        >
                          {q.withinBudget ? 'Trong ngân sách' : 'Vượt ngân sách'}
                        </p>
                      )}
                    </td>
                    <td className="px-4 py-3.5 text-right tabular-nums text-[#0F172A]">
                      {q.deliveryDays} ngày
                    </td>
                    <td className="px-4 py-3.5 text-[#0F172A]">{q.paymentTerms}</td>
                    <td className="px-4 py-3.5 text-right tabular-nums text-[#0F172A]">
                      {q.averageRating !== null
                        ? `${q.averageRating.toFixed(1)}/5`
                        : 'Chưa có'}
                    </td>
                    <td className="px-4 py-3.5" onClick={(e) => e.stopPropagation()}>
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
                    <td className="px-4 py-3.5 text-right">
                      {score ? (
                        <span className="font-bold tabular-nums text-[#0F172A]">
                          {score.totalScore}/100
                        </span>
                      ) : (
                        <span className="text-xs text-[#64748B]">—</span>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </section>

      {aiEval && (
        <section className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF]">
          <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#E2E8F0] px-6 py-4">
            <div className="flex flex-wrap items-center gap-2.5">
              <BarChart3 className="h-4 w-4 text-[#2563EB]" aria-hidden="true" />
              <h2 className="text-base font-semibold text-[#0F172A]">
                AI Hỗ trợ đánh giá (Mô phỏng)
              </h2>
              <span className="whitespace-nowrap rounded-full border border-[#BFDBFE] bg-[#EFF6FF] px-2.5 py-0.5 text-[11px] font-medium text-[#2563EB]">
                {disclaimerText}
              </span>
            </div>
            <button
              type="button"
              disabled={evaluating}
              onClick={() => void handleReEvaluate()}
              className="inline-flex items-center gap-1.5 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3 py-1.5 text-xs font-medium text-[#0F172A] hover:bg-[#F8FAFC] disabled:opacity-50"
            >
              <RefreshCw className={`h-3.5 w-3.5 ${evaluating ? 'animate-spin' : ''}`} aria-hidden="true" />
              {evaluating ? 'Đang phân tích...' : 'Phân tích lại'}
            </button>
          </div>

          <div className="grid grid-cols-1 gap-6 p-6 xl:grid-cols-12">
            <div className="space-y-4 xl:col-span-5">
              <div className="flex items-center justify-between text-xs">
                <span className="font-medium text-[#0F172A]">
                  Điểm tiêu chí: {selectedScore?.supplierName ?? '—'}
                </span>
                <span className="text-[#64748B]">Trọng số tiêu chuẩn</span>
              </div>
              {criteriaRows.map((row) => (
                <div key={row.label} className="space-y-1.5">
                  <div className="flex items-center justify-between text-xs">
                    <span className="text-[#0F172A]">{row.label}</span>
                    <span className="tabular-nums text-[#64748B]">
                      {row.score}/100 · trọng số {row.weight}%
                    </span>
                  </div>
                  <div className="h-2 w-full overflow-hidden rounded-full bg-[#E2E8F0]">
                    <div
                      className="h-full rounded-full bg-[#2563EB] transition-all"
                      style={{ width: `${Math.max(0, Math.min(100, row.score))}%` }}
                    />
                  </div>
                </div>
              ))}
            </div>

            <div className="space-y-4 xl:col-span-7">
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                {aiEval.scores.map((s) => {
                  const isActive = selectedScore?.quotationId === s.quotationId;
                  return (
                    <button
                      key={s.quotationId}
                      type="button"
                      onClick={() => setSelectedQuoteId(s.quotationId)}
                      className={`rounded-lg border p-3.5 text-left transition-colors ${
                        s.recommended
                          ? isActive
                            ? 'border-[#2563EB] bg-[#EFF6FF]'
                            : 'border-[#BFDBFE] bg-[#EFF6FF]/60 hover:border-[#2563EB]'
                          : isActive
                            ? 'border-[#0F172A] bg-[#F8FAFC]'
                            : 'border-[#E2E8F0] bg-[#FFFFFF] hover:bg-[#F8FAFC]'
                      }`}
                    >
                      <p className="truncate text-xs font-medium text-[#64748B]">
                        #{s.rank} · {s.supplierName}
                      </p>
                      <p className="mt-1 text-2xl font-bold tabular-nums text-[#0F172A]">
                        {s.totalScore}/100
                      </p>
                      <p
                        className={`mt-1 line-clamp-2 text-[11px] font-medium ${
                          s.recommended ? 'text-[#2563EB]' : 'text-[#64748B]'
                        }`}
                      >
                        {s.badgeText}
                      </p>
                    </button>
                  );
                })}
              </div>

              <div className="rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] p-4 text-sm text-[#0F172A]">
                {aiEval.summary}
              </div>

              {selectedScore && (
                <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                  <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-4">
                    <h3 className="text-xs font-semibold text-[#0F172A]">
                      Ưu điểm ({selectedScore.supplierName})
                    </h3>
                    <ul className="mt-2 space-y-1.5 text-xs text-[#0F172A]">
                      {selectedScore.pros.map((pro) => (
                        <li key={pro} className="flex gap-2">
                          <span className="text-[#2563EB]" aria-hidden="true">•</span>
                          <span>{pro}</span>
                        </li>
                      ))}
                    </ul>
                  </div>
                  <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-4">
                    <h3 className="text-xs font-semibold text-[#0F172A]">Cần lưu ý</h3>
                    {selectedScore.cons.length === 0 ? (
                      <p className="mt-2 text-xs text-[#64748B]">Không ghi nhận điểm hạn chế nổi bật.</p>
                    ) : (
                      <ul className="mt-2 space-y-1.5 text-xs text-[#64748B]">
                        {selectedScore.cons.map((con) => (
                          <li key={con} className="flex gap-2">
                            <span aria-hidden="true">•</span>
                            <span>{con}</span>
                          </li>
                        ))}
                      </ul>
                    )}
                  </div>
                </div>
              )}
            </div>
          </div>

          <div className="flex items-start gap-2 border-t border-[#E2E8F0] bg-[#F8FAFC] px-6 py-3 text-xs text-[#64748B]">
            <Info className="mt-0.5 h-3.5 w-3.5 shrink-0 text-[#2563EB]" aria-hidden="true" />
            <span>
              <strong className="text-[#0F172A]">{disclaimerText}.</strong> {aiEval.methodology}.
            </span>
          </div>
        </section>
      )}

      {canSubmitApproval && selectedQuote && (
        <section className="space-y-3 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h2 className="text-sm font-semibold text-[#0F172A]">
                Trình phê duyệt nhà cung cấp đã chọn
              </h2>
              <p className="mt-0.5 text-xs text-[#64748B]">
                Đề xuất chọn <strong className="text-[#0F172A]">{selectedQuote.supplierName}</strong> (
                <span className="tabular-nums">{selectedQuote.totalPrice.toLocaleString('vi-VN')} đ</span>
                ). Sau khi gửi, tất cả báo giá sẽ được khóa ở trạng thái Đang xem xét.
              </p>
            </div>
          </div>
          <textarea
            rows={2}
            maxLength={2000}
            value={justification}
            onChange={(e) => setJustification(e.target.value)}
            placeholder="Nhập lý do đề xuất lựa chọn nhà cung cấp này (không bắt buộc)..."
            aria-label="Lý do đề xuất nhà cung cấp"
            className="w-full rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3.5 py-2.5 text-sm text-[#0F172A] placeholder:text-[#64748B]/70 focus:border-[#2563EB] focus:outline-none focus:ring-2 focus:ring-[#2563EB]/20"
          />
          <div className="flex justify-end">
            <button
              type="button"
              disabled={submittingApproval}
              onClick={() => void handleSubmitApproval()}
              className="inline-flex items-center gap-2 rounded-lg bg-[#2563EB] px-5 py-2.5 text-sm font-medium text-white hover:bg-[#1D4ED8] disabled:opacity-60"
            >
              <Send className="h-4 w-4" aria-hidden="true" />
              {submittingApproval ? 'Đang gửi...' : 'Gửi yêu cầu phê duyệt'}
            </button>
          </div>
        </section>
      )}
    </div>
  );
}
