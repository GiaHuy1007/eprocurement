-- Seed idempotent demo data for ProcureVN E-Procurement prototype.
-- Demo credentials:
--   Admin: admin@procurevn.demo / Admin@123456
--   Buyer & Suppliers (demo): Demo@123456
-- All sample business entities/transactions are flagged is_demo_data = TRUE.

INSERT INTO organizations (name, tax_code, type, status, address, contact_person, email, phone, is_demo_data, created_at, updated_at)
VALUES
    ('ProcureVN Platform', '0000000000', 'PLATFORM', 'APPROVED', 'TP. Hồ Chí Minh', 'Quản trị hệ thống', 'admin@procurevn.demo', '19001234', FALSE, NOW() - INTERVAL '45 days', NOW() - INTERVAL '45 days')
ON CONFLICT (tax_code) DO NOTHING;

INSERT INTO organizations (name, tax_code, type, status, address, contact_person, email, phone, categories, products_services, capabilities, is_demo_data, created_at, updated_at)
VALUES
    ('Công ty TNHH Thương mại An Việt', '0310000001', 'BUYER', 'APPROVED', 'KCN Tân Bình, TP. Hồ Chí Minh', 'Nguyễn Minh Khang', 'buyer@anviet.demo', '0901000001', NULL, NULL, NULL, TRUE, NOW() - INTERVAL '40 days', NOW() - INTERVAL '40 days'),
    ('Công ty CP Bao Bì Minh Phát', '0310000101', 'SUPPLIER', 'APPROVED', 'KCN Sóng Thần, Bình Dương', 'Phạm Văn Minh', 'sales@minhphat.demo', '0902000101', 'Bao bì carton, Đóng gói công nghiệp', 'Thùng carton 3-5-7 lớp sóng BC, in flexo theo quy cách', '120.000 thùng/tháng, giao nội thành 3-5 ngày', TRUE, NOW() - INTERVAL '40 days', NOW() - INTERVAL '40 days'),
    ('Công ty TNHH Carton Đại Nam', '0310000102', 'SUPPLIER', 'APPROVED', 'KCN Amata, Đồng Nai', 'Đỗ Hoàng Nam', 'sales@dainam.demo', '0902000102', 'Bao bì carton, Giấy công nghiệp', 'Thùng carton 5 lớp giá cạnh tranh, hộp kraft', '80.000 thùng/tháng, giao hàng toàn miền Nam', TRUE, NOW() - INTERVAL '40 days', NOW() - INTERVAL '40 days'),
    ('Công ty TNHH Bao Bì Tân Tiến', '0310000103', 'SUPPLIER', 'APPROVED', 'Quận Bình Tân, TP. Hồ Chí Minh', 'Võ Thị Lan', 'sales@tantien.demo', '0902000103', 'Bao bì carton, Băng keo & màng PE', 'Thùng carton xuất khẩu, băng keo OPP, màng quấn pallet', '100.000 thùng/tháng, chứng nhận ISO 9001', TRUE, NOW() - INTERVAL '40 days', NOW() - INTERVAL '40 days'),
    ('Công ty TNHH In Ấn & Bao Bì Phú Gia', '0310000199', 'SUPPLIER', 'PENDING', 'Huyện Hóc Môn, TP. Hồ Chí Minh', 'Huỳnh Gia Phú', 'sales@phugia.demo', '0902000199', 'Bao bì carton, Tem nhãn', 'Hộp carton in offset, tem nhãn mã vạch', '40.000 hộp/tháng (đang chờ xác minh hồ sơ)', TRUE, NOW() - INTERVAL '2 days', NOW() - INTERVAL '2 days')
ON CONFLICT (tax_code) DO NOTHING;

