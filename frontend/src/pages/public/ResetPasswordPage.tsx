import { useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { resetPassword } from '../../api/authApi';
import { ApiClientError } from '../../api/client';

export default function ResetPasswordPage() {
  const [searchParams] = useSearchParams();
  const initialToken = searchParams.get('token') ?? '';

  const [token, setToken] = useState(initialToken);
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setErrorMsg(null);
    setSuccessMsg(null);
    if (newPassword !== confirmPassword) {
      setErrorMsg('Mật khẩu xác nhận không khớp.');
      return;
    }
    setSubmitting(true);
    try {
      const res = await resetPassword({ token, newPassword });
      setSuccessMsg(res.message);
      setNewPassword('');
      setConfirmPassword('');
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể đặt lại mật khẩu.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="min-h-screen bg-[#F8FAFC] px-4 py-10 font-sans text-[#0F172A]">
      <div className="mx-auto max-w-[460px]">
        <div className="mb-6 flex items-center justify-between">
          <Link to="/" className="text-lg font-bold tracking-tight text-[#0F172A]">
            ProcureVN
          </Link>
          <Link to="/login" className="text-sm font-medium text-[#64748B] hover:text-[#0F172A]">
            ← Đăng nhập
          </Link>
        </div>

        <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6 sm:p-8">
          <h1 className="text-xl font-bold tracking-tight text-[#0F172A]">Đặt lại mật khẩu</h1>
          <p className="mt-2 text-sm text-[#64748B]">
            Nhập mật khẩu mới cho tài khoản của bạn (tối thiểu 8 ký tự).
          </p>

          {errorMsg && (
            <div
              role="alert"
              className="mt-4 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] px-4 py-3 text-sm text-[#0F172A]"
            >
              {errorMsg}
            </div>
          )}

          {successMsg && (
            <div
              role="status"
              className="mt-4 rounded-lg border border-[#E2E8F0] bg-[#EFF6FF] px-4 py-3 text-sm text-[#0F172A]"
            >
              <p>{successMsg}</p>
              <Link
                to="/login"
                className="mt-2 inline-block font-medium text-[#2563EB] hover:underline"
              >
                Đi tới trang đăng nhập →
              </Link>
            </div>
          )}

          <form onSubmit={handleSubmit} className="mt-5 space-y-4">
            {!initialToken && (
              <div>
                <label htmlFor="reset-token" className="block text-xs font-medium text-[#0F172A]">
                  Mã đặt lại mật khẩu
                </label>
                <input
                  id="reset-token"
                  type="text"
                  required
                  value={token}
                  onChange={(e) => setToken(e.target.value)}
                  className="mt-1.5 w-full rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3.5 py-2.5 text-sm text-[#0F172A] focus:border-[#2563EB] focus:outline-none focus:ring-2 focus:ring-[#2563EB]/20"
                />
              </div>
            )}

            <div>
              <label htmlFor="new-password" className="block text-xs font-medium text-[#0F172A]">
                Mật khẩu mới
              </label>
              <input
                id="new-password"
                type="password"
                required
                minLength={8}
                autoComplete="new-password"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                className="mt-1.5 w-full rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3.5 py-2.5 text-sm text-[#0F172A] focus:border-[#2563EB] focus:outline-none focus:ring-2 focus:ring-[#2563EB]/20"
              />
            </div>

            <div>
              <label
                htmlFor="confirm-password"
                className="block text-xs font-medium text-[#0F172A]"
              >
                Xác nhận mật khẩu mới
              </label>
              <input
                id="confirm-password"
                type="password"
                required
                minLength={8}
                autoComplete="new-password"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                className="mt-1.5 w-full rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3.5 py-2.5 text-sm text-[#0F172A] focus:border-[#2563EB] focus:outline-none focus:ring-2 focus:ring-[#2563EB]/20"
              />
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="w-full rounded-lg bg-[#2563EB] px-4 py-2.5 text-sm font-medium text-white hover:bg-[#1D4ED8] disabled:opacity-60"
            >
              {submitting ? 'Đang cập nhật...' : 'Cập nhật mật khẩu'}
            </button>
          </form>
        </div>
      </div>
    </div>
  );
}
