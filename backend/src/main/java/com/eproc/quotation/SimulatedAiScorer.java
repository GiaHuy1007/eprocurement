package com.eproc.quotation;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Component
public class SimulatedAiScorer {

    public static final String DISCLAIMER = "AI Mô phỏng — Quyết định cuối do người có thẩm quyền";
    public static final String METHODOLOGY =
            "Chấm điểm trọng số quy tắc (Giá 40%, Thời gian giao 25%, Điều khoản thanh toán 15%, Uy tín lịch sử 20%)";

    public record ScorerInput(
            Long quotationId,
            Long supplierOrgId,
            String supplierName,
            BigDecimal unitPrice,
            BigDecimal totalPrice,
            int deliveryDays,
            String paymentTerms,
            Double averageRating,
            int reviewCount
    ) {
    }

    private record ScoredDraft(
            ScorerInput input,
            int totalScore,
            int priceScore,
            int deliveryScore,
            int paymentScore,
            int reputationScore,
            List<String> pros,
            List<String> cons
    ) {
    }

    public AiEvaluationResponse evaluate(Long rfqId, BigDecimal targetBudget, List<ScorerInput> inputs) {
        if (inputs == null || inputs.isEmpty()) {
            return new AiEvaluationResponse(
                    rfqId,
                    true,
                    DISCLAIMER,
                    METHODOLOGY,
                    AiCriteriaWeights.STANDARD,
                    null,
                    null,
                    "Chưa có báo giá nào để phân tích.",
                    List.of()
            );
        }

        BigDecimal minTotal = inputs.stream()
                .map(ScorerInput::totalPrice)
                .min(BigDecimal::compareTo)
                .orElseThrow();
        int minDays = inputs.stream()
                .mapToInt(ScorerInput::deliveryDays)
                .min()
                .orElseThrow();

        List<ScoredDraft> drafts = new ArrayList<>();
        for (ScorerInput item : inputs) {
            int priceScore = computePriceScore(item.totalPrice(), minTotal, targetBudget);
            int deliveryScore = computeDeliveryScore(item.deliveryDays(), minDays);
            int paymentScore = computePaymentScore(item.paymentTerms());
            int reputationScore = computeReputationScore(item.averageRating());
            int totalScore = (int) Math.round(
                    priceScore * 0.40
                            + deliveryScore * 0.25
                            + paymentScore * 0.15
                            + reputationScore * 0.20
            );

            List<String> pros = buildPros(item, minTotal, minDays, targetBudget, paymentScore);
            List<String> cons = buildCons(item, minTotal, minDays, targetBudget, paymentScore);
            drafts.add(new ScoredDraft(item, totalScore, priceScore, deliveryScore, paymentScore, reputationScore, pros, cons));
        }

        drafts.sort(Comparator
                .comparingInt(ScoredDraft::totalScore).reversed()
                .thenComparing(d -> d.input().totalPrice())
                .thenComparingInt(d -> d.input().deliveryDays())
                .thenComparingLong(d -> d.input().quotationId()));

        List<AiQuotationScore> scores = new ArrayList<>(drafts.size());
        for (int i = 0; i < drafts.size(); i++) {
            ScoredDraft d = drafts.get(i);
            int rank = i + 1;
            boolean recommended = rank == 1;
            String badge = recommended
                    ? "Gợi ý cân bằng tốt nhất"
                    : (!d.cons().isEmpty() ? d.cons().get(0) : "Phương án dự phòng");
            scores.add(new AiQuotationScore(
                    d.input().quotationId(),
                    d.input().supplierOrgId(),
                    d.input().supplierName(),
                    rank,
                    d.totalScore(),
                    d.priceScore(),
                    d.deliveryScore(),
                    d.paymentScore(),
                    d.reputationScore(),
                    recommended,
                    badge,
                    List.copyOf(d.pros()),
                    List.copyOf(d.cons())
            ));
        }

        ScoredDraft best = drafts.get(0);
        String summary = buildSummary(best, minTotal, drafts.size());

        return new AiEvaluationResponse(
                rfqId,
                true,
                DISCLAIMER,
                METHODOLOGY,
                AiCriteriaWeights.STANDARD,
                best.input().quotationId(),
                best.input().supplierName(),
                summary,
                List.copyOf(scores)
        );
    }