INSERT INTO users (organization_id, full_name, email, phone, password_hash, role, status, created_at, updated_at)
SELECT o.id, v.full_name, v.email, v.phone, v.password_hash, v.role, 'ACTIVE', NOW() - INTERVAL '40 days', NOW() - INTERVAL '40 days'
FROM (VALUES
    ('0000000000', 'Quản trị viên hệ thống', 'admin@procurevn.demo', '19001234', '$2a$10$If0T7ZD5xxciBFj2OMBMbeiApvUZwdEGFLUN60/HbACXi1wAInGl.', 'ADMIN'),
    ('0310000001', 'Nguyễn Minh Khang', 'buyer@anviet.demo', '0901000001', '$2a$10$sCioH.pMXKADlxWF1JgdRO/Yy7PzqcfdbJL.QjV6f3MHdT2hxIP9C', 'BUYER_ADMIN'),
    ('0310000001', 'Lê Thu Hà', 'staff@anviet.demo', '0901000002', '$2a$10$sCioH.pMXKADlxWF1JgdRO/Yy7PzqcfdbJL.QjV6f3MHdT2hxIP9C', 'BUYER_STAFF'),
    ('0310000001', 'Trần Quốc Bảo', 'approver@anviet.demo', '0901000003', '$2a$10$sCioH.pMXKADlxWF1JgdRO/Yy7PzqcfdbJL.QjV6f3MHdT2hxIP9C', 'BUYER_APPROVER'),
    ('0310000101', 'Phạm Văn Minh', 'sales@minhphat.demo', '0902000101', '$2a$10$sCioH.pMXKADlxWF1JgdRO/Yy7PzqcfdbJL.QjV6f3MHdT2hxIP9C', 'SUPPLIER'),
    ('0310000102', 'Đỗ Hoàng Nam', 'sales@dainam.demo', '0902000102', '$2a$10$sCioH.pMXKADlxWF1JgdRO/Yy7PzqcfdbJL.QjV6f3MHdT2hxIP9C', 'SUPPLIER'),
    ('0310000103', 'Võ Thị Lan', 'sales@tantien.demo', '0902000103', '$2a$10$sCioH.pMXKADlxWF1JgdRO/Yy7PzqcfdbJL.QjV6f3MHdT2hxIP9C', 'SUPPLIER'),
    ('0310000199', 'Huỳnh Gia Phú', 'sales@phugia.demo', '0902000199', '$2a$10$sCioH.pMXKADlxWF1JgdRO/Yy7PzqcfdbJL.QjV6f3MHdT2hxIP9C', 'SUPPLIER')
) AS v(tax_code, full_name, email, phone, password_hash, role)
JOIN organizations o ON o.tax_code = v.tax_code
ON CONFLICT (email) DO NOTHING;

-- 3 historical completed deals (15-30 days ago) so all 3 Carton Suppliers carry baseline ratings.
INSERT INTO rfqs (code, buyer_org_id, created_by, title, item_name, specifications, quantity, unit, delivery_location, delivery_deadline, quotation_deadline, terms, target_budget, show_budget_to_supplier, visibility, status, is_demo_data, created_at, updated_at)
SELECT v.code, b.id, u.id, v.title, v.item_name, v.specs, 500, 'thùng', 'KCN Tân Bình, TP. Hồ Chí Minh',
       CURRENT_DATE - 10, NOW() - INTERVAL '25 days', 'Công nợ 30 ngày, giao tại kho An Việt', v.budget, FALSE, 'PRIVATE', 'PO_ISSUED', TRUE,
       v.created_at, v.created_at
FROM (VALUES
    ('RFQ-2026-DEMO-01', 'Mua 500 thùng carton 5 lớp đợt 1 (Demo)', 'Thùng carton 5 lớp sóng BC', '60 x 40 x 40 cm, in đen 1 màu', 9500000.00, NOW() - INTERVAL '30 days'),
    ('RFQ-2026-DEMO-02', 'Mua 500 thùng carton 5 lớp đợt 2 (Demo)', 'Thùng carton 5 lớp sóng BC', '55 x 40 x 35 cm, chịu lực xuất khẩu', 9200000.00, NOW() - INTERVAL '26 days'),
    ('RFQ-2026-DEMO-03', 'Mua 500 thùng carton chống ẩm (Demo)', 'Thùng carton 5 lớp chống ẩm', '60 x 45 x 40 cm, phủ chống thấm', 10000000.00, NOW() - INTERVAL '22 days')
) AS v(code, title, item_name, specs, budget, created_at)
JOIN organizations b ON b.tax_code = '0310000001'
JOIN users u ON u.email = 'staff@anviet.demo'
ON CONFLICT (code) DO NOTHING;

