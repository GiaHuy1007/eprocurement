import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Download, Star, UploadCloud } from 'lucide-react';
import { ApiClientError, apiDownloadFile, apiUploadFile } from '../../api/client';
import {
  getOwnSupplierProfile,
  updateOwnSupplierProfile,
} from '../../api/supplierDirectoryApi';
import { useAuth } from '../../auth/AuthContext';
import type { SupplierProfile } from '../../types/supplierDirectory';

const INPUT_CLASS =
  'mt-1.5 w-full rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3.5 py-2.5 text-sm text-[#0F172A] placeholder:text-[#64748B]/70 focus:border-[#2563EB] focus:outline-none focus:ring-2 focus:ring-[#2563EB]/20';

export default function SupplierProfilePage() {
  const { refreshUser } = useAuth();
  const [profile, setProfile] = useState<SupplierProfile | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const [contactPerson, setContactPerson] = useState('');
  const [phone, setPhone] = useState('');
  const [address, setAddress] = useState('');
  const [categories, setCategories] = useState('');
  const [productsServices, setProductsServices] = useState('');
  const [capabilities, setCapabilities] = useState('');

  const hydrate = useCallback((data: SupplierProfile) => {
    setProfile(data);
    setContactPerson(data.contactPerson ?? '');
    setPhone(data.phone ?? '');
    setAddress(data.address ?? '');
    setCategories(data.categories ?? '');
    setProductsServices(data.productsServices ?? '');
    setCapabilities(data.capabilities ?? '');
  }, []);

  const loadProfile = useCallback(async () => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const data = await getOwnSupplierProfile();
      hydrate(data);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải hồ sơ doanh nghiệp.');
    } finally {
      setLoading(false);
    }
  }, [hydrate]);

  useEffect(() => {
    void loadProfile();
  }, [loadProfile]);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setSaving(true);
    setFeedback(null);
    setErrorMsg(null);
    try {
      const updated = await updateOwnSupplierProfile({
        contactPerson,
        phone,
        address,
        categories,
        productsServices: productsServices || undefined,
        capabilities: capabilities || undefined,
      });
      hydrate(updated);
      setFeedback('Đã cập nhật hồ sơ nhà cung cấp.');
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể cập nhật hồ sơ.');
    } finally {
      setSaving(false);
    }
  }

  async function handleUploadCert(file: File | null) {
    if (!file || !profile) return;
    setUploading(true);
    setFeedback(null);
    setErrorMsg(null);
    try {
      await apiUploadFile('ORG_CERT', profile.id, file);
      await Promise.all([loadProfile(), refreshUser()]);
      setFeedback('Đã tải lên hồ sơ chứng nhận.');
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải lên chứng nhận.');
    } finally {
      setUploading(false);
    }
  }

  async function handleDownload(fileId: number, filename: string) {
    setErrorMsg(null);
    try {
      await apiDownloadFile(fileId, filename);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải tệp.');
    }
  }

  if (loading) {
    return <p className="py-10 text-sm text-[#64748B]">Đang tải hồ sơ doanh nghiệp...</p>;
  }

  if (!profile) {
    return (
      <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6 text-sm text-[#0F172A]">
        {errorMsg ?? 'Không tìm thấy hồ sơ nhà cung cấp.'}
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-[#0F172A]">Hồ sơ doanh nghiệp</h1>
          <p className="mt-1 text-sm text-[#64748B]">
            Cập nhật thông tin liên hệ, nhóm hàng cung cấp và hồ sơ năng lực để Buyer dễ tìm thấy bạn.
          </p>
        </div>

        <div className="inline-flex items-center gap-2 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-2 text-sm">
          <Star className="h-4 w-4 text-[#2563EB]" aria-hidden="true" />
          <span className="font-semibold tabular-nums text-[#0F172A]">
            {profile.averageRating !== null ? `${profile.averageRating.toFixed(1)}/5` : 'Chưa có'}
          </span>
          <span className="text-xs text-[#64748B]">({profile.reviewCount} đánh giá)</span>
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

      <div className="grid grid-cols-1 gap-5 xl:grid-cols-12">
        <form
          onSubmit={handleSubmit}
          className="space-y-5 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6 xl:col-span-8"
        >
          <div className="grid grid-cols-1 gap-4 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] p-4 text-sm sm:grid-cols-3">
            <div>
              <p className="text-xs text-[#64748B]">Tên pháp lý (cố định)</p>
              <p className="mt-0.5 font-semibold text-[#0F172A]">{profile.name}</p>
            </div>
            <div>
              <p className="text-xs text-[#64748B]">Mã số thuế (cố định)</p>
              <p className="mt-0.5 font-semibold tabular-nums text-[#0F172A]">{profile.taxCode}</p>
            </div>
            <div>
              <p className="text-xs text-[#64748B]">Email đăng nhập</p>
              <p className="mt-0.5 truncate font-semibold text-[#0F172A]">{profile.email}</p>
            </div>
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label htmlFor="sup-contact" className="block text-xs font-medium text-[#0F172A]">
                Người liên hệ *
              </label>
              <input
                id="sup-contact"
                type="text"
                required
                value={contactPerson}
                onChange={(e) => setContactPerson(e.target.value)}
                className={INPUT_CLASS}
              />
            </div>

            <div>
              <label htmlFor="sup-phone" className="block text-xs font-medium text-[#0F172A]">
                Số điện thoại *
              </label>
              <input
                id="sup-phone"
                type="tel"
                required
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
                className={INPUT_CLASS}
              />
            </div>

            <div className="sm:col-span-2">
              <label htmlFor="sup-address" className="block text-xs font-medium text-[#0F172A]">
                Địa chỉ doanh nghiệp / nhà xưởng *
              </label>
              <input
                id="sup-address"
                type="text"
                required
                value={address}
                onChange={(e) => setAddress(e.target.value)}
                className={INPUT_CLASS}
              />
            </div>

            <div className="sm:col-span-2">
              <label htmlFor="sup-categories" className="block text-xs font-medium text-[#0F172A]">
                Nhóm hàng cung cấp *
              </label>
              <input
                id="sup-categories"
                type="text"
                required
                value={categories}
                onChange={(e) => setCategories(e.target.value)}
                placeholder="Bao bì carton, Băng keo đóng gói, Văn phòng phẩm"
                className={INPUT_CLASS}
              />
              <p className="mt-1 text-xs text-[#64748B]">
                Phân cách các nhóm hàng bằng dấu phẩy để Buyer dễ lọc tìm.
              </p>
            </div>

            <div className="sm:col-span-2">
              <label htmlFor="sup-products" className="block text-xs font-medium text-[#0F172A]">
                Sản phẩm / dịch vụ chủ lực
              </label>
              <textarea
                id="sup-products"
                rows={3}
                value={productsServices}
                onChange={(e) => setProductsServices(e.target.value)}
                placeholder="Ví dụ: Thùng carton 3–5 lớp sóng BC, in flexo theo quy cách..."
                className={INPUT_CLASS}
              />
            </div>

            <div className="sm:col-span-2">
              <label htmlFor="sup-capabilities" className="block text-xs font-medium text-[#0F172A]">
                Năng lực sản xuất / giao hàng
              </label>
              <textarea
                id="sup-capabilities"
                rows={2}
                value={capabilities}
                onChange={(e) => setCapabilities(e.target.value)}
                placeholder="Ví dụ: 50.000 thùng/tháng, giao hàng nội thành 3–5 ngày."
                className={INPUT_CLASS}
              />
            </div>
          </div>

          <div className="flex justify-end border-t border-[#E2E8F0] pt-4">
            <button
              type="submit"
              disabled={saving}
              className="rounded-lg bg-[#2563EB] px-5 py-2.5 text-sm font-medium text-white hover:bg-[#1D4ED8] disabled:opacity-60"
            >
              {saving ? 'Đang lưu...' : 'Lưu thay đổi'}
            </button>
          </div>
        </form>

        <section className="space-y-4 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6 xl:col-span-4">
          <div>
            <h2 className="text-sm font-semibold text-[#0F172A]">Hồ sơ chứng nhận</h2>
            <p className="mt-1 text-xs text-[#64748B]">
              Chỉ Admin và các doanh nghiệp Buyer đã xác minh mới có quyền tải xuống tệp chứng nhận của bạn.
            </p>
          </div>

          {profile.certificates.length === 0 ? (
            <p className="rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] px-3.5 py-4 text-center text-xs text-[#64748B]">
              Chưa có tệp chứng nhận nào.
            </p>
          ) : (
            <ul className="space-y-2">
              {profile.certificates.map((cert) => (
                <li
                  key={cert.id}
                  className="flex items-center justify-between gap-2 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] px-3.5 py-2.5 text-sm"
                >
                  <span className="truncate font-medium text-[#0F172A]">
                    {cert.originalFilename}
                  </span>
                  <button
                    type="button"
                    onClick={() => void handleDownload(cert.id, cert.originalFilename)}
                    className="inline-flex shrink-0 items-center gap-1 text-xs font-medium text-[#2563EB] hover:underline"
                  >
                    <Download className="h-3.5 w-3.5" aria-hidden="true" />
                    Tải
                  </button>
                </li>
              ))}
            </ul>
          )}

          <label className="flex cursor-pointer flex-col items-center justify-center rounded-lg border border-dashed border-[#E2E8F0] bg-[#F8FAFC] px-4 py-5 text-center hover:border-[#2563EB]">
            <UploadCloud className="h-5 w-5 text-[#64748B]" aria-hidden="true" />
            <span className="mt-2 text-xs font-medium text-[#0F172A]">
              {uploading ? 'Đang tải lên...' : 'Tải thêm chứng nhận (PDF/PNG/JPG, ≤ 5MB)'}
            </span>
            <input
              type="file"
              accept=".pdf,.png,.jpg,.jpeg"
              disabled={uploading}
              className="sr-only"
              onChange={(e) => {
                const file = e.target.files?.[0] ?? null;
                e.target.value = '';
                void handleUploadCert(file);
              }}
            />
          </label>
        </section>
      </div>
    </div>
  );
}
