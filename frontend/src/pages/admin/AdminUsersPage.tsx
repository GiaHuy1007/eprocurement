import { useCallback, useEffect, useState } from 'react';
import { Lock, Search, Unlock } from 'lucide-react';
import { listAdminUsers, lockUser, unlockUser } from '../../api/adminApi';
import { ApiClientError } from '../../api/client';
import { useAuth } from '../../auth/AuthContext';
import type { AdminUser } from '../../types/admin';
import type { UserRole, UserStatus } from '../../types/auth';

export default function AdminUsersPage() {
  const { user: currentUser } = useAuth();
  const [users, setUsers] = useState<AdminUser[]>([]);
  const [searchInput, setSearchInput] = useState('');
  const [statusFilter, setStatusFilter] = useState<'' | UserStatus>('');
  const [roleFilter, setRoleFilter] = useState<'' | UserRole>('');
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadUsers = useCallback(async () => {
    setLoading(true);
    setErrorMsg(null);
    try {
      const data = await listAdminUsers({
        status: statusFilter || undefined,
        role: roleFilter || undefined,
        q: searchInput.trim() || undefined,
      });
      setUsers(data);
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể tải danh sách tài khoản.');
    } finally {
      setLoading(false);
    }
  }, [statusFilter, roleFilter, searchInput]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadUsers();
    }, 180);
    return () => window.clearTimeout(timer);
  }, [loadUsers]);

  async function handleToggleLock(target: AdminUser) {
    setBusyId(target.id);
    setFeedback(null);
    setErrorMsg(null);
    try {
      if (target.status === 'ACTIVE') {
        await lockUser(target.id);
        setFeedback(`Đã tạm khóa tài khoản ${target.email}.`);
      } else {
        await unlockUser(target.id);
        setFeedback(`Đã mở khóa tài khoản ${target.email}.`);
      }
      await loadUsers();
    } catch (err) {
      setErrorMsg(err instanceof ApiClientError ? err.message : 'Không thể cập nhật trạng thái tài khoản.');
    } finally {
      setBusyId(null);
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-[#0F172A]">Quản lý tài khoản</h1>
          <p className="mt-1 text-sm text-[#64748B]">
            Quản lý tài khoản Admin, Buyer và Supplier; hệ thống không bao giờ hiển thị mật khẩu.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <div className="relative min-w-[240px]">
            <Search
              className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#64748B]"
              aria-hidden="true"
            />
            <input
              type="search"
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              placeholder="Tìm tên, email, doanh nghiệp..."
              aria-label="Tìm tài khoản"
              className="w-full rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] py-2 pl-9 pr-3 text-sm text-[#0F172A] focus:border-[#2563EB] focus:outline-none focus:ring-2 focus:ring-[#2563EB]/20"
            />
          </div>

          <select
            value={roleFilter}
            onChange={(e) => setRoleFilter(e.target.value as '' | UserRole)}
            aria-label="Lọc theo vai trò"
            className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3 py-2 text-sm text-[#0F172A] focus:border-[#2563EB] focus:outline-none"
          >
            <option value="">Tất cả vai trò</option>
            <option value="ADMIN">ADMIN</option>
            <option value="BUYER_ADMIN">BUYER_ADMIN</option>
            <option value="BUYER_STAFF">BUYER_STAFF</option>
            <option value="BUYER_APPROVER">BUYER_APPROVER</option>
            <option value="SUPPLIER">SUPPLIER</option>
          </select>

          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value as '' | UserStatus)}
            aria-label="Lọc theo trạng thái tài khoản"
            className="rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3 py-2 text-sm text-[#0F172A] focus:border-[#2563EB] focus:outline-none"
          >
            <option value="">Tất cả trạng thái</option>
            <option value="ACTIVE">Đang hoạt động</option>
            <option value="LOCKED">Tạm khóa</option>
          </select>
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

      <div className="overflow-hidden rounded-lg border border-[#E2E8F0] bg-[#FFFFFF]">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-[#E2E8F0] bg-[#F8FAFC] text-xs font-medium text-[#64748B]">
              <tr>
                <th className="px-5 py-3">Người dùng</th>
                <th className="px-4 py-3">Doanh nghiệp</th>
                <th className="px-4 py-3">Vai trò</th>
                <th className="px-4 py-3">Trạng thái DN</th>
                <th className="px-4 py-3">Trạng thái TK</th>
                <th className="px-5 py-3 text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#E2E8F0]">
              {loading ? (
                <tr>
                  <td colSpan={6} className="px-5 py-8 text-center text-sm text-[#64748B]">
                    Đang tải danh sách tài khoản...
                  </td>
                </tr>
              ) : users.length === 0 ? (
                <tr>
                  <td colSpan={6} className="px-5 py-8 text-center text-sm text-[#64748B]">
                    Không tìm thấy tài khoản phù hợp.
                  </td>
                </tr>
              ) : (
                users.map((item) => {
                  const isSelf = item.id === currentUser?.userId;
                  return (
                    <tr key={item.id} className="hover:bg-[#F8FAFC]">
                      <td className="px-5 py-3.5">
                        <p className="font-medium text-[#0F172A]">{item.fullName}</p>
                        <p className="text-xs text-[#64748B]">{item.email}</p>
                      </td>
                      <td className="px-4 py-3.5 text-[#0F172A]">{item.orgName}</td>
                      <td className="px-4 py-3.5 text-xs font-medium text-[#64748B]">
                        {item.role}
                      </td>
                      <td className="px-4 py-3.5 text-xs text-[#64748B]">
                        {item.orgStatus ?? '—'}
                      </td>
                      <td className="px-4 py-3.5">
                        <span
                          className={`inline-flex whitespace-nowrap rounded-full border px-2.5 py-0.5 text-xs font-medium ${
                            item.status === 'ACTIVE'
                              ? 'border-[#BFDBFE] bg-[#EFF6FF] text-[#2563EB]'
                              : 'border-[#E2E8F0] bg-[#F8FAFC] text-[#64748B]'
                          }`}
                        >
                          {item.status === 'ACTIVE' ? 'Hoạt động' : 'Tạm khóa'}
                        </span>
                      </td>
                      <td className="px-5 py-3.5 text-right">
                        <button
                          type="button"
                          disabled={isSelf || busyId === item.id}
                          onClick={() => void handleToggleLock(item)}
                          title={isSelf ? 'Không thể tự tạm khóa tài khoản của bạn' : undefined}
                          className="inline-flex items-center gap-1.5 rounded-lg border border-[#E2E8F0] bg-[#FFFFFF] px-3 py-1.5 text-xs font-medium text-[#0F172A] hover:bg-[#F8FAFC] disabled:opacity-40"
                        >
                          {item.status === 'ACTIVE' ? (
                            <>
                              <Lock className="h-3.5 w-3.5" aria-hidden="true" />
                              Tạm khóa
                            </>
                          ) : (
                            <>
                              <Unlock className="h-3.5 w-3.5" aria-hidden="true" />
                              Mở khóa
                            </>
                          )}
                        </button>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
