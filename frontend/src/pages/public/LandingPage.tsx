import { useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Building2,
  History,
  Lock,
  Menu,
  Package,
  ShieldCheck,
  X,
} from 'lucide-react';

const NAV_ITEMS = [
  { href: '#quy-trinh', label: 'Quy trình' },
  { href: '#loi-ich', label: 'Lợi ích' },
  { href: '#huong-dan', label: 'Hướng dẫn' },
  { href: '#ho-tro', label: 'Hỗ trợ' },
];

const WORKFLOW_STEPS = [
  {
    step: '01',
    title: 'Tạo RFQ',
    description:
      'Thiết lập danh mục hàng hóa, thông số kỹ thuật, số lượng và thời hạn nhận báo giá.',
  },
  {
    step: '02',
    title: 'Mời nhà cung cấp',
    description:
      'Gửi thư mời báo giá riêng tư tới các nhà cung cấp đã được Admin xác minh năng lực.',
  },
  {
    step: '03',
    title: 'So sánh báo giá',
    description:
      'Tổng hợp các báo giá kín để đối chiếu đơn giá, thời gian giao hàng và điều khoản thanh toán.',
  },
  {
    step: '04',
    title: 'Phê duyệt & Phát hành PO',
    description:
      'Trình duyệt nội bộ theo phân quyền và phát hành đơn đặt hàng (PO) tới nhà cung cấp được chọn.',
  },
];

const TRUST_PILLARS = [
  {
    icon: Lock,
    title: 'Bảo mật báo giá kín',
    description:
      'Thông tin báo giá của từng nhà cung cấp được tách biệt hoàn toàn, không để đối thủ xem chéo dữ liệu.',
  },
  {
    icon: ShieldCheck,
    title: 'Phân quyền 3 vai trò rõ ràng',
    description:
      'Tách biệt rành mạch quyền hạn giữa Doanh nghiệp Mua (Buyer), Nhà cung cấp (Supplier) và Quản trị viên (Admin).',
  },
  {
    icon: History,
    title: 'Truy vết lịch sử minh bạch',
    description:
      'Mọi thao tác duyệt tài khoản, phát hành RFQ, gửi báo giá, phê duyệt và tạo PO đều được ghi nhận.',
  },
];

const QUICK_GUIDE = [
  {
    step: '1',
    title: 'Đăng ký & chờ xác minh',
    description:
      'Doanh nghiệp Buyer hoặc Supplier hoàn tất hồ sơ đăng ký. Tài khoản ở trạng thái Chờ xác minh cho tới khi Admin phê duyệt.',
  },
  {
    step: '2',
    title: 'Mời tham gia & báo giá riêng',
    description:
      'Buyer tạo RFQ riêng tư và mời nhà cung cấp phù hợp. Mỗi Supplier chỉ xem RFQ được mời và gửi báo giá bảo mật qua biểu mẫu.',
  },
  {
    step: '3',
    title: 'Phê duyệt & theo dõi PO',
    description:
      'Buyer so sánh báo giá, trình người có thẩm quyền phê duyệt và phát hành PO. Hai bên theo dõi trạng thái đơn hàng tập trung.',
  },
];

