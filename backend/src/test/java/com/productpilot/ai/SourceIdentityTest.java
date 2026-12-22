package com.productpilot.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.productpilot.clustering.FeatureHasher;
import com.productpilot.config.AppProperties;
import com.productpilot.prd.PrdComposer;
import java.io.IOException;
import java.net.http.HttpClient;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SourceIdentityTest {
    @Test
    void providerFailureReturnsTheHashModelWithItsVector() throws Exception {
        var properties = new AppProperties();
        properties.getOpenai().setApiKey("test");
        var client = mock(HttpClient.class);
        when(client.send(any(), any())).thenThrow(new IOException("offline"));
        var result = new AnalysisService(properties, new ObjectMapper(), client).embed("slow reports");
        assertEquals(FeatureHasher.MODEL, result.model());
        assertArrayEquals(FeatureHasher.hash("slow reports"), result.vector());
    }

    @Test
    void slowReportsDoNotTriggerABulkDownloadSuggestion() {
        var doc = PrdComposer.compose("Reports load too slowly", "My dashboard is slow", "",
                List.of(), null, null, null);
        assertEquals("template", doc.get("solutionOrigin"));
        assertTrue(doc.get("proposedSolution").toString().contains("slow"));
    }
}
