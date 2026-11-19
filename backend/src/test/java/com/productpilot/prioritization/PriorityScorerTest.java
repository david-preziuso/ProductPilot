package com.productpilot.prioritization;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PriorityScorerTest {
    @Test
    void missingFactorsAreExcludedAndScoreIsRenormalized() {
        PriorityScorer.Result result = PriorityScorer.score(
                new PriorityScorer.Inputs(4, 5, 3, null, null, 3),
                PriorityScorer.Weights.defaults());
        assertEquals(54.0, result.score());
        assertTrue(result.missing().stream().anyMatch(item -> item.contains("Strategic alignment")));
        assertTrue(result.missing().stream().anyMatch(item -> item.contains("Business impact")));
        assertTrue(result.factors().stream().filter(factor -> factor.key().equals("impact")).noneMatch(PriorityScorer.Factor::available));
    }

    @Test
    void fullEvidenceCanScoreOneHundred() {
        PriorityScorer.Result result = PriorityScorer.score(
                new PriorityScorer.Inputs(8, 10, 5, 5, 5, 1),
                PriorityScorer.Weights.defaults());
        assertEquals(100.0, result.score());
        assertTrue(result.missing().isEmpty());
    }
}
