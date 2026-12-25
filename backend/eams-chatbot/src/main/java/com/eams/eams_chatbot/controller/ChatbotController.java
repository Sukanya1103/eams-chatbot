package com.eams.eams_chatbot.controller;

import com.eams.eams_chatbot.dto.request.ChatbotAskRequest;
import com.eams.eams_chatbot.dto.request.ChatbotConfirmActionRequest;
import com.eams.eams_chatbot.dto.response.ChatbotAskResponse;
import com.eams.eams_chatbot.security.UserPrincipal;
import com.eams.eams_chatbot.service.ChatbotService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/chatbot")
@RequiredArgsConstructor
public class ChatbotController {

    private final ChatbotService chatbotService;

    @PostMapping("/ask")
    public ChatbotAskResponse ask(
            @Valid @RequestBody ChatbotAskRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        requireAuth(principal);
        return chatbotService.ask(request, principal);
    }

    @PostMapping("/actions/confirm")
    public ChatbotAskResponse confirmAction(
            @Valid @RequestBody ChatbotConfirmActionRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        requireAuth(principal);
        return chatbotService.confirmAction(request.getConfirmationId(), request.getRemarks(), principal);
    }

    @PostMapping("/actions/cancel")
    public ChatbotAskResponse cancelAction(
            @Valid @RequestBody ChatbotConfirmActionRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        requireAuth(principal);
        return chatbotService.cancelAction(request.getConfirmationId(), principal);
    }

    private void requireAuth(UserPrincipal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
    }
}
