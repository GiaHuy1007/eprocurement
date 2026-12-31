package com.eproc.dashboard;

import com.eproc.po.PoStatus;
import com.eproc.rfq.RfqStatus;
import com.eproc.security.UserPrincipal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardService {

    private static final Map<String, String> RFQ_STATUS_LABELS = new LinkedHashMap<>();
    private static final Map<String, String> PO_STATUS_LABELS = new LinkedHashMap<>();
    private static final Map<String, String> QUOTATION_STATUS_LABELS = new LinkedHashMap<>();

    static {
        RFQ_STATUS_LABELS.put("DRAFT", "Nháp (PR)");
        RFQ_STATUS_LABELS.put("OPEN", "Đang mở");
        RFQ_STATUS_LABELS.put("EVALUATING", "Đang đánh giá");
        RFQ_STATUS_LABELS.put("PENDING_APPROVAL", "Chờ duyệt");
        RFQ_STATUS_LABELS.put("APPROVED", "Đã duyệt");
        RFQ_STATUS_LABELS.put("PO_ISSUED", "Đã tạo PO");
        RFQ_STATUS_LABELS.put("CLOSED", "Đã đóng");
        RFQ_STATUS_LABELS.put("CANCELLED", "Đã hủy");

        PO_STATUS_LABELS.put("ISSUED", "Đã phát hành");
        PO_STATUS_LABELS.put("CONFIRMED", "Đã xác nhận");
        PO_STATUS_LABELS.put("DELIVERING", "Đang giao hàng");
        PO_STATUS_LABELS.put("COMPLETED", "Hoàn tất");
        PO_STATUS_LABELS.put("CANCELLED", "Đã hủy");

        QUOTATION_STATUS_LABELS.put("SUBMITTED", "Đã gửi");
        QUOTATION_STATUS_LABELS.put("UNDER_REVIEW", "Đang xem xét");
        QUOTATION_STATUS_LABELS.put("SELECTED", "Được chọn");
        QUOTATION_STATUS_LABELS.put("NOT_SELECTED", "Không được chọn");
    }

    private final JdbcTemplate jdbcTemplate;

    public DashboardService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public BuyerDashboardResponse getBuyerDashboard(UserPrincipal principal, boolean includeDemo) {
        Long buyerOrgId = principal.orgId();
        String rfqDemoFilter = includeDemo ? "" : " AND r.is_demo_data = FALSE";
        String poDemoFilter = includeDemo ? "" : " AND po.is_demo_data = FALSE";

        long[] rfqCounts = jdbcTemplate.queryForObject(
                "SELECT COUNT(*), COALESCE(SUM(CASE WHEN r.is_demo_data THEN 1 ELSE 0 END), 0) "
                        + "FROM rfqs r WHERE r.buyer_org_id = ?" + rfqDemoFilter,
                (rs, rowNum) -> new long[]{rs.getLong(1), rs.getLong(2)},
                buyerOrgId
        );
        long totalRfqs = rfqCounts == null ? 0 : rfqCounts[0];
        long demoRfqCount = rfqCounts == null ? 0 : rfqCounts[1];

        Map<String, Long> rfqStatusMap = queryStatusCounts(
                "SELECT r.status, COUNT(*) FROM rfqs r WHERE r.buyer_org_id = ?" + rfqDemoFilter + " GROUP BY r.status",
                buyerOrgId
        );
        List<StatusCountPoint> rfqsByStatus = buildOrderedSeries(RFQ_STATUS_LABELS, rfqStatusMap);

        Long invitationsObj = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM rfq_invitations i JOIN rfqs r ON r.id = i.rfq_id "
                        + "WHERE r.buyer_org_id = ? AND r.status <> 'DRAFT'" + rfqDemoFilter,
                Long.class, buyerOrgId
        );
        Long quotesObj = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM quotations q JOIN rfqs r ON r.id = q.rfq_id "
                        + "WHERE r.buyer_org_id = ? AND r.status <> 'DRAFT'" + rfqDemoFilter,
                Long.class, buyerOrgId
        );
        long totalInvitations = invitationsObj == null ? 0 : invitationsObj;
        long totalQuotations = quotesObj == null ? 0 : quotesObj;
        double responseRate = totalInvitations == 0
                ? 0.0
                : Math.min(100.0, Math.round((totalQuotations * 1000.0) / totalInvitations) / 10.0);

        Object[] poAgg = jdbcTemplate.queryForObject(
                "SELECT COUNT(*), COALESCE(SUM(CASE WHEN po.is_demo_data THEN 1 ELSE 0 END), 0), "
                        + "COALESCE(SUM(CASE WHEN po.status <> 'CANCELLED' THEN po.total_amount ELSE 0 END), 0) "
                        + "FROM purchase_orders po WHERE po.buyer_org_id = ?" + poDemoFilter,
                (rs, rowNum) -> new Object[]{rs.getLong(1), rs.getLong(2), rs.getBigDecimal(3)},
                buyerOrgId
        );
        long totalPos = poAgg == null ? 0 : (long) poAgg[0];
        long demoPoCount = poAgg == null ? 0 : (long) poAgg[1];
        BigDecimal totalPoValue = poAgg == null || poAgg[2] == null ? BigDecimal.ZERO : (BigDecimal) poAgg[2];

        Map<String, Long> poStatusMap = queryStatusCounts(
                "SELECT po.status, COUNT(*) FROM purchase_orders po WHERE po.buyer_org_id = ?" + poDemoFilter + " GROUP BY po.status",
                buyerOrgId
        );
        List<StatusCountPoint> posByStatus = buildOrderedSeries(PO_STATUS_LABELS, poStatusMap);

        Double rawAvgHours = jdbcTemplate.queryForObject(
                "SELECT AVG(EXTRACT(EPOCH FROM (po.created_at - r.created_at)) / 3600.0) "
                        + "FROM purchase_orders po JOIN rfqs r ON r.id = po.rfq_id "
                        + "WHERE po.buyer_org_id = ?" + poDemoFilter + rfqDemoFilter,
                Double.class, buyerOrgId
        );
        Double avgProcessingHours = rawAvgHours == null ? null : Math.round(rawAvgHours * 10.0) / 10.0;

        List<MonthlySpendPoint> monthlyPoSpend = jdbcTemplate.query(
                "SELECT TO_CHAR(po.created_at AT TIME ZONE 'UTC', 'YYYY-MM') AS ym, COUNT(*) AS cnt, "
                        + "COALESCE(SUM(po.total_amount), 0) AS amt "
                        + "FROM purchase_orders po WHERE po.buyer_org_id = ? AND po.status <> 'CANCELLED'" + poDemoFilter
                        + " GROUP BY ym ORDER BY ym ASC",
                (rs, rowNum) -> new MonthlySpendPoint(
                        rs.getString("ym"),
                        rs.getLong("cnt"),
                        rs.getBigDecimal("amt")
                ),
                buyerOrgId
        );

        List<TopSupplierPoint> topSuppliers = jdbcTemplate.query(
                "SELECT o.id, o.name, o.is_demo_data, COUNT(*) AS po_cnt, "
                        + "COALESCE(SUM(po.total_amount), 0) AS total_spend "
                        + "FROM purchase_orders po JOIN organizations o ON o.id = po.supplier_org_id "
                        + "WHERE po.buyer_org_id = ? AND po.status <> 'CANCELLED'" + poDemoFilter
                        + " GROUP BY o.id, o.name, o.is_demo_data ORDER BY total_spend DESC LIMIT 5",
                (rs, rowNum) -> new TopSupplierPoint(
                        rs.getLong("id"),
                        rs.getString("name"),
                        rs.getLong("po_cnt"),
                        rs.getBigDecimal("total_spend"),
                        rs.getBoolean("is_demo_data")
                ),
                buyerOrgId
        );

        List<RecentRfqItem> recentRfqs = jdbcTemplate.query(
                "SELECT r.id, r.code, r.title, r.status, r.is_demo_data, r.created_at "
                        + "FROM rfqs r WHERE r.buyer_org_id = ?" + rfqDemoFilter
                        + " ORDER BY r.created_at DESC LIMIT 5",
                (rs, rowNum) -> new RecentRfqItem(
                        rs.getLong("id"),
                        rs.getString("code"),
                        rs.getString("title"),
                        RfqStatus.valueOf(rs.getString("status")),
                        rs.getBoolean("is_demo_data"),
                        toInstant(rs.getTimestamp("created_at"))
                ),
                buyerOrgId
        );

        return new BuyerDashboardResponse(
                includeDemo,
                demoRfqCount > 0 || demoPoCount > 0,
                totalRfqs,
                demoRfqCount,
                totalInvitations,
                totalQuotations,
                responseRate,
                totalPos,
                demoPoCount,
                totalPoValue,
                avgProcessingHours,
                rfqsByStatus,
                posByStatus,
                monthlyPoSpend,
                topSuppliers,
                recentRfqs
        );
    }

    public SupplierDashboardResponse getSupplierDashboard(UserPrincipal principal, boolean includeDemo) {
        Long supplierOrgId = principal.orgId();
        String rfqDemoFilter = includeDemo ? "" : " AND r.is_demo_data = FALSE";
        String poDemoFilter = includeDemo ? "" : " AND po.is_demo_data = FALSE";

        long[] inviteCounts = jdbcTemplate.queryForObject(
                "SELECT COUNT(*), COALESCE(SUM(CASE WHEN r.is_demo_data THEN 1 ELSE 0 END), 0) "
                        + "FROM rfq_invitations i JOIN rfqs r ON r.id = i.rfq_id "
                        + "WHERE i.supplier_org_id = ? AND r.status <> 'DRAFT'" + rfqDemoFilter,
                (rs, rowNum) -> new long[]{rs.getLong(1), rs.getLong(2)},
                supplierOrgId
        );
        long invitedRfqCount = inviteCounts == null ? 0 : inviteCounts[0];
        long demoInvitedCount = inviteCounts == null ? 0 : inviteCounts[1];

        Long openUnquotedObj = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM rfq_invitations i JOIN rfqs r ON r.id = i.rfq_id "
                        + "WHERE i.supplier_org_id = ? AND r.status = 'OPEN' AND r.quotation_deadline > NOW()"
                        + rfqDemoFilter
                        + " AND NOT EXISTS (SELECT 1 FROM quotations q WHERE q.rfq_id = r.id AND q.supplier_org_id = ?)",
                Long.class, supplierOrgId, supplierOrgId
        );
        long openUnquotedRfqCount = openUnquotedObj == null ? 0 : openUnquotedObj;

        Map<String, Long> quoteStatusMap = queryStatusCounts(
                "SELECT q.status, COUNT(*) FROM quotations q JOIN rfqs r ON r.id = q.rfq_id "
                        + "WHERE q.supplier_org_id = ? AND r.status <> 'DRAFT'" + rfqDemoFilter + " GROUP BY q.status",
                supplierOrgId
        );
        List<StatusCountPoint> quotationsByStatus = buildOrderedSeries(QUOTATION_STATUS_LABELS, quoteStatusMap);
        long totalQuotations = quoteStatusMap.values().stream().mapToLong(Long::longValue).sum();
        long selectedQuotations = quoteStatusMap.getOrDefault("SELECTED", 0L);
        double winRate = totalQuotations == 0
                ? 0.0
                : Math.round((selectedQuotations * 1000.0) / totalQuotations) / 10.0;

        Object[] poAgg = jdbcTemplate.queryForObject(
                "SELECT COUNT(*), "
                        + "COALESCE(SUM(CASE WHEN po.is_demo_data THEN 1 ELSE 0 END), 0), "
                        + "COALESCE(SUM(CASE WHEN po.status = 'COMPLETED' THEN 1 ELSE 0 END), 0), "
                        + "COALESCE(SUM(CASE WHEN po.status <> 'CANCELLED' THEN po.total_amount ELSE 0 END), 0) "
                        + "FROM purchase_orders po WHERE po.supplier_org_id = ?" + poDemoFilter,
                (rs, rowNum) -> new Object[]{rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getBigDecimal(4)},
                supplierOrgId
        );
        long totalPos = poAgg == null ? 0 : (long) poAgg[0];
        long demoPoCount = poAgg == null ? 0 : (long) poAgg[1];
        long completedPos = poAgg == null ? 0 : (long) poAgg[2];
        BigDecimal totalPoValue = poAgg == null || poAgg[3] == null ? BigDecimal.ZERO : (BigDecimal) poAgg[3];

        List<RecentPoItem> recentPos = jdbcTemplate.query(
                "SELECT po.id, po.po_number, b.name AS buyer_name, po.total_amount, po.status, po.is_demo_data, po.created_at "
                        + "FROM purchase_orders po JOIN organizations b ON b.id = po.buyer_org_id "
                        + "WHERE po.supplier_org_id = ?" + poDemoFilter
                        + " ORDER BY po.created_at DESC LIMIT 5",
                (rs, rowNum) -> new RecentPoItem(
                        rs.getLong("id"),
                        rs.getString("po_number"),
                        rs.getString("buyer_name"),
                        rs.getBigDecimal("total_amount"),
                        PoStatus.valueOf(rs.getString("status")),
                        rs.getBoolean("is_demo_data"),
                        toInstant(rs.getTimestamp("created_at"))
                ),
                supplierOrgId
        );

        return new SupplierDashboardResponse(
                includeDemo,
                demoInvitedCount > 0 || demoPoCount > 0,
                invitedRfqCount,
                openUnquotedRfqCount,
                totalQuotations,
                selectedQuotations,
                winRate,
                totalPos,
                demoPoCount,
                completedPos,
                totalPoValue,
                quotationsByStatus,
                recentPos
        );
    }

    private Map<String, Long> queryStatusCounts(String sql, Long orgId) {
        Map<String, Long> map = new HashMap<>();
        jdbcTemplate.query(sql, rs -> {
            map.put(rs.getString(1), rs.getLong(2));
        }, orgId);
        return map;
    }

    private List<StatusCountPoint> buildOrderedSeries(Map<String, String> labels, Map<String, Long> counts) {
        List<StatusCountPoint> points = new ArrayList<>(labels.size());
        for (Map.Entry<String, String> entry : labels.entrySet()) {
            points.add(new StatusCountPoint(entry.getKey(), entry.getValue(), counts.getOrDefault(entry.getKey(), 0L)));
        }
        return points;
    }

    private java.time.Instant toInstant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }
}
