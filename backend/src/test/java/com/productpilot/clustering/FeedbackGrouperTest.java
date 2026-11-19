package com.productpilot.clustering;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

class FeedbackGrouperTest {
    @Test
    void exportRequestsClusterAndStayApartFromSso() {
        String[] texts = {
                "I wish I could export multiple reports.",
                "Downloading every report individually takes too long.",
                "Please add bulk report downloads.",
                "SSO login fails for half our admins with an invalid_grant error."
        };
        float[][] vectors = new float[texts.length][];
        for (int i = 0; i < texts.length; i++) {
            vectors[i] = FeatureHasher.hash(texts[i]);
        }
        double exportPair = FeatureHasher.cosine(vectors[0], vectors[2]);
        double exportSso = FeatureHasher.cosine(vectors[0], vectors[3]);
        assertTrue(exportPair > exportSso, "export requests should be closer to each other than to SSO");
        assertTrue(exportPair >= ClusteringService.CLUSTER_THRESHOLD, "export similarity was " + exportPair);

        boolean exportTogether = false;
        boolean ssoJoined = false;
        for (Set<Integer> cluster : FeedbackGrouper.cluster(vectors, ClusteringService.CLUSTER_THRESHOLD)) {
            if (cluster.contains(0) && cluster.contains(1) && cluster.contains(2)) {
                exportTogether = true;
            }
            if (cluster.contains(3) && (cluster.contains(0) || cluster.contains(1) || cluster.contains(2))) {
                ssoJoined = true;
            }
        }
        assertTrue(exportTogether, "the three export requests should be suggested together");
        assertTrue(!ssoJoined, "SSO should not be grouped with export just because both are feedback");
    }
}
