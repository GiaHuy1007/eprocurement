import { useCallback, useEffect, useState } from 'react';
import { ApiClientError } from '../../api/client';
import {
  listBuyerRfqMessages,
  listBuyerRfqMessageThreads,
  sendBuyerRfqMessage,
} from '../../api/messageApi';
import RfqMessageThreadPanel from '../../components/RfqMessageThreadPanel';
import type { BuyerMessageThreadSummary, RfqMessage } from '../../types/message';
import type { RfqStatus } from '../../types/rfq';

const POLL_INTERVAL_MS = 12_000;

export default function BuyerRfqMessagesTab({
  rfqId,
  rfqStatus,
}: {
  rfqId: number;
  rfqStatus: RfqStatus;
}) {
  const [threads, setThreads] = useState<BuyerMessageThreadSummary[]>([]);
  const [selectedSupplierId, setSelectedSupplierId] = useState<number | null>(null);
  const [messages, setMessages] = useState<RfqMessage[]>([]);
  const [loadingThreads, setLoadingThreads] = useState(true);
  const [loadingMessages, setLoadingMessages] = useState(false);
  const [refreshing, setRefreshing] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadThreads = useCallback(async (silent = false) => {
    if (!silent) setLoadingThreads(true);
    try {
      const data = await listBuyerRfqMessageThreads(rfqId);
      setThreads(data);
      setSelectedSupplierId((prev) =>
        prev && data.some((t) => t.supplierOrgId === prev)
          ? prev
          : (data.length > 0 ? data[0].supplierOrgId : null),
      );
    } catch (err) {
      if (!silent) {
        setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải danh sách luồng trao đổi.');
      }
    } finally {
      if (!silent) setLoadingThreads(false);
    }
  }, [rfqId]);

  const loadMessages = useCallback(async (supplierOrgId: number, silent = false) => {
    if (!silent) setLoadingMessages(true);
    else setRefreshing(true);
    try {
      const data = await listBuyerRfqMessages(rfqId, supplierOrgId);
      setMessages(data);
      if (!silent) setErrorMsg(null);
    } catch (err) {
      if (!silent) {
        setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải tin nhắn.');
      }
    } finally {
      if (!silent) setLoadingMessages(false);
      else setRefreshing(false);
    }
  }, [rfqId]);

  useEffect(() => {
    void loadThreads(false);
  }, [loadThreads]);

  useEffect(() => {
    if (!selectedSupplierId) {
      setMessages([]);
      return;
    }
    let cancelled = false;
    setLoadingMessages(true);
    listBuyerRfqMessages(rfqId, selectedSupplierId)
      .then((data) => {
        if (!cancelled) {
          setMessages(data);
          setErrorMsg(null);
        }
      })
      .catch((err) => {
        if (!cancelled) {
          setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải tin nhắn.');
        }
      })
      .finally(() => {
        if (!cancelled) setLoadingMessages(false);
      });

    const intervalId = window.setInterval(() => {
      void loadMessages(selectedSupplierId, true);
      void loadThreads(true);
    }, POLL_INTERVAL_MS);

    return () => {
      cancelled = true;
      window.clearInterval(intervalId);
    };
  }, [rfqId, selectedSupplierId, loadMessages, loadThreads]);

  async function handleSend(content: string) {
    if (!selectedSupplierId) return;
    setErrorMsg(null);
    try {
      await sendBuyerRfqMessage(rfqId, selectedSupplierId, content);
      await Promise.all([loadMessages(selectedSupplierId, true), loadThreads(true)]);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể gửi tin nhắn.');
      throw err;
    }
  }

  const activeThread = threads.find((t) => t.supplierOrgId === selectedSupplierId) ?? null;
  const canSend = rfqStatus !== 'DRAFT' && rfqStatus !== 'CANCELLED' && rfqStatus !== 'CLOSED';

  if (loadingThreads) {
    return <p className="py-10 text-sm text-[#64748B]">Đang tải các luồng trao đổi...</p>;
  }

  if (threads.length === 0) {
    return (
      <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-8 text-center">
        <p className="text-sm font-medium text-[#0F172A]">Chưa có nhà cung cấp nào được mời.</p>
        <p className="mt-1 text-xs text-[#64748B]">
          Mỗi luồng tin nhắn làm rõ sẽ được tách riêng sau khi bạn mời nhà cung cấp tham gia RFQ.
        </p>
      </div>
    );
  }

  return (
    <div className="grid grid-cols-1 gap-5 lg:grid-cols-12">
      <aside className="space-y-2 lg:col-span-4">
        <p className="text-xs font-medium text-[#64748B]">
          Luồng trao đổi riêng theo từng NCC ({threads.length})
        </p>
        {threads.map((t) => {
          const active = t.supplierOrgId === selectedSupplierId;
          return (
            <button
              key={t.supplierOrgId}
              type="button"
              onClick={() => setSelectedSupplierId(t.supplierOrgId)}
              className={`w-full rounded-lg border p-3.5 text-left transition-colors ${
                active
                  ? 'border-[#2563EB] bg-[#EFF6FF]/60'
                  : 'border-[#E2E8F0] bg-[#FFFFFF] hover:bg-[#F8FAFC]'
              }`}
            >
              <div className="flex items-center justify-between gap-2">
                <span className="truncate text-sm font-semibold text-[#0F172A]">
                  {t.supplierName}
                </span>
                <span className="whitespace-nowrap rounded-full border border-[#E2E8F0] bg-[#FFFFFF] px-2 py-0.5 text-[11px] font-medium tabular-nums text-[#0F172A]">
                  {t.messageCount}
                </span>
              </div>
              <p className="mt-1 truncate text-xs text-[#64748B]">
                {t.lastMessagePreview ?? 'Chưa có tin nhắn'}
              </p>
            </button>
          );
        })}
      </aside>

      <div className="lg:col-span-8">
        {activeThread && (
          <RfqMessageThreadPanel
            title={`Trao đổi với ${activeThread.supplierName}`}
            subtitle={`MST ${activeThread.supplierTaxCode} · Riêng tư 1-1`}
            messages={messages}
            loading={loadingMessages}
            refreshing={refreshing}
            canSend={canSend}
            disabledReason="Không thể gửi tin nhắn mới khi RFQ đang ở trạng thái DRAFT, CLOSED hoặc CANCELLED."
            errorMsg={errorMsg}
            onRefresh={() => {
              void loadMessages(activeThread.supplierOrgId, true);
              void loadThreads(true);
            }}
            onSend={handleSend}
          />
        )}
      </div>
    </div>
  );
}
