package com.eproc.quotation;

public record AiCriteriaWeights(
        int price,
        int delivery,
        int payment,
        int reputation
) {
    public static final AiCriteriaWeights STANDARD = new AiCriteriaWeights(40, 25, 15, 20);
}
