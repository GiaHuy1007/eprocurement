import { useState } from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import { History, LogOut, Menu, ShieldCheck, Users, X } from 'lucide-react';
import { useAuth } from '../auth/AuthContext';

const ADMIN_NAV = [
  { to: '/admin', label: 'Xác minh doanh nghiệp', icon: ShieldCheck, end: true },
  { to: '/admin/users', label: 'Quản lý tài khoản', icon: Users, end: false },
  { to: '/admin/audit-logs', label: 'Lịch sử hoạt động', icon: History, end: false },
];

export default function AdminLayout() {
  const { user, signOut } = useAuth();
  const navigate = useNavigate();
  const [drawerOpen, setDrawerOpen] = useState(false);

  async function handleSignOut() {
    await signOut(() => navigate('/', { replace: true }));
  }

  const sidebarContent = (
    <div className="flex h-full flex-col justify-between bg-[#FFFFFF]">
      <div>
        <div className="flex items-center justify-between border-b border-[#E2E8F0] px-5 py-4">
          <div className="flex items-center gap-2">
            <Link
              to="/admin"
              onClick={() => setDrawerOpen(false)}
              className="text-base font-bold tracking-tight text-[#0F172A]"
            >
              ProcureVN
            </Link>
            <span className="rounded-full border border-[#E2E8F0] bg-[#F8FAFC] px-2 py-0.5 text-[11px] font-medium text-[#64748B]">
              Admin
            </span>
          </div>
          <button
            type="button"
            aria-label="Đóng menu"
            onClick={() => setDrawerOpen(false)}
            className="rounded-lg p-1 text-[#64748B] hover:text-[#0F172A] lg:hidden"
          >
            <X className="h-5 w-5" aria-hidden="true" />
          </button>
        </div>

        <nav className="space-y-1 p-3" aria-label="Điều hướng quản trị">
          {ADMIN_NAV.map((item) => {
            const Icon = item.icon;
            return (
              <NavLink
                key={item.to}
                to={item.to}
                end={item.end}
                onClick={() => setDrawerOpen(false)}
                className={({ isActive }) =>
                  `flex items-center gap-2.5 rounded-lg px-3 py-2.5 text-sm font-medium transition-colors ${
                    isActive
                      ? 'bg-[#EFF6FF] text-[#2563EB]'
                      : 'text-[#64748B] hover:bg-[#F8FAFC] hover:text-[#0F172A]'
                  }`
                }
              >
                <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                <span className="whitespace-nowrap">{item.label}</span>
              </NavLink>
            );
          })}
        </nav>
      </div>

      <div className="border-t border-[#E2E8F0] p-4">
        <div className="flex items-center justify-between gap-2">
          <div className="min-w-0">
            <p className="truncate text-xs font-semibold text-[#0F172A]">
              {user?.fullName ?? 'Quản trị viên'}
            </p>
            <p className="truncate text-[11px] text-[#64748B]">{user?.email}</p>
          </div>
          <button
            type="button"
            onClick={handleSignOut}
            className="inline-flex shrink-0 items-center gap-1 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-2.5 py-1.5 text-xs font-medium text-[#0F172A] hover:bg-[#F8FAFC]"
          >
            <LogOut className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Thoát</span>
          </button>
        </div>
      </div>
    </div>
  );

  return (
    <div className="flex min-h-screen bg-[#F8FAFC] font-sans text-[#0F172A]">
      <aside className="hidden w-60 shrink-0 border-r border-[#E2E8F0] bg-[#FFFFFF] lg:block">
        <div className="sticky top-0 h-screen">{sidebarContent}</div>
      </aside>

      {drawerOpen && (
        <div className="fixed inset-0 z-40 flex lg:hidden">
          <div
            className="fixed inset-0 bg-[#0F172A]/20"
            onClick={() => setDrawerOpen(false)}
            aria-hidden="true"
          />
          <aside className="relative z-50 h-full w-64 border-r border-[#E2E8F0] bg-[#FFFFFF]">
            {sidebarContent}
          </aside>
        </div>
      )}

      <div className="flex min-w-0 flex-1 flex-col">
        <header className="flex items-center justify-between border-b border-[#E2E8F0] bg-[#FFFFFF] px-4 py-3 lg:hidden">
          <div className="flex items-center gap-2">
            <button
              type="button"
              aria-label="Mở menu quản trị"
              onClick={() => setDrawerOpen(true)}
              className="rounded-lg border border-[#E2E8F0] p-1.5 text-[#0F172A]"
            >
              <Menu className="h-5 w-5" aria-hidden="true" />
            </button>
            <Link to="/admin" className="text-sm font-bold text-[#0F172A]">
              ProcureVN · Admin
            </Link>
          </div>
        </header>

        <main className="mx-auto w-full max-w-[1400px] flex-1 px-4 py-6 sm:px-6 lg:px-8">
          <Outlet />
        </main>

        <footer className="border-t border-[#E2E8F0] bg-[#FFFFFF] px-4 py-3 text-xs text-[#64748B] sm:px-6 lg:px-8">
          Mọi thao tác duyệt, từ chối và tạm khóa đều được ghi vào Lịch sử hoạt động (Audit Log).
          Hệ thống không bao giờ hiển thị mật khẩu người dùng.
        </footer>
      </div>
    </div>
  );
}