-- 1 open sample RFQ ready for side-by-side comparison and AI simulated scoring.
INSERT INTO rfqs (code, buyer_org_id, created_by, title, item_name, specifications, quantity, unit, delivery_location, delivery_deadline, quotation_deadline, terms, target_budget, show_budget_to_supplier, visibility, status, is_demo_data, created_at, updated_at)
SELECT 'RFQ-2026-DEMO-04', b.id, u.id,
       'Mua 500 thùng carton 5 lớp sóng BC (Dữ liệu demo)',
       'Thùng carton 5 lớp sóng BC',
       'Kích thước 60 x 40 x 40 cm, giấy kraft nâu, in logo 1 màu đen, đóng bó 20 thùng.',
       500, 'thùng', 'KCN Tân Bình, TP. Hồ Chí Minh',
       CURRENT_DATE + 21, NOW() + INTERVAL '14 days',
       'Ưu tiên công nợ 30 ngày, giao hàng tại kho An Việt, hỗ trợ đổi trả hàng lỗi.',
       10000000.00, FALSE, 'PRIVATE', 'OPEN', TRUE,
       NOW() - INTERVAL '2 days', NOW() - INTERVAL '2 days'
FROM organizations b
JOIN users u ON u.email = 'staff@anviet.demo'
WHERE b.tax_code = '0310000001'
ON CONFLICT (code) DO NOTHING;

-- Invitations for historical completed RFQs
INSERT INTO rfq_invitations (rfq_id, supplier_org_id, status, invited_at, viewed_at)
SELECT r.id, s.id, 'QUOTED', r.created_at, r.created_at + INTERVAL '2 hours'
FROM (VALUES
    ('RFQ-2026-DEMO-01', '0310000101'),
    ('RFQ-2026-DEMO-02', '0310000102'),
    ('RFQ-2026-DEMO-03', '0310000103')
) AS v(rfq_code, tax_code)
JOIN rfqs r ON r.code = v.rfq_code
JOIN organizations s ON s.tax_code = v.tax_code
ON CONFLICT (rfq_id, supplier_org_id) DO NOTHING;

-- Invitations for open demo RFQ-2026-DEMO-04 (all 3 carton suppliers)
INSERT INTO rfq_invitations (rfq_id, supplier_org_id, status, invited_at, viewed_at)
SELECT r.id, s.id, 'QUOTED', r.created_at, r.created_at + INTERVAL '3 hours'
FROM rfqs r
JOIN organizations s ON s.tax_code IN ('0310000101', '0310000102', '0310000103')
WHERE r.code = 'RFQ-2026-DEMO-04'
ON CONFLICT (rfq_id, supplier_org_id) DO NOTHING;

-- Winning quotations for historical deals
INSERT INTO quotations (rfq_id, supplier_org_id, submitted_by, unit_price, quantity, total_price, delivery_days, payment_terms, valid_until, notes, status, submitted_at, updated_at)
SELECT r.id, s.id, su.id, v.unit_price, 500, v.total_price, v.delivery_days, v.payment_terms, CURRENT_DATE - 5, v.notes, 'SELECTED', r.created_at + INTERVAL '6 hours', r.created_at + INTERVAL '6 hours'
FROM (VALUES
    ('RFQ-2026-DEMO-01', '0310000101', 'sales@minhphat.demo', 18500.00, 9250000.00, 5, 'Công nợ 30 ngày', 'Đơn hàng mẫu đợt 1 (Demo)'),
    ('RFQ-2026-DEMO-02', '0310000102', 'sales@dainam.demo', 17900.00, 8950000.00, 7, 'Công nợ 15 ngày', 'Đơn hàng mẫu đợt 2 (Demo)'),
    ('RFQ-2026-DEMO-03', '0310000103', 'sales@tantien.demo', 19200.00, 9600000.00, 4, 'Công nợ 30 ngày', 'Đơn hàng mẫu chống ẩm (Demo)')
) AS v(rfq_code, tax_code, sup_email, unit_price, total_price, delivery_days, payment_terms, notes)
JOIN rfqs r ON r.code = v.rfq_code
JOIN organizations s ON s.tax_code = v.tax_code
JOIN users su ON su.email = v.sup_email
ON CONFLICT (rfq_id, supplier_org_id) DO NOTHING;

