import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { Building2, Eye, EyeOff, Info, Package, UploadCloud } from 'lucide-react';
import { login, registerBuyer, registerSupplier } from '../../api/authApi';
import { ApiClientError, apiUploadFile } from '../../api/client';
import { getDefaultRouteForUser, useAuth } from '../../auth/AuthContext';

type TabMode = 'login' | 'register';
type RoleChoice = 'buyer' | 'supplier';

const MAX_CERT_BYTES = 5 * 1024 * 1024;
const ALLOWED_CERT_EXTS = ['.pdf', '.png', '.jpg', '.jpeg'];

function AuthFrame({ children, maxWidth = 'max-w-[640px]' }: { children: React.ReactNode; maxWidth?: string }) {
  return (
    <div className="min-h-screen bg-[#F8FAFC] px-4 py-10 font-sans text-[#0F172A]">
      <div className={`mx-auto ${maxWidth}`}>
        <div className="mb-6 flex items-center justify-between gap-4">
          <Link to="/" className="text-lg font-bold tracking-tight text-[#0F172A]">
            ProcureVN
          </Link>
          <Link to="/" className="text-sm font-medium text-[#64748B] hover:text-[#0F172A]">
            ← Quay về trang chủ
          </Link>
        </div>
        <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6 sm:p-8">{children}</div>
      </div>
    </div>
  );
}

const INPUT_CLASS =
  'mt-1.5 w-full rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3.5 py-2.5 text-sm text-[#0F172A] placeholder:text-[#64748B]/70 focus:border-[#2563EB] focus:outline-none focus:ring-2 focus:ring-[#2563EB]/20';

