package com.productpilot.prd;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.productpilot.persistence.Entities.GeneratedTicket;

import java.util.List;

/**
 * Builds the Jira Cloud "create issue" payload for an approved ticket.
 *
 * <p>Jira's v3 REST API takes descriptions in Atlassian Document Format (ADF), a small JSON tree of headings and
 * paragraphs, rather than Markdown. Each non-blank line of a ticket section becomes its own paragraph so lists and
 * acceptance criteria stay readable on the board.
 */
final class JiraIssueFormatter {
    static final int SUMMARY_LIMIT = 255;

    private JiraIssueFormatter() {}

    static ObjectNode createIssuePayload(ObjectMapper mapper, GeneratedTicket ticket, String projectKey, String issueType,
                                         List<String> labels, String approvedBy) {
        ObjectNode root = mapper.createObjectNode();
        ObjectNode fields = root.putObject("fields");
        fields.putObject("project").put("key", projectKey);
        fields.putObject("issuetype").put("name", issueType);
        fields.put("summary", summary(ticket.title));
        ArrayNode labelNodes = fields.putArray("labels");
        labels.forEach(labelNodes::add);
        fields.set("description", description(mapper, ticket, approvedBy));
        return root;
    }

    static String summary(String title) {
        String clean = title == null ? "" : title.replaceAll("[\\r\\n]+", " ").trim();
        if (clean.isEmpty()) {
            clean = "ProductPilot ticket";
        }
        return clean.length() <= SUMMARY_LIMIT ? clean : clean.substring(0, SUMMARY_LIMIT - 1) + "…";
    }

    static ObjectNode description(ObjectMapper mapper, GeneratedTicket ticket, String approvedBy) {
        ObjectNode doc = mapper.createObjectNode();
        doc.put("type", "doc");
        doc.put("version", 1);
        ArrayNode content = doc.putArray("content");
        paragraphs(mapper, content, ticket.description);
        section(mapper, content, "Requirements", ticket.requirements);
        section(mapper, content, "Acceptance criteria", ticket.acceptanceCriteria);
        section(mapper, content, "Dependencies", ticket.dependencies);
        section(mapper, content, "Test cases", ticket.testCases);
        paragraph(mapper, content, "Created by ProductPilot after approval by " + approvedBy + ".");
        return doc;
    }

    private static void section(ObjectMapper mapper, ArrayNode content, String title, String body) {
        if (body == null || body.isBlank()) {
            return;
        }
        ObjectNode heading = content.addObject();
        heading.put("type", "heading");
        heading.putObject("attrs").put("level", 3);
        heading.putArray("content").addObject().put("type", "text").put("text", title);
        paragraphs(mapper, content, body);
    }

    private static void paragraphs(ObjectMapper mapper, ArrayNode content, String body) {
        if (body == null) {
            return;
        }
        for (String line : body.split("\\r?\\n")) {
            if (!line.isBlank()) {
                paragraph(mapper, content, line.strip());
            }
        }
    }

    private static void paragraph(ObjectMapper mapper, ArrayNode content, String text) {
        ObjectNode paragraph = content.addObject();
        paragraph.put("type", "paragraph");
        // ADF rejects empty text nodes, so callers only pass non-blank text.
        paragraph.putArray("content").addObject().put("type", "text").put("text", text);
    }
}