-- 3 submitted quotations for open demo RFQ-2026-DEMO-04
INSERT INTO quotations (rfq_id, supplier_org_id, submitted_by, unit_price, quantity, total_price, delivery_days, payment_terms, valid_until, notes, status, submitted_at, updated_at)
SELECT r.id, s.id, su.id, v.unit_price, 500, v.total_price, v.delivery_days, v.payment_terms, CURRENT_DATE + 30, v.notes, 'SUBMITTED', NOW() - INTERVAL '1 day', NOW() - INTERVAL '1 day'
FROM (VALUES
    ('0310000101', 'sales@minhphat.demo', 18500.00, 9250000.00, 5, 'Công nợ 30 ngày', 'Miễn phí vận chuyển nội thành, hỗ trợ xuất hóa đơn VAT.'),
    ('0310000102', 'sales@dainam.demo', 17900.00, 8950000.00, 9, 'Tạm ứng 50%', 'Đơn giá cạnh tranh, cần tạm ứng 50% khi xác nhận đơn hàng.'),
    ('0310000103', 'sales@tantien.demo', 19200.00, 9600000.00, 6, 'Công nợ 15 ngày', 'Giấy chuẩn xuất khẩu, tặng kèm băng keo đóng gói.')
) AS v(tax_code, sup_email, unit_price, total_price, delivery_days, payment_terms, notes)
JOIN rfqs r ON r.code = 'RFQ-2026-DEMO-04'
JOIN organizations s ON s.tax_code = v.tax_code
JOIN users su ON su.email = v.sup_email
ON CONFLICT (rfq_id, supplier_org_id) DO NOTHING;

-- Approved requests for historical deals
INSERT INTO approval_requests (rfq_id, quotation_id, requested_by, approver_id, ai_summary_snapshot, justification, decision_note, status, decided_at, created_at)
SELECT r.id, q.id, req.id, app.id,
       'Phê duyệt dữ liệu mẫu để tạo lịch sử đánh giá nhà cung cấp. [AI Mô phỏng — Quyết định cuối do người có thẩm quyền]',
       'Đáp ứng tiến độ và ngân sách dự kiến (Demo).',
       'Đồng ý phê duyệt (Dữ liệu demo).',
       'APPROVED', r.created_at + INTERVAL '18 hours', r.created_at + INTERVAL '12 hours'
FROM rfqs r
JOIN quotations q ON q.rfq_id = r.id AND q.status = 'SELECTED'
JOIN users req ON req.email = 'staff@anviet.demo'
JOIN users app ON app.email = 'approver@anviet.demo'
WHERE r.code IN ('RFQ-2026-DEMO-01', 'RFQ-2026-DEMO-02', 'RFQ-2026-DEMO-03')
  AND NOT EXISTS (SELECT 1 FROM approval_requests ar WHERE ar.rfq_id = r.id);

-- Completed historical POs (PO-2026-001..003)
INSERT INTO purchase_orders (po_number, rfq_id, quotation_id, buyer_org_id, supplier_org_id, issued_by, total_amount, delivery_location, expected_delivery_date, payment_terms, status, is_demo_data, created_at, updated_at)
SELECT v.po_number, r.id, q.id, r.buyer_org_id, q.supplier_org_id, app.id, q.total_price, r.delivery_location,
       CURRENT_DATE - 10, q.payment_terms, 'COMPLETED', TRUE, r.created_at + INTERVAL '24 hours', r.created_at + INTERVAL '6 days'