export default function AuthPage({ initialTab }: { initialTab: TabMode }) {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const { user, loginWithSession, refreshUser } = useAuth();

  const [tab, setTab] = useState<TabMode>(initialTab);
  const [role, setRole] = useState<RoleChoice>(
    searchParams.get('role') === 'buyer' ? 'buyer' : 'supplier',
  );
  const [showPassword, setShowPassword] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  // Login fields
  const [loginEmail, setLoginEmail] = useState('');
  const [loginPassword, setLoginPassword] = useState('');

  // Register fields
  const [companyName, setCompanyName] = useState('');
  const [taxCode, setTaxCode] = useState('');
  const [address, setAddress] = useState('');
  const [contactPerson, setContactPerson] = useState('');
  const [phone, setPhone] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [categories, setCategories] = useState('');
  const [productsServices, setProductsServices] = useState('');
  const [capabilities, setCapabilities] = useState('');
  const [certFile, setCertFile] = useState<File | null>(null);

  useEffect(() => {
    setTab(initialTab);
    setErrorMsg(null);
    setFieldErrors({});
  }, [initialTab]);

  useEffect(() => {
    const roleParam = searchParams.get('role');
    if (roleParam === 'buyer' || roleParam === 'supplier') {
      setRole(roleParam);
    }
  }, [searchParams]);

  useEffect(() => {
    if (user && !submitting) {
      navigate(getDefaultRouteForUser(user), { replace: true });
    }
  }, [user, submitting, navigate]);

  function switchTab(next: TabMode) {
    setTab(next);
    setErrorMsg(null);
    setFieldErrors({});
    const roleQuery = searchParams.get('role');
    navigate(roleQuery ? `/${next}?role=${roleQuery}` : `/${next}`, { replace: true });
  }

  function handleCertChange(file: File | null) {
    setErrorMsg(null);
    if (!file) {
      setCertFile(null);
      return;
    }
    const lowerName = file.name.toLowerCase();
    const hasValidExt = ALLOWED_CERT_EXTS.some((ext) => lowerName.endsWith(ext));
    if (!hasValidExt) {
      setErrorMsg('Hồ sơ chứng nhận chỉ chấp nhận định dạng PDF, PNG hoặc JPG.');
      return;
    }
    if (file.size > MAX_CERT_BYTES) {
      setErrorMsg('Dung lượng hồ sơ chứng nhận tối đa 5MB.');
      return;
    }
    setCertFile(file);
  }

  async function handleLoginSubmit(e: FormEvent) {
    e.preventDefault();
    setSubmitting(true);
    setErrorMsg(null);
    setFieldErrors({});
    try {
      const session = await login({ email: loginEmail, password: loginPassword });
      loginWithSession(session);
      navigate(getDefaultRouteForUser(session.user), { replace: true });
    } catch (err) {
      if (err instanceof ApiClientError) {
        setErrorMsg(err.message);
        setFieldErrors(err.fieldErrors ?? {});
      } else {
        setErrorMsg('Không thể kết nối máy chủ. Vui lòng thử lại.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  async function handleRegisterSubmit(e: FormEvent) {
    e.preventDefault();
    setSubmitting(true);
    setErrorMsg(null);
    setFieldErrors({});
    try {
      const basePayload = {
        companyName,
        taxCode,
        address,
        contactPerson,
        email,
        phone,
        password,
      };
      const session =
        role === 'buyer'
          ? await registerBuyer(basePayload)
          : await registerSupplier({
              ...basePayload,
              categories,
              productsServices: productsServices || undefined,
              capabilities: capabilities || undefined,
            });

      loginWithSession(session);

      let uploadWarning: string | undefined;
      if (role === 'supplier' && certFile) {
        try {
          await apiUploadFile('ORG_CERT', session.user.orgId, certFile);
          await refreshUser();
        } catch (uploadErr) {
          uploadWarning =
            uploadErr instanceof ApiClientError
              ? `Tài khoản đã tạo nhưng chưa tải được tệp chứng nhận: ${uploadErr.message}`
              : 'Tài khoản đã tạo nhưng chưa tải được tệp chứng nhận. Bạn có thể tải lại ở trang này.';
        }
      }

      navigate('/pending-verification', {
        replace: true,
        state: uploadWarning ? { uploadWarning } : undefined,
      });
    } catch (err) {
      if (err instanceof ApiClientError) {
        setErrorMsg(err.message);
        setFieldErrors(err.fieldErrors ?? {});
      } else {
        setErrorMsg('Không thể kết nối máy chủ. Vui lòng thử lại.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AuthFrame maxWidth={tab === 'login' ? 'max-w-[460px]' : 'max-w-[640px]'}>
      <div
        className="grid grid-cols-2 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] p-1"
        role="tablist"
        aria-label="Chọn đăng nhập hoặc đăng ký"
      >
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'login'}
          onClick={() => switchTab('login')}
          className={`rounded-md px-4 py-2 text-sm font-medium transition-colors ${
            tab === 'login'
              ? 'bg-[#2563EB] text-white'
              : 'text-[#64748B] hover:text-[#0F172A]'
          }`}
        >
          Đăng nhập
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'register'}
          onClick={() => switchTab('register')}
          className={`rounded-md px-4 py-2 text-sm font-medium transition-colors ${
            tab === 'register'
              ? 'bg-[#2563EB] text-white'
              : 'text-[#64748B] hover:text-[#0F172A]'
          }`}
        >
          Đăng ký doanh nghiệp
        </button>
      </div>

      {errorMsg && (
        <div
          role="alert"
          className="mt-5 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] px-4 py-3 text-sm text-[#0F172A]"
        >
          {errorMsg}
        </div>
      )}

      {tab === 'login' ? (
        <form onSubmit={handleLoginSubmit} className="mt-6 space-y-4">
          <div>
            <label htmlFor="login-email" className="block text-xs font-medium text-[#0F172A]">
              Email công ty
            </label>
            <input
              id="login-email"
              type="email"
              required
              autoComplete="email"
              value={loginEmail}
              onChange={(e) => setLoginEmail(e.target.value)}
              placeholder="contact@congty.vn"
              className={INPUT_CLASS}
            />
            {fieldErrors.email && (
              <p className="mt-1 text-xs text-[#0F172A]">{fieldErrors.email}</p>
            )}
          </div>

          <div>
            <label htmlFor="login-password" className="block text-xs font-medium text-[#0F172A]">
              Mật khẩu
            </label>
            <div className="relative">
              <input
                id="login-password"
                type={showPassword ? 'text' : 'password'}
                required
                autoComplete="current-password"
                value={loginPassword}
                onChange={(e) => setLoginPassword(e.target.value)}
                placeholder="Nhập mật khẩu"
                className={`${INPUT_CLASS} pr-10`}
              />
              <button
                type="button"
                aria-label={showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
                onClick={() => setShowPassword((v) => !v)}
                className="absolute right-3 top-1/2 -translate-y-1/2 pt-1.5 text-[#64748B] hover:text-[#0F172A]"
              >
                {showPassword ? (
                  <EyeOff className="h-4 w-4" aria-hidden="true" />
                ) : (
                  <Eye className="h-4 w-4" aria-hidden="true" />
                )}
              </button>
            </div>
          </div>

          <button
            type="submit"
            disabled={submitting}
            className="mt-2 w-full rounded-lg bg-[#2563EB] px-4 py-2.5 text-sm font-medium text-white transition-colors hover:bg-[#1D4ED8] disabled:opacity-60"
          >
            {submitting ? 'Đang đăng nhập...' : 'Đăng nhập'}
          </button>

          <div className="flex items-center justify-between pt-2 text-xs text-[#64748B]">
            <span>
              Chưa có tài khoản?{' '}
              <button
                type="button"
                onClick={() => switchTab('register')}
                className="font-medium text-[#2563EB] hover:underline"
              >
                Đăng ký doanh nghiệp
              </button>
            </span>
            <Link to="/forgot-password" className="font-medium text-[#0F172A] hover:underline">
              Quên mật khẩu?
            </Link>
          </div>
        </form>
      ) : (
        <form onSubmit={handleRegisterSubmit} className="mt-6 space-y-5">
          <div>
            <p className="mb-2 text-xs font-medium text-[#0F172A]">Loại tài khoản doanh nghiệp</p>
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <button
                type="button"
                onClick={() => setRole('buyer')}
                className={`flex items-center justify-center gap-2 rounded-lg border px-4 py-2.5 text-sm font-medium transition-colors ${
                  role === 'buyer'
                    ? 'border-[#2563EB] bg-[#EFF6FF] text-[#2563EB]'
                    : 'border-[#E2E8F0] bg-[#FFFFFF] text-[#0F172A] hover:bg-[#F8FAFC]'
                }`}
              >
                <Building2 className="h-4 w-4" aria-hidden="true" />
                Doanh nghiệp mua (Buyer)
              </button>
              <button
                type="button"
                onClick={() => setRole('supplier')}
                className={`flex items-center justify-center gap-2 rounded-lg border px-4 py-2.5 text-sm font-medium transition-colors ${
                  role === 'supplier'
                    ? 'border-[#2563EB] bg-[#EFF6FF] text-[#2563EB]'
                    : 'border-[#E2E8F0] bg-[#FFFFFF] text-[#0F172A] hover:bg-[#F8FAFC]'
                }`}
              >
                <Package className="h-4 w-4" aria-hidden="true" />
                Nhà cung cấp (Supplier)
              </button>
            </div>
          </div>

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label htmlFor="companyName" className="block text-xs font-medium text-[#0F172A]">
                Tên doanh nghiệp *
              </label>
              <input
                id="companyName"
                type="text"
                required
                value={companyName}
                onChange={(e) => setCompanyName(e.target.value)}
                placeholder="Công ty TNHH ABC"
                className={INPUT_CLASS}
              />
              {fieldErrors.companyName && (
                <p className="mt-1 text-xs text-[#0F172A]">{fieldErrors.companyName}</p>
              )}
            </div>

            <div>
              <label htmlFor="taxCode" className="block text-xs font-medium text-[#0F172A]">
                Mã số thuế *
              </label>
              <input
                id="taxCode"
                type="text"
                required
                value={taxCode}
                onChange={(e) => setTaxCode(e.target.value)}
                placeholder="0101234567"
                className={INPUT_CLASS}
              />
              {fieldErrors.taxCode && (
                <p className="mt-1 text-xs text-[#0F172A]">{fieldErrors.taxCode}</p>
              )}
            </div>

            <div className="sm:col-span-2">
              <label htmlFor="address" className="block text-xs font-medium text-[#0F172A]">
                Địa chỉ doanh nghiệp *
              </label>
              <input
                id="address"
                type="text"
                required
                value={address}
                onChange={(e) => setAddress(e.target.value)}
                placeholder="Số 123, Đường Nguyễn Trãi, Quận Thanh Xuân, Hà Nội"
                className={INPUT_CLASS}
              />
              {fieldErrors.address && (
                <p className="mt-1 text-xs text-[#0F172A]">{fieldErrors.address}</p>
              )}
            </div>

            <div>
              <label htmlFor="contactPerson" className="block text-xs font-medium text-[#0F172A]">
                Người liên hệ *
              </label>
              <input
                id="contactPerson"
                type="text"
                required
                value={contactPerson}
                onChange={(e) => setContactPerson(e.target.value)}
                placeholder="Nguyễn Văn A"
                className={INPUT_CLASS}
              />
              {fieldErrors.contactPerson && (
                <p className="mt-1 text-xs text-[#0F172A]">{fieldErrors.contactPerson}</p>
              )}
            </div>

            <div>
              <label htmlFor="phone" className="block text-xs font-medium text-[#0F172A]">
                Số điện thoại *
              </label>
              <input
                id="phone"
                type="tel"
                required
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
                placeholder="0912 345 678"
                className={INPUT_CLASS}
              />
              {fieldErrors.phone && (
                <p className="mt-1 text-xs text-[#0F172A]">{fieldErrors.phone}</p>
              )}
            </div>

            <div>
              <label htmlFor="reg-email" className="block text-xs font-medium text-[#0F172A]">
                Email công ty *
              </label>
              <input
                id="reg-email"
                type="email"
                required
                autoComplete="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="contact@congty.vn"
                className={INPUT_CLASS}
              />
              {fieldErrors.email && (
                <p className="mt-1 text-xs text-[#0F172A]">{fieldErrors.email}</p>
              )}
            </div>

            <div>
              <label htmlFor="reg-password" className="block text-xs font-medium text-[#0F172A]">
                Mật khẩu *
              </label>
              <div className="relative">
                <input
                  id="reg-password"
                  type={showPassword ? 'text' : 'password'}
                  required
                  minLength={8}
                  autoComplete="new-password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="Tối thiểu 8 ký tự"
                  className={`${INPUT_CLASS} pr-10`}
                />
                <button
                  type="button"
                  aria-label={showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
                  onClick={() => setShowPassword((v) => !v)}
                  className="absolute right-3 top-1/2 -translate-y-1/2 pt-1.5 text-[#64748B] hover:text-[#0F172A]"
                >
                  {showPassword ? (
                    <EyeOff className="h-4 w-4" aria-hidden="true" />
                  ) : (
                    <Eye className="h-4 w-4" aria-hidden="true" />
                  )}
                </button>
              </div>
              {fieldErrors.password && (
                <p className="mt-1 text-xs text-[#0F172A]">{fieldErrors.password}</p>
              )}
            </div>

            {role === 'supplier' && (
              <>
                <div>
                  <label htmlFor="categories" className="block text-xs font-medium text-[#0F172A]">
                    Nhóm hàng cung cấp *
                  </label>
                  <input
                    id="categories"
                    type="text"
                    required
                    value={categories}
                    onChange={(e) => setCategories(e.target.value)}
                    placeholder="Ví dụ: Bao bì carton, Văn phòng phẩm"
                    className={INPUT_CLASS}
                  />
                  {fieldErrors.categories && (
                    <p className="mt-1 text-xs text-[#0F172A]">{fieldErrors.categories}</p>
                  )}
                </div>

                <div>
                  <label htmlFor="capabilities" className="block text-xs font-medium text-[#0F172A]">
                    Năng lực sản xuất
                  </label>
                  <input
                    id="capabilities"
                    type="text"
                    value={capabilities}
                    onChange={(e) => setCapabilities(e.target.value)}
                    placeholder="Ví dụ: 50.000 thùng/tháng"
                    className={INPUT_CLASS}
                  />
                </div>

                <div className="sm:col-span-2">
                  <label
                    htmlFor="productsServices"
                    className="block text-xs font-medium text-[#0F172A]"
                  >
                    Sản phẩm / Dịch vụ chủ lực
                  </label>
                  <input
                    id="productsServices"
                    type="text"
                    value={productsServices}
                    onChange={(e) => setProductsServices(e.target.value)}
                    placeholder="Ví dụ: Thùng carton 3–5 lớp, in offset, băng keo đóng gói"
                    className={INPUT_CLASS}
                  />
                </div>

                <div className="sm:col-span-2">
                  <label htmlFor="certFile" className="block text-xs font-medium text-[#0F172A]">
                    Hồ sơ chứng nhận (PDF, PNG hoặc JPG, tối đa 5MB)
                  </label>
                  <label
                    htmlFor="certFile"
                    className="mt-1.5 flex cursor-pointer flex-col items-center justify-center rounded-lg border border-dashed border-[#E2E8F0] bg-[#F8FAFC] px-4 py-6 text-center transition-colors hover:border-[#2563EB]"
                  >
                    <UploadCloud className="h-5 w-5 text-[#64748B]" aria-hidden="true" />
                    <span className="mt-2 text-sm font-medium text-[#0F172A]">
                      {certFile ? certFile.name : 'Chọn tệp PDF/PNG/JPG để đính kèm'}
                    </span>
                    <span className="mt-1 text-xs text-[#64748B]">
                      Giấy phép kinh doanh, chứng chỉ ISO hoặc hồ sơ năng lực (tùy chọn, có thể bổ sung sau)
                    </span>
                    <input
                      id="certFile"
                      type="file"
                      accept=".pdf,.png,.jpg,.jpeg"
                      className="sr-only"
                      onChange={(e) => handleCertChange(e.target.files?.[0] ?? null)}
                    />
                  </label>
                </div>
              </>
            )}
          </div>

          <div className="flex items-start gap-2.5 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] px-4 py-3 text-xs leading-relaxed text-[#64748B]">
            <Info className="mt-0.5 h-4 w-4 shrink-0 text-[#0F172A]" aria-hidden="true" />
            <span>
              Sau khi đăng ký, tài khoản ở trạng thái{' '}
              <strong className="font-semibold text-[#0F172A]">Chờ xác minh</strong> và cần Admin
              phê duyệt trước khi sử dụng các chức năng chính.
            </span>
          </div>

          <button
            type="submit"
            disabled={submitting}
            className="w-full rounded-lg bg-[#2563EB] px-4 py-2.5 text-sm font-medium text-white transition-colors hover:bg-[#1D4ED8] disabled:opacity-60"
          >
            {submitting ? 'Đang gửi đăng ký...' : 'Gửi đăng ký xác minh'}
          </button>

          <div className="flex items-center justify-between pt-1 text-xs text-[#64748B]">
            <span>
              Đã có tài khoản?{' '}
              <button
                type="button"
                onClick={() => switchTab('login')}
                className="font-medium text-[#2563EB] hover:underline"
              >
                Đăng nhập
              </button>
            </span>
            <Link to="/forgot-password" className="font-medium text-[#0F172A] hover:underline">
              Quên mật khẩu?
            </Link>
          </div>
        </form>
      )}
    </AuthFrame>
  );
}
