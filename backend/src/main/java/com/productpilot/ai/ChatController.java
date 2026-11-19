package com.productpilot.ai;

import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
public class ChatController {
    private final ChatService chat;

    public ChatController(ChatService chat) {
        this.chat = chat;
    }

    @PostMapping("/api/workspaces/{workspaceId}/ai/chat")
    public ChatService.Answer ask(@PathVariable UUID workspaceId, @RequestBody Question question) {
        return chat.ask(workspaceId, question.question());
    }

    public record Question(@NotBlank String question) {}
}
