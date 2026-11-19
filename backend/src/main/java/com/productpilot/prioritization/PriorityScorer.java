package com.productpilot.prioritization;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic priority score. Missing inputs are excluded and reported.
 * They are never treated as zero and never invented.
 */
public final class PriorityScorer {
    private PriorityScorer() {}

    public record Weights(int customers, int frequency, int urgency, int alignment, int impact, int effort) {
        public static Weights defaults() {
            return new Weights(25, 20, 20, 15, 10, 10);
        }

        public void validate() {
            if (customers < 0 || frequency < 0 || urgency < 0 || alignment < 0 || impact < 0 || effort < 0) {
                throw new IllegalArgumentException("Weights must be zero or positive.");
            }
            if (customers + frequency + urgency + alignment + impact + effort <= 0) {
                throw new IllegalArgumentException("At least one weight must be positive.");
            }
        }
    }

    public record Inputs(
            int distinctCustomers,
            int feedbackCount,
            Integer urgency,
            Integer strategicAlignment,
            Integer businessImpact,
            Integer effort
    ) {}

    public record Factor(
            String key,
            String label,
            String rawDisplay,
            Double normalized,
            int configuredWeight,
            Double effectiveWeight,
            Double contribution,
            boolean available,
            String note
    ) {}

    public record Result(double score, List<Factor> factors, List<String> missing) {}

    public static Result score(Inputs inputs, Weights weights) {
        weights.validate();
        List<Factor> draft = new ArrayList<>();
        draft.add(available("customers", "Distinct customers",
                inputs.distinctCustomers() + " customers",
                clamp(inputs.distinctCustomers() / 8.0 * 100.0),
                weights.customers(),
                "8 or more distinct customers scores 100."));
        draft.add(available("frequency", "Feedback frequency",
                inputs.feedbackCount() + " submissions",
                clamp(inputs.feedbackCount() / 10.0 * 100.0),
                weights.frequency(),
                "10 or more linked submissions scores 100."));
        draft.add(scale("urgency", "Urgency", inputs.urgency(), weights.urgency(),
                "Urgency was not set, so this factor is excluded."));
        draft.add(scale("alignment", "Strategic alignment", inputs.strategicAlignment(), weights.alignment(),
                "No strategic objective was recorded. This factor is excluded."));
        draft.add(scale("impact", "Business impact", inputs.businessImpact(), weights.impact(),
                "No evidenced business impact was recorded. This factor is excluded."));
        if (inputs.effort() == null) {
            draft.add(new Factor("effort", "Implementation effort", "Not estimated", null, weights.effort(),
                    null, null, false, "No engineering estimate was recorded. This factor is excluded."));
        } else {
            draft.add(available("effort", "Implementation effort",
                    "Effort " + inputs.effort() + " of 5",
                    clamp((6 - inputs.effort()) / 5.0 * 100.0),
                    weights.effort(),
                    "Effort 1 scores 100 and effort 5 scores 20. A missing estimate is excluded."));
        }

        int availableWeight = draft.stream().filter(Factor::available).mapToInt(Factor::configuredWeight).sum();
        List<Factor> factors = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        double score = 0;
        for (Factor factor : draft) {
            if (!factor.available()) {
                missing.add(factor.label() + ": " + factor.note());
                factors.add(factor);
                continue;
            }
            double effective = availableWeight == 0 ? 0 : (factor.configuredWeight() * 100.0) / availableWeight;
            double contribution = factor.normalized() * effective / 100.0;
            score += contribution;
            factors.add(new Factor(factor.key(), factor.label(), factor.rawDisplay(), round2(factor.normalized()),
                    factor.configuredWeight(), round2(effective), round2(contribution), true, factor.note()));
        }
        return new Result(round2(score), factors, missing);
    }

    private static Factor scale(String key, String label, Integer value, int weight, String missingNote) {
        if (value == null) {
            return new Factor(key, label, "Not set", null, weight, null, null, false, missingNote);
        }
        int bounded = Math.max(1, Math.min(5, value));
        return available(key, label, bounded + " / 5", clamp(bounded / 5.0 * 100.0), weight, "Normalized from a 1–5 score.");
    }

    private static Factor available(String key, String label, String raw, double normalized, int weight, String note) {
        return new Factor(key, label, raw, normalized, weight, null, null, true, note);
    }

    private static double clamp(double value) {
        return Math.max(0, Math.min(100, value));
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
