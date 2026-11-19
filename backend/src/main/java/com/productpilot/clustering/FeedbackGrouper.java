package com.productpilot.clustering;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Single-link clustering. Callers decide whether a cluster is only a suggestion.
 * This class never merges records.
 */
public final class FeedbackGrouper {
    private FeedbackGrouper() {}

    public static List<Set<Integer>> cluster(float[][] vectors, double threshold) {
        int n = vectors.length;
        int[] parent = new int[n];
        for (int i = 0; i < n; i++) {
            parent[i] = i;
        }
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                if (FeatureHasher.cosine(vectors[i], vectors[j]) >= threshold) {
                    union(parent, i, j);
                }
            }
        }
        List<Set<Integer>> groups = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (parent[i] == i) {
                Set<Integer> group = new HashSet<>();
                for (int j = 0; j < n; j++) {
                    if (find(parent, j) == i) {
                        group.add(j);
                    }
                }
                if (group.size() >= 2) {
                    groups.add(group);
                }
            }
        }
        return groups;
    }

    private static int find(int[] parent, int index) {
        int root = index;
        while (parent[root] != root) {
            root = parent[root];
        }
        int cursor = index;
        while (parent[cursor] != root) {
            int next = parent[cursor];
            parent[cursor] = root;
            cursor = next;
        }
        return root;
    }

    private static void union(int[] parent, int left, int right) {
        int a = find(parent, left);
        int b = find(parent, right);
        if (a != b) {
            parent[b] = a;
        }
    }
}