export default function LandingPage() {
  const [menuOpen, setMenuOpen] = useState(false);

  return (
    <div className="min-h-screen bg-[#FFFFFF] font-sans text-[#0F172A]">
      <header className="sticky top-0 z-30 border-b border-[#E2E8F0] bg-[#FFFFFF]">
        <div className="mx-auto flex max-w-6xl items-center justify-between gap-4 px-5 py-4 sm:px-8">
          <Link to="/" className="text-lg font-bold tracking-tight text-[#0F172A]">
            ProcureVN
          </Link>

          <nav className="hidden items-center gap-8 md:flex" aria-label="Điều hướng chính">
            {NAV_ITEMS.map((item) => (
              <a
                key={item.href}
                href={item.href}
                className="text-sm font-medium text-[#64748B] transition-colors hover:text-[#0F172A]"
              >
                {item.label}
              </a>
            ))}
          </nav>

          <div className="hidden items-center gap-3 md:flex">
            <Link
              to="/login"
              className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-2 text-sm font-medium text-[#0F172A] transition-colors hover:bg-[#F8FAFC]"
            >
              Đăng nhập
            </Link>
            <Link
              to="/register"
              className="rounded-lg bg-[#2563EB] px-4 py-2 text-sm font-medium text-white transition-colors hover:bg-[#1D4ED8]"
            >
              Đăng ký
            </Link>
          </div>

          <button
            type="button"
            aria-label={menuOpen ? 'Đóng menu điều hướng' : 'Mở menu điều hướng'}
            aria-expanded={menuOpen}
            onClick={() => setMenuOpen((open) => !open)}
            className="inline-flex h-10 w-10 items-center justify-center rounded-lg border border-[#E2E8F0] text-[#0F172A] md:hidden"
          >
            {menuOpen ? (
              <X className="h-5 w-5" aria-hidden="true" />
            ) : (
              <Menu className="h-5 w-5" aria-hidden="true" />
            )}
          </button>
        </div>

        {menuOpen && (
          <div className="border-t border-[#E2E8F0] bg-[#FFFFFF] px-5 py-4 md:hidden">
            <nav className="flex flex-col gap-3" aria-label="Điều hướng di động">
              {NAV_ITEMS.map((item) => (
                <a
                  key={item.href}
                  href={item.href}
                  onClick={() => setMenuOpen(false)}
                  className="py-1 text-sm font-medium text-[#0F172A]"
                >
                  {item.label}
                </a>
              ))}
            </nav>
            <div className="mt-4 flex flex-col gap-2 border-t border-[#E2E8F0] pt-4">
              <Link
                to="/login"
                onClick={() => setMenuOpen(false)}
                className="w-full rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-4 py-2.5 text-center text-sm font-medium text-[#0F172A]"
              >
                Đăng nhập
              </Link>
              <Link
                to="/register"
                onClick={() => setMenuOpen(false)}
                className="w-full rounded-lg bg-[#2563EB] px-4 py-2.5 text-center text-sm font-medium text-white"
              >
                Đăng ký
              </Link>
            </div>
          </div>
        )}
      </header>

      <main>
        <section className="mx-auto max-w-6xl px-5 pb-16 pt-16 sm:px-8 sm:pt-20">
          <div className="mx-auto max-w-3xl text-center">
            <h1 className="text-3xl font-bold leading-tight tracking-tight text-[#0F172A] sm:text-5xl">
              Số hóa trọn quy trình thu mua B2B — minh bạch và bảo mật
            </h1>
            <p className="mx-auto mt-5 max-w-2xl text-base leading-relaxed text-[#64748B] sm:text-lg">
              Kết nối Doanh nghiệp mua (Buyer) và Nhà cung cấp (Supplier) trên một nền
              tảng thống nhất, từ bước tạo yêu cầu báo giá (RFQ), tiếp nhận báo giá kín
              đến phê duyệt và phát hành đơn đặt hàng (PO).
            </p>
          </div>

          <div className="mx-auto mt-12 grid max-w-4xl grid-cols-1 gap-6 md:grid-cols-2">
            <div className="flex flex-col justify-between rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-7">
              <div>
                <div className="flex items-center justify-between">
                  <span className="text-xs font-semibold uppercase tracking-wider text-[#2563EB]">
                    Bên mua hàng
                  </span>
                  <Building2 className="h-5 w-5 text-[#2563EB]" aria-hidden="true" />
                </div>
                <h2 className="mt-4 text-xl font-semibold text-[#0F172A]">
                  Dành cho Doanh nghiệp Mua (Buyer)
                </h2>
                <p className="mt-2 text-sm leading-relaxed text-[#64748B]">
                  Tạo yêu cầu mua hàng và RFQ riêng tư, mời nhà cung cấp phù hợp, so sánh
                  báo giá trực quan, phê duyệt và phát hành PO.
                </p>
              </div>
              <div className="mt-7 flex flex-wrap items-center gap-4">
                <Link
                  to="/register?role=buyer"
                  className="rounded-lg bg-[#2563EB] px-4 py-2.5 text-sm font-medium text-white transition-colors hover:bg-[#1D4ED8]"
                >
                  Đăng ký Buyer
                </Link>
                <Link
                  to="/login?role=buyer"
                  className="text-sm font-medium text-[#2563EB] hover:underline"
                >
                  Đăng nhập Buyer
                </Link>
              </div>
            </div>

            <div className="flex flex-col justify-between rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-7">
              <div>
                <div className="flex items-center justify-between">
                  <span className="text-xs font-semibold uppercase tracking-wider text-[#64748B]">
                    Bên cung ứng
                  </span>
                  <Package className="h-5 w-5 text-[#0F172A]" aria-hidden="true" />
                </div>
                <h2 className="mt-4 text-xl font-semibold text-[#0F172A]">
                  Dành cho Nhà cung cấp (Supplier)
                </h2>
                <p className="mt-2 text-sm leading-relaxed text-[#64748B]">
                  Quản lý hồ sơ năng lực, xem các RFQ được mời, gửi báo giá bảo mật qua
                  biểu mẫu và theo dõi đơn đặt hàng (PO) nhận được.
                </p>
              </div>
              <div className="mt-7 flex flex-wrap items-center gap-4">
                <Link
                  to="/register?role=supplier"
                  className="rounded-lg bg-[#0F172A] px-4 py-2.5 text-sm font-medium text-white transition-colors hover:bg-[#0F172A]/90"
                >
                  Đăng ký Supplier
                </Link>
                <Link
                  to="/login?role=supplier"
                  className="text-sm font-medium text-[#0F172A] hover:underline"
                >
                  Đăng nhập Supplier
                </Link>
              </div>
            </div>
          </div>
        </section>

        <section
          id="quy-trinh"
          className="border-y border-[#E2E8F0] bg-[#F8FAFC] py-16 sm:py-20"
        >
          <div className="mx-auto max-w-6xl px-5 sm:px-8">
            <h2 className="text-2xl font-bold tracking-tight text-[#0F172A] sm:text-3xl">
              Quy trình thu mua 4 bước
            </h2>
            <p className="mt-2 text-sm text-[#64748B] sm:text-base">
              Chuẩn hóa từ khâu lập yêu cầu đến khi phát hành đơn đặt hàng chính thức.
            </p>

            <div className="mt-10 grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-4">
              {WORKFLOW_STEPS.map((item) => (
                <div
                  key={item.step}
                  className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6"
                >
                  <span className="text-xs font-semibold tabular-nums text-[#2563EB]">
                    {item.step}
                  </span>
                  <h3 className="mt-3 text-base font-semibold text-[#0F172A]">
                    {item.title}
                  </h3>
                  <p className="mt-2 text-sm leading-relaxed text-[#64748B]">
                    {item.description}
                  </p>
                </div>
              ))}
            </div>
          </div>
        </section>

        <section id="loi-ich" className="bg-[#FFFFFF] py-16 sm:py-20">
          <div className="mx-auto max-w-6xl px-5 sm:px-8">
            <h2 className="text-2xl font-bold tracking-tight text-[#0F172A] sm:text-3xl">
              3 trụ cột lợi ích cốt lõi
            </h2>
            <p className="mt-2 text-sm text-[#64748B] sm:text-base">
              Thiết kế chuyên biệt cho tính tuân thủ, bảo mật báo giá và kiểm soát quyền truy cập.
            </p>

            <div className="mt-10 grid grid-cols-1 gap-6 md:grid-cols-3">
              {TRUST_PILLARS.map((pillar) => {
                const Icon = pillar.icon;
                return (
                  <div
                    key={pillar.title}
                    className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6"
                  >
                    <div className="inline-flex h-10 w-10 items-center justify-center rounded-lg bg-[#EFF6FF] text-[#2563EB]">
                      <Icon className="h-5 w-5" aria-hidden="true" />
                    </div>
                    <h3 className="mt-4 text-base font-semibold text-[#0F172A]">
                      {pillar.title}
                    </h3>
                    <p className="mt-2 text-sm leading-relaxed text-[#64748B]">
                      {pillar.description}
                    </p>
                  </div>
                );
              })}
            </div>
          </div>
        </section>

        <section
          id="huong-dan"
          className="border-t border-[#E2E8F0] bg-[#F8FAFC] py-16 sm:py-20"
        >
          <div className="mx-auto max-w-6xl px-5 sm:px-8">
            <h2 className="text-2xl font-bold tracking-tight text-[#0F172A] sm:text-3xl">
              Hướng dẫn bắt đầu nhanh
            </h2>
            <p className="mt-2 text-sm text-[#64748B] sm:text-base">
              Tài khoản chưa được xác minh sẽ không xem được RFQ riêng tư, báo giá hoặc tài liệu nội bộ.
            </p>

            <div className="mt-8 grid grid-cols-1 gap-5 md:grid-cols-3">
              {QUICK_GUIDE.map((item) => (
                <div
                  key={item.step}
                  className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] p-6"
                >
                  <span className="inline-flex h-7 w-7 items-center justify-center rounded-full border border-[#E2E8F0] bg-[#F8FAFC] text-xs font-semibold tabular-nums text-[#0F172A]">
                    {item.step}
                  </span>
                  <h3 className="mt-3 text-base font-semibold text-[#0F172A]">
                    {item.title}
                  </h3>
                  <p className="mt-2 text-sm leading-relaxed text-[#64748B]">
                    {item.description}
                  </p>
                </div>
              ))}
            </div>
          </div>
        </section>
      </main>

      <footer id="ho-tro" className="border-t border-[#E2E8F0] bg-[#FFFFFF]">
        <div className="mx-auto flex max-w-6xl flex-col gap-6 px-5 py-10 sm:px-8 md:flex-row md:items-center md:justify-between">
          <div>
            <p className="text-base font-bold text-[#0F172A]">ProcureVN</p>
            <p className="mt-1 text-xs text-[#64748B]">
              © 2026 ProcureVN. Prototype nền tảng thu mua B2B minh bạch &amp; bảo mật.
            </p>
            <p className="mt-2 text-xs text-[#64748B]">
              Email hỗ trợ:{' '}
              <span className="font-medium text-[#0F172A]">support@procurevn.demo</span>
              {' · '}
              Hotline mẫu: <span className="font-medium text-[#0F172A]">1900 1234</span>
            </p>
          </div>

          <div className="flex flex-wrap gap-6 text-xs font-medium text-[#64748B]">
            <a href="#quy-trinh" className="hover:text-[#0F172A]">
              Quy trình thu mua
            </a>
            <a href="#loi-ich" className="hover:text-[#0F172A]">
              Lợi ích &amp; bảo mật
            </a>
            <a href="#huong-dan" className="hover:text-[#0F172A]">
              Hướng dẫn sử dụng
            </a>
            <Link to="/login" className="hover:text-[#0F172A]">
              Đăng nhập
            </Link>
          </div>
        </div>
      </footer>
    </div>
  );
}
