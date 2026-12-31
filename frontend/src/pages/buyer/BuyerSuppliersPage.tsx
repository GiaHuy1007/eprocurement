import { useCallback, useEffect, useState } from 'react';
import { Download, Search, Star } from 'lucide-react';
import { ApiClientError, apiDownloadFile } from '../../api/client';
import {
  getBuyerSupplierDetail,
  listBuyerSuppliers,
  listSupplierCategories,
} from '../../api/supplierDirectoryApi';
import type { BuyerSupplierDetail, BuyerSupplierSummary } from '../../types/supplierDirectory';

function formatDate(iso: string): string {
  try {
    return new Date(iso).toLocaleDateString('vi-VN');
  } catch {
    return iso;
  }
}

export default function BuyerSuppliersPage() {
  const [suppliers, setSuppliers] = useState<BuyerSupplierSummary[]>([]);
  const [categories, setCategories] = useState<string[]>([]);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [detail, setDetail] = useState<BuyerSupplierDetail | null>(null);
  const [searchInput, setSearchInput] = useState('');
  const [categoryFilter, setCategoryFilter] = useState('');
  const [loadingList, setLoadingList] = useState(true);
  const [loadingDetail, setLoadingDetail] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadList = useCallback(async () => {
    setLoadingList(true);
    setErrorMsg(null);
    try {
      const [list, cats] = await Promise.all([
        listBuyerSuppliers({
          category: categoryFilter || undefined,
          q: searchInput.trim() || undefined,
        }),
        listSupplierCategories(),
      ]);
      setSuppliers(list);
      setCategories(cats);
      setSelectedId((prev) =>
        prev && list.some((s) => s.id === prev) ? prev : (list[0]?.id ?? null),
      );
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải danh bạ nhà cung cấp.');
    } finally {
      setLoadingList(false);
    }
  }, [categoryFilter, searchInput]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadList();
    }, 180);
    return () => window.clearTimeout(timer);
  }, [loadList]);

  useEffect(() => {
    if (!selectedId) {
      setDetail(null);
      return;
    }
    let active = true;
    setLoadingDetail(true);
    getBuyerSupplierDetail(selectedId)
      .then((res) => {
        if (active) setDetail(res);
      })
      .catch((err) => {
        if (active) {
          setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải chi tiết nhà cung cấp.');
        }
      })
      .finally(() => {
        if (active) setLoadingDetail(false);
      });
    return () => {
      active = false;
    };
  }, [selectedId]);

  async function handleDownload(fileId: number, filename: string) {
    setErrorMsg(null);
    try {
      await apiDownloadFile(fileId, filename);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải tệp chứng nhận.');
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-[#0F172A]">Danh bạ nhà cung cấp</h1>
          <p className="mt-1 text-sm text-[#64748B]">
            Chỉ hiển thị nhà cung cấp đã được Admin xác minh; lịch sử giao dịch của Buyer khác được ẩn danh.
          </p>
        </div>

        <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
          <div className="relative w-full sm:min-w-[260px]">
            <Search
              className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#64748B]"
              aria-hidden="true"
            />
            <input
              type="search"
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              placeholder="Tìm tên NCC, MST, sản phẩm..."
              aria-label="Tìm nhà cung cấp"
              className="w-full rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] py-2 pl-9 pr-3 text-sm text-[#0F172A] focus:border-[#2563EB] focus:outline-none focus:ring-2 focus:ring-[#2563EB]/20"
            />
          </div>

          <select
            value={categoryFilter}
            onChange={(e) => setCategoryFilter(e.target.value)}
            aria-label="Lọc theo nhóm hàng"
            className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3 py-2 text-sm text-[#0F172A] focus:border-[#2563EB] focus:outline-none"
          >
            <option value="">Tất cả nhóm hàng</option>
            {categories.map((cat) => (
              <option key={cat} value={cat}>
                {cat}
              </option>
            ))}
          </select>
        </div>
      </div>

      {errorMsg && (
        <div
          role="alert"
          className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-3 text-sm text-[#0F172A]"
        >
          {errorMsg}
        </div>
      )}

      <div className="grid grid-cols-1 gap-5 xl:grid-cols-12">
        <section className="overflow-hidden rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] xl:col-span-7">
          <div className="flex items-center justify-between border-b border-[#E2E8F0] px-5 py-3.5">
            <h2 className="text-sm font-semibold text-[#0F172A]">Nhà cung cấp đã xác minh</h2>
            <span className="text-xs tabular-nums text-[#64748B]">{suppliers.length} nhà cung cấp</span>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-[#E2E8F0] bg-[#F8FAFC] text-xs font-medium text-[#64748B]">
                <tr>
                  <th className="px-5 py-3">Nhà cung cấp</th>
                  <th className="px-4 py-3">Nhóm hàng</th>
                  <th className="px-4 py-3 text-right">Đánh giá</th>
                  <th className="px-5 py-3 text-right">PO của tôi</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#E2E8F0]">
                {loadingList ? (
                  <tr>
                    <td colSpan={4} className="px-5 py-8 text-center text-sm text-[#64748B]">
                      Đang tải danh bạ...
                    </td>
                  </tr>
                ) : suppliers.length === 0 ? (
                  <tr>
                    <td colSpan={4} className="px-5 py-8 text-center text-sm text-[#64748B]">
                      Chưa có nhà cung cấp đã xác minh phù hợp bộ lọc.
                    </td>
                  </tr>
                ) : (
                  suppliers.map((sup) => (
                    <tr
                      key={sup.id}
                      onClick={() => setSelectedId(sup.id)}
                      className={`cursor-pointer transition-colors ${
                        sup.id === selectedId ? 'bg-[#EFF6FF]/70' : 'hover:bg-[#F8FAFC]'
                      }`}
                    >
                      <td className="px-5 py-3.5">
                        <p className="font-medium text-[#0F172A]">{sup.name}</p>
                        <p className="text-xs tabular-nums text-[#64748B]">MST {sup.taxCode}</p>
                      </td>
                      <td className="px-4 py-3.5 text-xs text-[#64748B]">
                        {sup.categories || '—'}
                      </td>
                      <td className="px-4 py-3.5 text-right text-xs tabular-nums text-[#0F172A]">
                        {sup.averageRating !== null ? (
                          <span className="inline-flex items-center gap-1 font-medium">
                            <Star className="h-3.5 w-3.5 text-[#2563EB]" aria-hidden="true" />
                            {sup.averageRating.toFixed(1)}
                            <span className="text-[#64748B]">({sup.reviewCount})</span>
                          </span>
                        ) : (
                          <span className="text-[#64748B]">—</span>
                        )}
                      </td>
                      <td className="px-5 py-3.5 text-right text-xs font-medium tabular-nums text-[#0F172A]">
                        {sup.myPoCount}
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </section>

        <section className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6 xl:col-span-5">
          {loadingDetail ? (
            <p className="py-12 text-center text-sm text-[#64748B]">Đang tải chi tiết...</p>
          ) : !detail ? (
            <p className="py-12 text-center text-sm text-[#64748B]">
              Chọn một nhà cung cấp để xem hồ sơ, chứng nhận và lịch sử đánh giá.
            </p>
          ) : (
            <div className="space-y-5">
              <div className="flex items-start justify-between gap-3">
                <div>
                  <p className="text-xs font-medium text-[#64748B]">
                    MST {detail.taxCode}
                    {detail.isDemoData ? ' · Dữ liệu demo' : ''}
                  </p>
                  <h2 className="mt-1 text-lg font-bold text-[#0F172A]">{detail.name}</h2>
                </div>
                <span className="inline-flex items-center gap-1 whitespace-nowrap rounded-full border border-[#BFDBFE] bg-[#EFF6FF] px-2.5 py-0.5 text-xs font-medium tabular-nums text-[#2563EB]">
                  <Star className="h-3.5 w-3.5" aria-hidden="true" />
                  {detail.averageRating !== null
                    ? `${detail.averageRating.toFixed(1)}/5 (${detail.reviewCount})`
                    : 'Chưa đánh giá'}
                </span>
              </div>

              <dl className="space-y-2.5 border-t border-[#E2E8F0] pt-4 text-sm">
                <div className="flex justify-between gap-4">
                  <dt className="shrink-0 text-[#64748B]">Người liên hệ</dt>
                  <dd className="text-right font-medium text-[#0F172A]">
                    {detail.contactPerson || '—'}
                  </dd>
                </div>
                <div className="flex justify-between gap-4">
                  <dt className="shrink-0 text-[#64748B]">Email / SĐT</dt>
                  <dd className="text-right font-medium text-[#0F172A]">
                    {detail.email} · {detail.phone || '—'}
                  </dd>
                </div>
                <div className="flex justify-between gap-4">
                  <dt className="shrink-0 text-[#64748B]">Địa chỉ</dt>
                  <dd className="text-right font-medium text-[#0F172A]">{detail.address || '—'}</dd>
                </div>
                <div className="flex justify-between gap-4">
                  <dt className="shrink-0 text-[#64748B]">Nhóm hàng</dt>
                  <dd className="text-right font-medium text-[#0F172A]">
                    {detail.categories || '—'}
                  </dd>
                </div>
                {detail.productsServices && (
                  <div>
                    <dt className="text-xs text-[#64748B]">Sản phẩm / dịch vụ</dt>
                    <dd className="mt-0.5 text-sm text-[#0F172A]">{detail.productsServices}</dd>
                  </div>
                )}
                {detail.capabilities && (
                  <div>
                    <dt className="text-xs text-[#64748B]">Năng lực cung ứng</dt>
                    <dd className="mt-0.5 text-sm text-[#0F172A]">{detail.capabilities}</dd>
                  </div>
                )}
                <div className="flex justify-between gap-4 pt-1">
                  <dt className="text-[#64748B]">Số PO với doanh nghiệp bạn</dt>
                  <dd className="font-semibold tabular-nums text-[#0F172A]">{detail.myPoCount}</dd>
                </div>
              </dl>

              <div className="space-y-2 border-t border-[#E2E8F0] pt-4">
                <p className="text-xs font-medium text-[#64748B]">Hồ sơ chứng nhận</p>
                {detail.certificates.length === 0 ? (
                  <p className="text-xs text-[#64748B]">Chưa có chứng nhận đính kèm.</p>
                ) : (
                  detail.certificates.map((cert) => (
                    <button
                      key={cert.id}
                      type="button"
                      onClick={() => void handleDownload(cert.id, cert.originalFilename)}
                      className="flex w-full items-center justify-between rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3.5 py-2 text-left text-xs font-medium text-[#0F172A] hover:bg-[#F8FAFC]"
                    >
                      <span className="truncate">{cert.originalFilename}</span>
                      <Download className="ml-2 h-3.5 w-3.5 shrink-0 text-[#64748B]" aria-hidden="true" />
                    </button>
                  ))
                )}
              </div>

              <div className="space-y-3 border-t border-[#E2E8F0] pt-4">
                <p className="text-xs font-medium text-[#64748B]">
                  Lịch sử đánh giá ({detail.reviews.length})
                </p>
                {detail.reviews.length === 0 ? (
                  <p className="text-xs text-[#64748B]">Chưa có đánh giá sau đơn đặt hàng nào.</p>
                ) : (
                  <ul className="space-y-2.5">
                    {detail.reviews.map((review) => (
                      <li
                        key={review.id}
                        className="rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] p-3 text-xs"
                      >
                        <div className="flex items-center justify-between gap-2">
                          <span className="font-medium text-[#0F172A]">{review.reviewerLabel}</span>
                          <span className="tabular-nums text-[#64748B]">
                            {review.rating}/5 · {formatDate(review.createdAt)}
                          </span>
                        </div>
                        {review.comment && (
                          <p className="mt-1.5 leading-relaxed text-[#0F172A]">{review.comment}</p>
                        )}
                      </li>
                    ))}
                  </ul>
                )}
              </div>
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
