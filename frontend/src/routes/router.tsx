import { createBrowserRouter } from 'react-router-dom';
import {
  Building2,
  ClipboardCheck,
  FileSpreadsheet,
  FileText,
  LayoutDashboard,
  Package,
  ReceiptText,
  Store,
} from 'lucide-react';
import { RequireAuth, RequireVerifiedRole } from '../auth/RouteGuards';
import AdminLayout from '../layouts/AdminLayout';
import PortalLayout from '../layouts/PortalLayout';
import AdminAuditLogsPage from '../pages/admin/AdminAuditLogsPage';
import AdminOrganizationsPage from '../pages/admin/AdminOrganizationsPage';
import AdminUsersPage from '../pages/admin/AdminUsersPage';
import BuyerApprovalDetailPage from '../pages/buyer/BuyerApprovalDetailPage';
import BuyerApprovalsPage from '../pages/buyer/BuyerApprovalsPage';
import BuyerDashboardPage from '../pages/buyer/BuyerDashboardPage';
import BuyerPoDetailPage from '../pages/buyer/BuyerPoDetailPage';
import BuyerPosPage from '../pages/buyer/BuyerPosPage';
import BuyerRfqCreatePage from '../pages/buyer/BuyerRfqCreatePage';
import BuyerRfqDetailPage from '../pages/buyer/BuyerRfqDetailPage';
import BuyerRfqListPage from '../pages/buyer/BuyerRfqListPage';
import BuyerSuppliersPage from '../pages/buyer/BuyerSuppliersPage';
import AuthPage from '../pages/public/AuthPage';
import ForgotPasswordPage from '../pages/public/ForgotPasswordPage';
import LandingPage from '../pages/public/LandingPage';
import PendingVerificationPage from '../pages/public/PendingVerificationPage';
import ResetPasswordPage from '../pages/public/ResetPasswordPage';
import SupplierDashboardPage from '../pages/supplier/SupplierDashboardPage';
import SupplierInvitedRfqsPage from '../pages/supplier/SupplierInvitedRfqsPage';
import SupplierPoDetailPage from '../pages/supplier/SupplierPoDetailPage';
import SupplierPosPage from '../pages/supplier/SupplierPosPage';
import SupplierProfilePage from '../pages/supplier/SupplierProfilePage';
import SupplierQuotationsPage from '../pages/supplier/SupplierQuotationsPage';

const BUYER_NAV = [
  { to: '/buyer', label: 'Dashboard', icon: LayoutDashboard, end: true },
  { to: '/buyer/rfqs', label: 'Yêu cầu & RFQ', icon: FileText },
  { to: '/buyer/suppliers', label: 'Nhà cung cấp', icon: Store },
  { to: '/buyer/approvals', label: 'Phê duyệt', icon: ClipboardCheck },
  { to: '/buyer/pos', label: 'Đơn đặt hàng (PO)', icon: ReceiptText },
];

const SUPPLIER_NAV = [
  { to: '/supplier', label: 'Tổng quan', icon: LayoutDashboard, end: true },
  { to: '/supplier/profile', label: 'Hồ sơ doanh nghiệp', icon: Building2 },
  { to: '/supplier/rfqs', label: 'RFQ được mời', icon: FileText },
  { to: '/supplier/quotations', label: 'Báo giá của tôi', icon: FileSpreadsheet },
  { to: '/supplier/pos', label: 'Đơn hàng (PO)', icon: Package },
];

export const router = createBrowserRouter([
  {
    path: '/',
    element: <LandingPage />,
  },
  {
    path: '/login',
    element: <AuthPage initialTab="login" />,
  },
  {
    path: '/register',
    element: <AuthPage initialTab="register" />,
  },
  {
    path: '/forgot-password',
    element: <ForgotPasswordPage />,
  },
  {
    path: '/reset-password',
    element: <ResetPasswordPage />,
  },
  {
    path: '/pending-verification',
    element: (
      <RequireAuth>
        <PendingVerificationPage />
      </RequireAuth>
    ),
  },
  {
    path: '/buyer',
    element: (
      <RequireVerifiedRole allowedRoles={['BUYER_STAFF', 'BUYER_APPROVER', 'BUYER_ADMIN']}>
        <PortalLayout
          portalLabel="Buyer"
          navItems={BUYER_NAV}
          footerNote="Dữ liệu RFQ, báo giá và PO được cô lập theo từng doanh nghiệp mua."
        />
      </RequireVerifiedRole>
    ),
    children: [
      { index: true, element: <BuyerDashboardPage /> },
      { path: 'suppliers', element: <BuyerSuppliersPage /> },
      { path: 'rfqs', element: <BuyerRfqListPage /> },
      { path: 'rfqs/new', element: <BuyerRfqCreatePage /> },
      { path: 'rfqs/:rfqId/edit', element: <BuyerRfqCreatePage /> },
      { path: 'rfqs/:rfqId', element: <BuyerRfqDetailPage /> },
      { path: 'approvals', element: <BuyerApprovalsPage /> },
      { path: 'approvals/:approvalId', element: <BuyerApprovalDetailPage /> },
      { path: 'pos', element: <BuyerPosPage /> },
      { path: 'pos/:poId', element: <BuyerPoDetailPage /> },
    ],
  },
  {
    path: '/supplier',
    element: (
      <RequireVerifiedRole allowedRoles={['SUPPLIER']}>
        <PortalLayout
          portalLabel="Supplier"
          navItems={SUPPLIER_NAV}
          footerNote="Báo giá của bạn luôn được bảo mật riêng tư; các nhà cung cấp cạnh tranh không thể xem."
        />
      </RequireVerifiedRole>
    ),
    children: [
      { index: true, element: <SupplierDashboardPage /> },
      { path: 'profile', element: <SupplierProfilePage /> },
      { path: 'rfqs', element: <SupplierInvitedRfqsPage /> },
      { path: 'quotations', element: <SupplierQuotationsPage /> },
      { path: 'pos', element: <SupplierPosPage /> },
      { path: 'pos/:poId', element: <SupplierPoDetailPage /> },
    ],
  },
  {
    path: '/admin',
    element: (
      <RequireVerifiedRole allowedRoles={['ADMIN']}>
        <AdminLayout />
      </RequireVerifiedRole>
    ),
    children: [
      { index: true, element: <AdminOrganizationsPage /> },
      { path: 'users', element: <AdminUsersPage /> },
      { path: 'audit-logs', element: <AdminAuditLogsPage /> },
    ],
  },
]);
