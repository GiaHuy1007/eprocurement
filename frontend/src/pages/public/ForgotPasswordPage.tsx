import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { Info } from 'lucide-react';
import { forgotPassword } from '../../api/authApi';
import { ApiClientError } from '../../api/client';

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [message, setMessage] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setSubmitting(true);
    setMessage(null);
    setErrorMsg(null);
    try {
      const res = await forgotPassword({ email });
      setMessage(res.message);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể gửi yêu cầu.');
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
            ← Quay lại đăng nhập
          </Link>
        </div>

        <div className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6 sm:p-8">
          <h1 className="text-xl font-bold tracking-tight text-[#0F172A]">Quên mật khẩu</h1>
          <p className="mt-2 text-sm text-[#64748B]">
            Nhập email công ty đã đăng ký để nhận liên kết đặt lại mật khẩu.
          </p>

          {errorMsg && (
            <div
              role="alert"
              className="mt-4 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] px-4 py-3 text-sm text-[#0F172A]"
            >
              {errorMsg}
            </div>
          )}

          {message && (
            <div
              role="status"
              className="mt-4 rounded-lg border border-[#E2E8F0] bg-[#EFF6FF] px-4 py-3 text-sm text-[#0F172A]"
            >
              {message}
            </div>
          )}

          <form onSubmit={handleSubmit} className="mt-5 space-y-4">
            <div>
              <label htmlFor="forgot-email" className="block text-xs font-medium text-[#0F172A]">
                Email công ty
              </label>
              <input
                id="forgot-email"
                type="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="contact@congty.vn"
                className="mt-1.5 w-full rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3.5 py-2.5 text-sm text-[#0F172A] focus:border-[#2563EB] focus:outline-none focus:ring-2 focus:ring-[#2563EB]/20"
              />
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="w-full rounded-lg bg-[#2563EB] px-4 py-2.5 text-sm font-medium text-white hover:bg-[#1D4ED8] disabled:opacity-60"
            >
              {submitting ? 'Đang tạo liên kết...' : 'Gửi yêu cầu đặt lại mật khẩu'}
            </button>
          </form>

          <div className="mt-5 flex items-start gap-2 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] px-3.5 py-2.5 text-xs text-[#64748B]">
            <Info className="mt-0.5 h-4 w-4 shrink-0 text-[#0F172A]" aria-hidden="true" />
            <span>
              Môi trường prototype: liên kết đặt lại mật khẩu được in trực tiếp trong console log
              của backend (chưa kết nối SMTP thật).
            </span>
          </div>
        </div>
      </div>
    </div>
  );
}
