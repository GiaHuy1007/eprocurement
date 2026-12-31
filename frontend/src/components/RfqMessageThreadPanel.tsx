import { useEffect, useRef, useState, type FormEvent } from 'react';
import { AlertCircle, RefreshCw, Send } from 'lucide-react';
import type { RfqMessage } from '../types/message';

function formatTimestamp(iso: string): string {
  try {
    return new Date(iso).toLocaleString('vi-VN', {
      hour12: false,
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
    });
  } catch {
    return iso;
  }
}

export default function RfqMessageThreadPanel({
  title,
  subtitle,
  messages,
  loading,
  refreshing,
  canSend,
  disabledReason,
  errorMsg,
  onRefresh,
  onSend,
}: {
  title: string;
  subtitle?: string;
  messages: RfqMessage[];
  loading: boolean;
  refreshing: boolean;
  canSend: boolean;
  disabledReason?: string;
  errorMsg?: string | null;
  onRefresh: () => void;
  onSend: (content: string) => Promise<void>;
}) {
  const [draft, setDraft] = useState('');
  const [sending, setSending] = useState(false);
  const bottomRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' });
  }, [messages.length]);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    const trimmed = draft.trim();
    if (!trimmed || !canSend || sending) return;
    setSending(true);
    try {
      await onSend(trimmed);
      setDraft('');
    } finally {
      setSending(false);
    }
  }

  return (
    <div className="flex flex-col rounded-lg border border-[#E2E8F0] bg-[#FFFFFF]">
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[#E2E8F0] px-5 py-3.5">
        <div>
          <h3 className="text-sm font-semibold text-[#0F172A]">{title}</h3>
          {subtitle && <p className="text-xs text-[#64748B]">{subtitle}</p>}
        </div>
        <div className="flex items-center gap-2.5">
          <span className="text-[11px] text-[#64748B]">Tự cập nhật mỗi 12 giây</span>
          <button
            type="button"
            onClick={onRefresh}
            disabled={refreshing}
            className="inline-flex items-center gap-1 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-2.5 py-1 text-xs font-medium text-[#0F172A] hover:bg-[#F8FAFC] disabled:opacity-50"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${refreshing ? 'animate-spin' : ''}`} aria-hidden="true" />
            Làm mới
          </button>
        </div>
      </div>

      <div className="flex items-start gap-2.5 border-b border-[#BFDBFE] bg-[#EFF6FF] px-5 py-3 text-xs text-[#0F172A]">
        <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-[#2563EB]" aria-hidden="true" />
        <p>
          <strong>Lưu ý:</strong> Khung trao đổi chỉ dùng để làm rõ quy cách, số lượng, thời gian giao hoặc điều kiện. Báo giá chính thức bắt buộc phải nộp qua biểu mẫu báo giá, không có hiệu lực nếu chỉ gửi trong khung chat.
        </p>
      </div>

      {errorMsg && (
        <div role="alert" className="mx-5 mt-3 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] px-3.5 py-2 text-xs text-[#0F172A]">
          {errorMsg}
        </div>
      )}

      <div className="max-h-96 min-h-[220px] space-y-3 overflow-y-auto px-5 py-4">
        {loading ? (
          <p className="py-8 text-center text-xs text-[#64748B]">Đang tải lịch sử trao đổi...</p>
        ) : messages.length === 0 ? (
          <p className="py-8 text-center text-xs text-[#64748B]">
            Chưa có tin nhắn nào trong luồng trao đổi riêng này.
          </p>
        ) : (
          messages.map((m) => (
            <div
              key={m.id}
              className={`flex ${m.ownMessage ? 'justify-end' : 'justify-start'}`}
            >
              <div
                className={`max-w-[82%] rounded-lg border px-3.5 py-2.5 text-sm ${
                  m.ownMessage
                    ? 'border-[#BFDBFE] bg-[#EFF6FF] text-[#0F172A]'
                    : 'border-[#E2E8F0] bg-[#F8FAFC] text-[#0F172A]'
                }`}
              >
                <div className="flex flex-wrap items-center gap-x-2 gap-y-0.5 text-[11px] text-[#64748B]">
                  <span className="font-semibold text-[#0F172A]">{m.senderName}</span>
                  <span>· {m.senderOrgName}</span>
                  <span className="tabular-nums">· {formatTimestamp(m.createdAt)}</span>
                </div>
                <p className="mt-1 whitespace-pre-line text-sm text-[#0F172A]">{m.content}</p>
              </div>
            </div>
          ))
        )}
        <div ref={bottomRef} />
      </div>

      <form onSubmit={handleSubmit} className="space-y-2.5 border-t border-[#E2E8F0] px-5 py-4">
        {!canSend && disabledReason && (
          <p className="text-xs text-[#64748B]">{disabledReason}</p>
        )}
        <div className="flex flex-col gap-2.5 sm:flex-row sm:items-end">
          <textarea
            rows={2}
            maxLength={2000}
            disabled={!canSend || sending}
            value={draft}
            onChange={(e) => setDraft(e.target.value)}
            placeholder="Nhập câu hỏi hoặc nội dung làm rõ quy cách..."
            aria-label="Nội dung tin nhắn làm rõ"
            className="flex-1 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3.5 py-2 text-sm text-[#0F172A] placeholder:text-[#64748B]/70 focus:border-[#2563EB] focus:outline-none focus:ring-2 focus:ring-[#2563EB]/20 disabled:bg-[#F8FAFC] disabled:text-[#64748B]"
          />
          <button
            type="submit"
            disabled={!canSend || sending || !draft.trim()}
            className="inline-flex shrink-0 items-center justify-center gap-2 rounded-lg bg-[#2563EB] px-4 py-2.5 text-sm font-medium text-white hover:bg-[#1D4ED8] disabled:opacity-50"
          >
            <Send className="h-4 w-4" aria-hidden="true" />
            {sending ? 'Đang gửi...' : 'Gửi tin nhắn'}
          </button>
        </div>
      </form>
    </div>
  );
}
