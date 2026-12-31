import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Info } from 'lucide-react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { ApiClientError } from '../../api/client';
import { getSupplierDashboard } from '../../api/dashboardApi';
import type { SupplierDashboard } from '../../types/dashboard';
import { PO_STATUS_LABEL } from '../../types/po';

export default function SupplierDashboardPage() {
  const [includeDemo, setIncludeDemo] = useState(true);
  const [data, setData] = useState<SupplierDashboard | null>(null);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setErrorMsg(null);
    getSupplierDashboard(includeDemo)
      .then((res) => {
        if (!cancelled) setData(res);
      })
      .catch((err) => {
        if (!cancelled) {
          setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải dữ liệu tổng quan.');
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [includeDemo]);

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 lg:flex-row lg:items-start lg:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-[#0F172A]">Tổng quan nhà cung cấp</h1>
          <p className="mt-1 text-sm text-[#64748B]">
            Thống kê trực tiếp từ các RFQ được mời, báo giá của riêng bạn và đơn hàng (PO) đã nhận.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <div className="inline-flex rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-0.5 text-xs">
            <button
              type="button"
              onClick={() => setIncludeDemo(true)}
              className={`whitespace-nowrap rounded-md px-3 py-1.5 font-medium transition-colors ${
                includeDemo
                  ? 'bg-[#EFF6FF] text-[#2563EB]'
                  : 'text-[#64748B] hover:text-[#0F172A]'
              }`}
            >
              Tất cả (gồm demo)
            </button>
            <button
              type="button"
              onClick={() => setIncludeDemo(false)}
              className={`whitespace-nowrap rounded-md px-3 py-1.5 font-medium transition-colors ${
                !includeDemo
                  ? 'bg-[#EFF6FF] text-[#2563EB]'
                  : 'text-[#64748B] hover:text-[#0F172A]'
              }`}
            >
              Chỉ dữ liệu thực tế
            </button>
          </div>
          <Link
            to="/supplier/rfqs"
            className="rounded-lg bg-[#2563EB] px-4 py-2 text-sm font-medium text-white hover:bg-[#1D4ED8]"
          >
            Xem RFQ được mời
          </Link>
        </div>
      </div>

      {data?.containsDemoData && (
        <div className="flex items-start gap-2.5 rounded-lg border border-[#BFDBFE] bg-[#EFF6FF] px-4 py-3 text-xs text-[#0F172A]">
          <Info className="mt-0.5 h-4 w-4 shrink-0 text-[#2563EB]" aria-hidden="true" />
          <p>
            <strong>Có bao gồm dữ liệu demo:</strong> Một số RFQ/PO được gắn nhãn <code>is_demo_data</code> để phục vụ trình diễn prototype. Chọn <strong>Chỉ dữ liệu thực tế</strong> để loại trừ.
          </p>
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

      {loading && !data ? (
        <p className="py-10 text-sm text-[#64748B]">Đang tải số liệu tổng quan...</p>
      ) : data ? (
        <>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-5">
              <p className="text-xs font-medium text-[#64748B]">RFQ được mời</p>
              <p className="mt-2 text-2xl font-bold tabular-nums text-[#0F172A]">
                {data.invitedRfqCount.toLocaleString('vi-VN')}
              </p>
              <p className="mt-1 text-xs tabular-nums text-[#2563EB]">
                {data.openUnquotedRfqCount} đang chờ nộp báo giá
              </p>
            </div>

            <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-5">
              <p className="text-xs font-medium text-[#64748B]">Báo giá đã gửi</p>
              <p className="mt-2 text-2xl font-bold tabular-nums text-[#0F172A]">
                {data.totalQuotations.toLocaleString('vi-VN')}
              </p>
              <p className="mt-1 text-xs tabular-nums text-[#64748B]">
                Tỷ lệ trúng thầu: {data.winRatePercent.toFixed(1)}%
              </p>
            </div>

            <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-5">
              <p className="text-xs font-medium text-[#64748B]">PO nhận được</p>
              <p className="mt-2 text-2xl font-bold tabular-nums text-[#0F172A]">
                {data.totalPos.toLocaleString('vi-VN')}
              </p>
              <p className="mt-1 text-xs tabular-nums text-[#64748B]">
                {data.completedPos} đơn đã hoàn tất
              </p>
            </div>

            <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-5">
              <p className="text-xs font-medium text-[#64748B]">Tổng giá trị PO</p>
              <p className="mt-2 text-xl font-bold tabular-nums text-[#0F172A]">
                {data.totalPoValue.toLocaleString('vi-VN')} đ
              </p>
              <p className="mt-1 text-xs text-[#64748B]">Không gồm PO đã hủy</p>
            </div>
          </div>

          <div className="grid grid-cols-1 gap-5 xl:grid-cols-2">
            <section className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6">
              <h2 className="text-sm font-semibold text-[#0F172A]">Báo giá của bạn theo trạng thái</h2>
              <div className="mt-4 h-64 w-full">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={data.quotationsByStatus} margin={{ top: 8, right: 12, left: -12, bottom: 8 }}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" vertical={false} />
                    <XAxis dataKey="label" tick={{ fontSize: 11, fill: '#64748B' }} />
                    <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: '#64748B' }} />
                    <Tooltip
                      formatter={(value) => [
                        `${typeof value === 'number' ? value : String(value ?? '')} báo giá`,
                        'Số lượng',
                      ]}
                    />
                    <Bar dataKey="count" fill="#2563EB" radius={[4, 4, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </section>

            <section className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6">
              <div className="flex items-center justify-between">
                <h2 className="text-sm font-semibold text-[#0F172A]">PO nhận gần đây</h2>
                <Link to="/supplier/pos" className="text-xs font-medium text-[#2563EB] hover:underline">
                  Xem tất cả
                </Link>
              </div>
              {data.recentPos.length === 0 ? (
                <p className="mt-4 text-xs text-[#64748B]">Chưa có đơn hàng (PO) nào được phát hành cho bạn.</p>
              ) : (
                <ul className="mt-4 divide-y divide-[#E2E8F0] text-sm">
                  {data.recentPos.map((po) => (
                    <li key={po.id} className="flex items-center justify-between gap-3 py-3">
                      <div className="min-w-0">
                        <div className="flex flex-wrap items-center gap-2">
                          <Link
                            to={`/supplier/pos/${po.id}`}
                            className="font-semibold tabular-nums text-[#2563EB] hover:underline"
                          >
                            {po.poNumber}
                          </Link>
                          {po.isDemoData && (
                            <span className="whitespace-nowrap rounded-full border border-[#E2E8F0] bg-[#F8FAFC] px-2 py-0.5 text-[11px] font-medium text-[#64748B]">
                              Dữ liệu demo
                            </span>
                          )}
                        </div>
                        <p className="truncate text-xs text-[#64748B]">
                          {po.counterpartyName} ·{' '}
                          <span className="tabular-nums">{po.totalAmount.toLocaleString('vi-VN')} đ</span>
                        </p>
                      </div>
                      <span className="whitespace-nowrap rounded-full border border-[#E2E8F0] bg-[#FFFFFF] px-2.5 py-0.5 text-xs font-medium text-[#0F172A]">
                        {PO_STATUS_LABEL[po.status]}
                      </span>
                    </li>
                  ))}
                </ul>
              )}
            </section>
          </div>
        </>
      ) : null}
    </div>
  );
}