    private int computePriceScore(BigDecimal totalPrice, BigDecimal minTotal, BigDecimal targetBudget) {
        BigDecimal ratio = minTotal.divide(totalPrice, 6, RoundingMode.HALF_UP);
        int score = ratio.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).intValue();
        score = clampScore(score);
        if (targetBudget != null && totalPrice.compareTo(targetBudget) > 0) {
            score = Math.max(0, score - 10);
        }
        return score;
    }

    private int computeDeliveryScore(int deliveryDays, int minDays) {
        return clampScore((int) Math.round((double) minDays / deliveryDays * 100.0));
    }

    // shortcut: keyword heuristic on paymentTerms text, upgrade to structured payment_term_days field in V2
    private int computePaymentScore(String paymentTerms) {
        String normalized = paymentTerms == null ? "" : paymentTerms.trim().toLowerCase(Locale.ROOT);
        if (normalized.contains("60 ngày") || normalized.contains("net 60")
                || normalized.contains("45 ngày") || normalized.contains("net 45")) {
            return 100;
        }
        if (normalized.contains("30 ngày") || normalized.contains("net 30") || normalized.contains("công nợ 30")) {
            return 90;
        }
        if (normalized.contains("15 ngày") || normalized.contains("net 15") || normalized.contains("công nợ 15")) {
            return 75;
        }
        if (normalized.contains("7 ngày") || normalized.contains("net 7")
                || normalized.contains("cod") || normalized.contains("khi giao") || normalized.contains("sau khi giao")) {
            return 65;
        }
        if (normalized.contains("cọc") || normalized.contains("tạm ứng") || normalized.contains("trả trước")) {
            return 45;
        }
        return 60;
    }

    private int computeReputationScore(Double averageRating) {
        if (averageRating == null) {
            return 65;
        }
        return clampScore((int) Math.round((averageRating / 5.0) * 100.0));
    }

    private List<String> buildPros(ScorerInput item, BigDecimal minTotal, int minDays,
                                   BigDecimal targetBudget, int paymentScore) {
        List<String> pros = new ArrayList<>();
        if (item.totalPrice().compareTo(minTotal) == 0) {
            pros.add("Tổng giá thấp nhất");
        } else if (item.totalPrice().compareTo(minTotal.multiply(BigDecimal.valueOf(1.05))) <= 0) {
            pros.add("Giá cạnh tranh (chênh lệch ≤ 5%)");
        }
        if (targetBudget != null && item.totalPrice().compareTo(targetBudget) <= 0) {
            pros.add("Nằm trong ngân sách mục tiêu");
        }
        if (item.deliveryDays() == minDays) {
            pros.add("Giao hàng nhanh nhất (" + item.deliveryDays() + " ngày)");
        }
        if (paymentScore >= 90) {
            pros.add("Điều khoản thanh toán thuận lợi (" + item.paymentTerms() + ")");
        }
        if (item.averageRating() != null && item.averageRating() >= 4.5) {
            pros.add(String.format(Locale.US, "Uy tín lịch sử cao (%.1f/5)", item.averageRating()));
        }
        if (pros.isEmpty()) {
            pros.add("Đáp ứng đầy đủ thông tin chào giá");
        }
        return pros;
    }

    private List<String> buildCons(ScorerInput item, BigDecimal minTotal, int minDays,
                                   BigDecimal targetBudget, int paymentScore) {
        List<String> cons = new ArrayList<>();
        BigDecimal priceDiff = item.totalPrice().subtract(minTotal);
        if (priceDiff.compareTo(BigDecimal.ZERO) > 0) {
            cons.add("Cao hơn giá thấp nhất " + formatVnd(priceDiff));
        }
        if (targetBudget != null && item.totalPrice().compareTo(targetBudget) > 0) {
            cons.add("Vượt ngân sách " + formatVnd(item.totalPrice().subtract(targetBudget)));
        }
        int dayDiff = item.deliveryDays() - minDays;
        if (dayDiff > 0) {
            cons.add("Giao chậm hơn " + dayDiff + " ngày");
        }
        if (paymentScore <= 45) {
            cons.add("Yêu cầu đặt cọc/tạm ứng");
        }
        if (item.averageRating() == null) {
            cons.add("Chưa có lịch sử đánh giá");
        } else if (item.averageRating() < 4.0) {
            cons.add(String.format(Locale.US, "Điểm đánh giá lịch sử thấp (%.1f/5)", item.averageRating()));
        }
        return cons;
    }

    private String buildSummary(ScoredDraft best, BigDecimal minTotal, int totalCount) {
        ScorerInput item = best.input();
        String ratingPart = item.averageRating() == null
                ? "chưa có đánh giá lịch sử"
                : String.format(Locale.US, "uy tín %.1f/5", item.averageRating());
        BigDecimal diff = item.totalPrice().subtract(minTotal);
        String priceNote = diff.compareTo(BigDecimal.ZERO) == 0
                ? "mức giá thấp nhất"
                : "chênh lệch +" + formatVnd(diff) + " so với giá thấp nhất";
        return String.format(
                "%s đạt điểm tổng %d/100 (cao nhất trong %d báo giá) nhờ giao hàng %d ngày, thanh toán \"%s\", %s và %s.",
                item.supplierName(), best.totalScore(), totalCount,
                item.deliveryDays(), item.paymentTerms(), ratingPart, priceNote
        );
    }

    private int clampScore(int value) {
        return Math.max(0, Math.min(100, value));
    }

    private String formatVnd(BigDecimal amount) {
        NumberFormat fmt = NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN"));
        return fmt.format(amount.setScale(0, RoundingMode.HALF_UP)) + " đ";
    }
}
