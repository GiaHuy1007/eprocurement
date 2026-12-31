import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Info, Plus } from 'lucide-react';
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
import { getBuyerDashboard } from '../../api/dashboardApi';
import type { BuyerDashboard } from '../../types/dashboard';
import { RFQ_STATUS_LABEL } from '../../types/rfq';

function formatMoneyShort(val: number): string {
  if (val >= 1_000_000_000) return `${(val / 1_000_000_000).toFixed(1)} tỷ`;
  if (val >= 1_000_000) return `${(val / 1_000_000).toFixed(1)} tr`;
  if (val >= 1_000) return `${Math.round(val / 1_000)}k`;
  return String(val);
}

export default function BuyerDashboardPage() {
  const [includeDemo, setIncludeDemo] = useState(true);
  const [data, setData] = useState<BuyerDashboard | null>(null);
  const [loading, setLoading] = useState(true);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setErrorMsg(null);
    getBuyerDashboard(includeDemo)
      .then((res) => {
        if (!cancelled) setData(res);
      })
      .catch((err) => {
        if (!cancelled) {
          setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải dữ liệu Dashboard.');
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
          <h1 className="text-2xl font-bold tracking-tight text-[#0F172A]">Dashboard thu mua</h1>
          <p className="mt-1 text-sm text-[#64748B]">
            Số liệu được tổng hợp trực tiếp từ cơ sở dữ liệu theo đúng doanh nghiệp của bạn.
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
            to="/buyer/rfqs/new"
            className="inline-flex items-center gap-1.5 rounded-lg bg-[#2563EB] px-4 py-2 text-sm font-medium text-white hover:bg-[#1D4ED8]"
          >
            <Plus className="h-4 w-4" aria-hidden="true" />
            Tạo RFQ mới
          </Link>
        </div>
      </div>

      {data?.containsDemoData && (
        <div className="flex items-start gap-2.5 rounded-lg border border-[#BFDBFE] bg-[#EFF6FF] px-4 py-3 text-xs text-[#0F172A]">
          <Info className="mt-0.5 h-4 w-4 shrink-0 text-[#2563EB]" aria-hidden="true" />
          <p>
            <strong>Có bao gồm dữ liệu demo:</strong> Thống kê đang tính{' '}
            <span className="tabular-nums font-semibold">{data.demoRfqCount}</span> RFQ demo và{' '}
            <span className="tabular-nums font-semibold">{data.demoPoCount}</span> PO demo (gắn nhãn{' '}
            <code>is_demo_data</code>). Chuyển sang chế độ <strong>Chỉ dữ liệu thực tế</strong> để loại trừ.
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
        <p className="py-10 text-sm text-[#64748B]">Đang tải số liệu báo cáo...</p>
      ) : data ? (
        <>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-5">
            <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-5">
              <p className="text-xs font-medium text-[#64748B]">Tổng số RFQ</p>
              <p className="mt-2 text-2xl font-bold tabular-nums text-[#0F172A]">
                {data.totalRfqs.toLocaleString('vi-VN')}
              </p>
              <p className="mt-1 text-xs text-[#64748B]">
                {data.demoRfqCount > 0 ? `${data.demoRfqCount} demo` : '100% thực tế'}
              </p>
            </div>

            <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-5">
              <p className="text-xs font-medium text-[#64748B]">Tỷ lệ NCC phản hồi</p>
              <p className="mt-2 text-2xl font-bold tabular-nums text-[#2563EB]">
                {data.supplierResponseRatePercent.toFixed(1)}%
              </p>
              <p className="mt-1 text-xs tabular-nums text-[#64748B]">
                {data.totalQuotationsReceived}/{data.totalInvitations} lượt mời
              </p>
            </div>

            <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-5">
              <p className="text-xs font-medium text-[#64748B]">Số PO đã tạo</p>
              <p className="mt-2 text-2xl font-bold tabular-nums text-[#0F172A]">
                {data.totalPos.toLocaleString('vi-VN')}
              </p>
              <p className="mt-1 text-xs text-[#64748B]">
                {data.demoPoCount > 0 ? `${data.demoPoCount} demo` : '100% thực tế'}
              </p>
            </div>

            <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-5">
              <p className="text-xs font-medium text-[#64748B]">Tổng giá trị mua hàng</p>
              <p className="mt-2 text-xl font-bold tabular-nums text-[#0F172A]">
                {data.totalPoValue.toLocaleString('vi-VN')} đ
              </p>
              <p className="mt-1 text-xs text-[#64748B]">Không gồm PO đã hủy</p>
            </div>

            <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-5">
              <p className="text-xs font-medium text-[#64748B]">Thời gian xử lý TB</p>
              <p className="mt-2 text-2xl font-bold tabular-nums text-[#0F172A]">
                {data.avgProcessingHours !== null ? `${data.avgProcessingHours.toFixed(1)} giờ` : 'Chưa có'}
              </p>
              <p className="mt-1 text-xs text-[#64748B]">Từ tạo RFQ đến tạo PO</p>
            </div>
          </div>

          <div className="grid grid-cols-1 gap-5 xl:grid-cols-2">
            <section className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6">
              <h2 className="text-sm font-semibold text-[#0F172A]">RFQ theo trạng thái</h2>
              <div className="mt-4 h-64 w-full">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={data.rfqsByStatus} margin={{ top: 8, right: 12, left: -12, bottom: 20 }}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" vertical={false} />
                    <XAxis
                      dataKey="label"
                      tick={{ fontSize: 11, fill: '#64748B' }}
                      interval={0}
                      angle={-20}
                      textAnchor="end"
                      height={50}
                    />
                    <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: '#64748B' }} />
                    <Tooltip
                      formatter={(value) => [
                        `${typeof value === 'number' ? value : String(value ?? '')} RFQ`,
                        'Số lượng',
                      ]}
                    />
                    <Bar dataKey="count" fill="#2563EB" radius={[4, 4, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </section>

            <section className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6">
              <h2 className="text-sm font-semibold text-[#0F172A]">Giá trị PO theo tháng (VND)</h2>
              {data.monthlyPoSpend.length === 0 ? (
                <div className="flex h-64 items-center justify-center text-xs text-[#64748B]">
                  Chưa có dữ liệu đơn đặt hàng (PO) trong phạm vi lọc hiện tại.
                </div>
              ) : (
                <div className="mt-4 h-64 w-full">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={data.monthlyPoSpend} margin={{ top: 8, right: 12, left: 0, bottom: 8 }}>
                      <CartesianGrid strokeDasharray="3 3" stroke="#E2E8F0" vertical={false} />
                      <XAxis dataKey="month" tick={{ fontSize: 11, fill: '#64748B' }} />
                      <YAxis tickFormatter={formatMoneyShort} tick={{ fontSize: 11, fill: '#64748B' }} />
                      <Tooltip
                        formatter={(value) => [
                          typeof value === 'number'
                            ? `${value.toLocaleString('vi-VN')} đ`
                            : String(value ?? ''),
                          'Tổng giá trị',
                        ]}
                      />
                      <Bar dataKey="totalAmount" fill="#0F172A" radius={[4, 4, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              )}
            </section>
          </div>

          <div className="grid grid-cols-1 gap-5 xl:grid-cols-2">
            <section className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6">
              <h2 className="text-sm font-semibold text-[#0F172A]">Top nhà cung cấp theo giá trị PO</h2>
              {data.topSuppliers.length === 0 ? (
                <p className="mt-4 text-xs text-[#64748B]">Chưa có giao dịch PO nào.</p>
              ) : (
                <ul className="mt-4 divide-y divide-[#E2E8F0] text-sm">
                  {data.topSuppliers.map((sup) => (
                    <li key={sup.supplierOrgId} className="flex items-center justify-between gap-3 py-3">
                      <div className="min-w-0">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="truncate font-medium text-[#0F172A]">{sup.supplierName}</span>
                          {sup.isDemoData && (
                            <span className="whitespace-nowrap rounded-full border border-[#E2E8F0] bg-[#F8FAFC] px-2 py-0.5 text-[11px] font-medium text-[#64748B]">
                              Dữ liệu demo
                            </span>
                          )}
                        </div>
                        <p className="text-xs tabular-nums text-[#64748B]">{sup.poCount} đơn PO</p>
                      </div>
                      <span className="shrink-0 font-semibold tabular-nums text-[#0F172A]">
                        {sup.totalSpend.toLocaleString('vi-VN')} đ
                      </span>
                    </li>
                  ))}
                </ul>
              )}
            </section>

            <section className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6">
              <div className="flex items-center justify-between">
                <h2 className="text-sm font-semibold text-[#0F172A]">RFQ gần đây</h2>
                <Link to="/buyer/rfqs" className="text-xs font-medium text-[#2563EB] hover:underline">
                  Xem tất cả
                </Link>
              </div>
              {data.recentRfqs.length === 0 ? (
                <p className="mt-4 text-xs text-[#64748B]">Chưa có RFQ nào.</p>
              ) : (
                <ul className="mt-4 divide-y divide-[#E2E8F0] text-sm">
                  {data.recentRfqs.map((r) => (
                    <li key={r.id} className="flex items-center justify-between gap-3 py-3">
                      <div className="min-w-0">
                        <div className="flex flex-wrap items-center gap-2">
                          <Link
                            to={`/buyer/rfqs/${r.id}`}
                            className="font-semibold tabular-nums text-[#2563EB] hover:underline"
                          >
                            {r.code}
                          </Link>
                          {r.isDemoData && (
                            <span className="whitespace-nowrap rounded-full border border-[#E2E8F0] bg-[#F8FAFC] px-2 py-0.5 text-[11px] font-medium text-[#64748B]">
                              Dữ liệu demo
                            </span>
                          )}
                        </div>
                        <p className="truncate text-xs text-[#64748B]">{r.title}</p>
                      </div>
                      <span className="whitespace-nowrap rounded-full border border-[#E2E8F0] bg-[#FFFFFF] px-2.5 py-0.5 text-xs font-medium text-[#0F172A]">
                        {RFQ_STATUS_LABEL[r.status]}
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
