import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { Clock, Download, LogOut, RefreshCw, UploadCloud } from 'lucide-react';
import { ApiClientError, apiDownloadFile, apiUploadFile } from '../../api/client';
import { getDefaultRouteForUser, useAuth } from '../../auth/AuthContext';
import type { OrganizationStatus } from '../../types/auth';

const STATUS_LABELS: Record<OrganizationStatus, string> = {
  PENDING: 'Chờ xác minh',
  APPROVED: 'Đã duyệt',
  REJECTED: 'Bị từ chối',
  SUSPENDED: 'Tạm ngưng',
};

const STATUS_DESC: Record<Exclude<OrganizationStatus, 'APPROVED'>, string> = {
  PENDING:
    'Hồ sơ doanh nghiệp của bạn đang chờ Admin xác minh. Bạn chưa thể xem RFQ riêng tư, báo giá hoặc tài liệu nội bộ.',
  REJECTED:
    'Đăng ký doanh nghiệp chưa được phê duyệt. Vui lòng xem lý do bên dưới hoặc liên hệ quản trị viên nền tảng.',
  SUSPENDED:
    'Doanh nghiệp đang bị tạm ngưng quyền truy cập nghiệp vụ. Vui lòng liên hệ bộ phận hỗ trợ.',
};

export default function PendingVerificationPage() {
  const { user, refreshUser, signOut } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [refreshing, setRefreshing] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [notice, setNotice] = useState<string | null>(
    (location.state as { uploadWarning?: string } | null)?.uploadWarning ?? null,
  );

  useEffect(() => {
    if (user && user.orgStatus === 'APPROVED') {
      navigate(getDefaultRouteForUser(user), { replace: true });
    }
  }, [user, navigate]);

  if (!user) {
    return null;
  }

  async function handleRefresh() {
    setRefreshing(true);
    setNotice(null);
    const updated = await refreshUser();
    setRefreshing(false);
    if (updated && updated.orgStatus === 'APPROVED') {
      navigate(getDefaultRouteForUser(updated), { replace: true });
    } else if (updated) {
      setNotice(`Trạng thái hiện tại: ${STATUS_LABELS[updated.orgStatus]}.`);
    }
  }

  async function handleUploadCert(file: File | null) {
    if (!file || !user) {
      return;
    }
    setUploading(true);
    setNotice(null);
    try {
      await apiUploadFile('ORG_CERT', user.orgId, file);
      await refreshUser();
      setNotice('Đã tải lên hồ sơ chứng nhận thành công.');
    } catch (err) {
      setNotice(err instanceof ApiClientError ? err.message : 'Không thể tải tệp lên.');
    } finally {
      setUploading(false);
    }
  }

  async function handleDownload(fileId: number, filename: string) {
    try {
      await apiDownloadFile(fileId, filename);
    } catch (err) {
      setNotice(err instanceof ApiClientError ? err.message : 'Không thể tải tệp xuống.');
    }
  }

  async function handleSignOut() {
    await signOut(() => navigate('/', { replace: true }));
  }

  const description =
    user.orgStatus === 'APPROVED' ? '' : STATUS_DESC[user.orgStatus];

  return (
    <div className="min-h-screen bg-[#F8FAFC] px-4 py-10 font-sans text-[#0F172A]">
      <div className="mx-auto max-w-[600px]">
        <div className="mb-6 flex items-center justify-between">
          <Link
            to={getDefaultRouteForUser(user)}
            className="text-lg font-bold tracking-tight text-[#0F172A]"
          >
            ProcureVN
          </Link>
          <button
            type="button"
            onClick={handleSignOut}
            className="inline-flex items-center gap-1.5 text-sm font-medium text-[#64748B] hover:text-[#0F172A]"
          >
            <LogOut className="h-4 w-4" aria-hidden="true" />
            Đăng xuất
          </button>
        </div>

        <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6 sm:p-8">
          <div className="flex items-start justify-between gap-4">
            <div className="flex items-center gap-3">
              <div className="inline-flex h-10 w-10 items-center justify-center rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] text-[#0F172A]">
                <Clock className="h-5 w-5" aria-hidden="true" />
              </div>
              <div>
                <h1 className="text-xl font-bold tracking-tight text-[#0F172A]">
                  {STATUS_LABELS[user.orgStatus]}
                </h1>
                <p className="text-xs text-[#64748B]">{user.email}</p>
              </div>
            </div>
            <span className="whitespace-nowrap rounded-full border border-[#E2E8F0] bg-[#F8FAFC] px-3 py-1 text-xs font-medium text-[#0F172A]">
              {STATUS_LABELS[user.orgStatus]}
            </span>
          </div>

          <p className="mt-4 text-sm leading-relaxed text-[#64748B]">{description}</p>

          {user.rejectionReason && (
            <div className="mt-4 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] px-4 py-3 text-sm text-[#0F172A]">
              <span className="font-medium">Lý do: </span>
              {user.rejectionReason}
            </div>
          )}

          {notice && (
            <div
              role="status"
              className="mt-4 rounded-lg border border-[#E2E8F0] bg-[#EFF6FF] px-4 py-3 text-sm text-[#0F172A]"
            >
              {notice}
            </div>
          )}

          <dl className="mt-6 grid grid-cols-1 gap-4 border-t border-[#E2E8F0] pt-5 text-sm sm:grid-cols-2">
            <div>
              <dt className="text-xs text-[#64748B]">Doanh nghiệp</dt>
              <dd className="mt-0.5 font-medium text-[#0F172A]">{user.orgName}</dd>
            </div>
            <div>
              <dt className="text-xs text-[#64748B]">Mã số thuế</dt>
              <dd className="mt-0.5 font-medium tabular-nums text-[#0F172A]">{user.taxCode}</dd>
            </div>
            <div>
              <dt className="text-xs text-[#64748B]">Loại tài khoản</dt>
              <dd className="mt-0.5 font-medium text-[#0F172A]">{user.orgType}</dd>
            </div>
            <div>
              <dt className="text-xs text-[#64748B]">Người liên hệ</dt>
              <dd className="mt-0.5 font-medium text-[#0F172A]">{user.fullName}</dd>
            </div>
          </dl>

          {user.orgType === 'SUPPLIER' && (
            <div className="mt-6 border-t border-[#E2E8F0] pt-5">
              <p className="text-xs font-medium text-[#0F172A]">Hồ sơ chứng nhận đã tải lên</p>
              {user.certificates.length === 0 ? (
                <p className="mt-2 text-xs text-[#64748B]">Chưa có tệp chứng nhận nào.</p>
              ) : (
                <ul className="mt-2 space-y-2">
                  {user.certificates.map((cert) => (
                    <li
                      key={cert.id}
                      className="flex items-center justify-between rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] px-3.5 py-2.5 text-sm"
                    >
                      <span className="truncate font-medium text-[#0F172A]">
                        {cert.originalFilename}
                      </span>
                      <button
                        type="button"
                        onClick={() => handleDownload(cert.id, cert.originalFilename)}
                        className="ml-3 inline-flex shrink-0 items-center gap-1 text-xs font-medium text-[#2563EB] hover:underline"
                      >
                        <Download className="h-3.5 w-3.5" aria-hidden="true" />
                        Tải xuống
                      </button>
                    </li>
                  ))}
                </ul>
              )}

              {user.orgStatus === 'PENDING' && (
                <label className="mt-3 inline-flex cursor-pointer items-center gap-2 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3.5 py-2 text-xs font-medium text-[#0F172A] hover:bg-[#F8FAFC]">
                  <UploadCloud className="h-4 w-4 text-[#64748B]" aria-hidden="true" />
                  {uploading ? 'Đang tải lên...' : 'Tải lên / bổ sung chứng nhận (PDF/PNG/JPG)'}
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
              )}
            </div>
          )}

          <div className="mt-6 flex flex-wrap items-center gap-3 border-t border-[#E2E8F0] pt-5">
            <button
              type="button"
              onClick={handleRefresh}
              disabled={refreshing}
              className="inline-flex items-center gap-2 rounded-lg bg-[#2563EB] px-4 py-2.5 text-sm font-medium text-white hover:bg-[#1D4ED8] disabled:opacity-60"
            >
              <RefreshCw className="h-4 w-4" aria-hidden="true" />
              {refreshing ? 'Đang kiểm tra...' : 'Kiểm tra lại trạng thái'}
            </button>
            <button
              type="button"
              onClick={handleSignOut}
              className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-2.5 text-sm font-medium text-[#0F172A] hover:bg-[#F8FAFC]"
            >
              Đăng xuất
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
