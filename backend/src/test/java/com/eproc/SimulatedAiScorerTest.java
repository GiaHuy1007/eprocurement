package com.eproc;

import com.eproc.quotation.AiEvaluationResponse;
import com.eproc.quotation.AiQuotationScore;
import com.eproc.quotation.SimulatedAiScorer;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SimulatedAiScorerTest {

    private final SimulatedAiScorer scorer = new SimulatedAiScorer();

    @Test
    void ranksThreeSuppliersDeterministicallyWithSimulatedMetadata() {
        List<SimulatedAiScorer.ScorerInput> inputs = List.of(
                new SimulatedAiScorer.ScorerInput(
                        11L, 101L, "Bao Bì Minh Phát",
                        BigDecimal.valueOf(18500), BigDecimal.valueOf(9250000),
                        5, "Công nợ 30 ngày", 4.8, 12
                ),
                new SimulatedAiScorer.ScorerInput(
                        12L, 102L, "Carton Đại Nam",
                        BigDecimal.valueOf(17900), BigDecimal.valueOf(8950000),
                        9, "Tạm ứng 50%", 4.2, 5
                ),
                new SimulatedAiScorer.ScorerInput(
                        13L, 103L, "Bao Bì Tân Tiến",
                        BigDecimal.valueOf(19200), BigDecimal.valueOf(9600000),
                        6, "Công nợ 15 ngày", 4.5, 8
                )
        );

        AiEvaluationResponse result = scorer.evaluate(1L, BigDecimal.valueOf(10000000), inputs);

        assertThat(result.simulated()).isTrue();
        assertThat(result.disclaimer()).isEqualTo("AI Mô phỏng — Quyết định cuối do người có thẩm quyền");
        assertThat(result.weights().price()).isEqualTo(40);
        assertThat(result.weights().delivery()).isEqualTo(25);
        assertThat(result.weights().payment()).isEqualTo(15);
        assertThat(result.weights().reputation()).isEqualTo(20);
        assertThat(result.scores()).hasSize(3);

        AiQuotationScore top = result.scores().get(0);
        assertThat(top.rank()).isEqualTo(1);
        assertThat(top.recommended()).isTrue();
        assertThat(top.quotationId()).isEqualTo(11L);
        assertThat(result.recommendedQuotationId()).isEqualTo(11L);
        assertThat(top.badgeText()).isEqualTo("Gợi ý cân bằng tốt nhất");
        assertThat(top.pros()).isNotEmpty();
        assertThat(result.scores().get(1).recommended()).isFalse();
        assertThat(result.scores().get(1).rank()).isEqualTo(2);
        assertThat(result.scores().get(2).rank()).isEqualTo(3);
        assertThat(top.totalScore()).isGreaterThanOrEqualTo(result.scores().get(1).totalScore());
        assertThat(result.summary()).contains("Bao Bì Minh Phát");
    }

    @Test
    void penalizesBudgetOverrunAndFlagsCon() {
        List<SimulatedAiScorer.ScorerInput> inputs = List.of(
                new SimulatedAiScorer.ScorerInput(
                        21L, 201L, "Over Budget Sup",
                        BigDecimal.valueOf(24000), BigDecimal.valueOf(12000000),
                        5, "Công nợ 30 ngày", null, 0
                )
        );

        AiEvaluationResponse result = scorer.evaluate(2L, BigDecimal.valueOf(10000000), inputs);
        AiQuotationScore score = result.scores().get(0);

        assertThat(score.priceScore()).isEqualTo(90); // 100 - 10 penalty for exceeding target budget
        assertThat(score.reputationScore()).isEqualTo(65); // neutral rating when unreviewed
        assertThat(score.cons()).anyMatch(c -> c.contains("Vượt ngân sách"));
        assertThat(score.cons()).anyMatch(c -> c.contains("Chưa có lịch sử đánh giá"));
    }

    @Test
    void handlesEmptyAndSingleQuotationInputsSafely() {
        AiEvaluationResponse empty = scorer.evaluate(3L, BigDecimal.valueOf(10000000), List.of());
        assertThat(empty.simulated()).isTrue();
        assertThat(empty.disclaimer()).isEqualTo("AI Mô phỏng — Quyết định cuối do người có thẩm quyền");
        assertThat(empty.recommendedQuotationId()).isNull();
        assertThat(empty.scores()).isEmpty();

        AiEvaluationResponse single = scorer.evaluate(4L, null, List.of(
                new SimulatedAiScorer.ScorerInput(
                        31L, 301L, "Solo Sup",
                        BigDecimal.valueOf(33333), BigDecimal.valueOf(9999900),
                        3, "Thanh toán khi giao hàng (COD)", 5.0, 2
                )
        ));
        assertThat(single.scores()).hasSize(1);
        assertThat(single.scores().get(0).priceScore()).isEqualTo(100);
        assertThat(single.scores().get(0).deliveryScore()).isEqualTo(100);
        assertThat(single.scores().get(0).paymentScore()).isEqualTo(65);
        assertThat(single.scores().get(0).reputationScore()).isEqualTo(100);
        assertThat(single.recommendedQuotationId()).isEqualTo(31L);
    }
}