FROM (VALUES
    ('PO-2026-001', 'RFQ-2026-DEMO-01'),
    ('PO-2026-002', 'RFQ-2026-DEMO-02'),
    ('PO-2026-003', 'RFQ-2026-DEMO-03')
) AS v(po_number, rfq_code)
JOIN rfqs r ON r.code = v.rfq_code
JOIN quotations q ON q.rfq_id = r.id AND q.status = 'SELECTED'
JOIN users app ON app.email = 'approver@anviet.demo'
ON CONFLICT (po_number) DO NOTHING;

-- Baseline supplier reviews feeding Directory & Simulated AI reputation
INSERT INTO supplier_reviews (po_id, buyer_org_id, supplier_org_id, rating, comment, created_at)
SELECT po.id, po.buyer_org_id, po.supplier_org_id, v.rating, v.comment, po.updated_at + INTERVAL '1 day'
FROM (VALUES
    ('PO-2026-001', 5, 'Giao đúng hẹn, thùng cứng đạt chuẩn đóng hàng (Dữ liệu demo).'),
    ('PO-2026-002', 4, 'Giá tốt, chất lượng ổn định, giao hàng chậm nhẹ 1 ngày (Dữ liệu demo).'),
    ('PO-2026-003', 5, 'Đóng gói chuyên nghiệp, hỗ trợ chứng từ nhanh chóng (Dữ liệu demo).')
) AS v(po_number, rating, comment)
JOIN purchase_orders po ON po.po_number = v.po_number
ON CONFLICT (po_id) DO NOTHING;

-- Sample isolated clarification thread between Buyer An Việt and Bao Bì Minh Phát
INSERT INTO rfq_messages (rfq_id, supplier_org_id, sender_user_id, content, created_at)
SELECT r.id, s.id, su.id, 'Cho bên mình hỏi có yêu cầu in logo 1 màu ở cả 4 mặt thùng hay chỉ 2 mặt chính?', NOW() - INTERVAL '20 hours'
FROM rfqs r
JOIN organizations s ON s.tax_code = '0310000101'
JOIN users su ON su.email = 'sales@minhphat.demo'
WHERE r.code = 'RFQ-2026-DEMO-04'
  AND NOT EXISTS (SELECT 1 FROM rfq_messages m WHERE m.rfq_id = r.id AND m.supplier_org_id = s.id);

INSERT INTO rfq_messages (rfq_id, supplier_org_id, sender_user_id, content, created_at)
SELECT r.id, s.id, bu.id, 'An Việt chỉ cần in logo đen 1 màu trên 2 mặt chính. Vui lòng cập nhật báo giá chính thức qua biểu mẫu báo giá.', NOW() - INTERVAL '18 hours'
FROM rfqs r
JOIN organizations s ON s.tax_code = '0310000101'
JOIN users bu ON bu.email = 'staff@anviet.demo'
WHERE r.code = 'RFQ-2026-DEMO-04'
  AND (SELECT COUNT(*) FROM rfq_messages m WHERE m.rfq_id = r.id AND m.supplier_org_id = s.id) = 1;

-- Backdated audit seed entries (20 days ago so fresh admin tests remain newest).
INSERT INTO audit_logs (actor_user_id, actor_org_id, actor_role, action, target_type, target_id, metadata_json, ip_address, created_at)
SELECT adm.id, adm.organization_id, 'ADMIN', 'ORG_APPROVED', 'ORGANIZATION', o.id,
       '{"source":"V2__seed_demo_data","isDemoData":true}', '127.0.0.1', NOW() - INTERVAL '20 days'
FROM users adm
JOIN organizations o ON o.tax_code IN ('0310000001', '0310000101', '0310000102', '0310000103')
WHERE adm.email = 'admin@procurevn.demo'
  AND NOT EXISTS (
      SELECT 1 FROM audit_logs al
      WHERE al.action = 'ORG_APPROVED' AND al.target_type = 'ORGANIZATION' AND al.target_id = o.id
  );
