package cn.sihaoran.ai.controller;

import cn.sihaoran.ai.common.ApiResponse;
import cn.sihaoran.ai.dto.conversation.ConversationResponse;
import cn.sihaoran.ai.dto.conversation.CreateConversationRequest;
import cn.sihaoran.ai.dto.conversation.RenameConversationRequest;
import cn.sihaoran.ai.dto.message.MessageResponse;
import cn.sihaoran.ai.security.SecurityUtils;
import cn.sihaoran.ai.service.ConversationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/conversations")
public class ConversationController {

    private final ConversationService conversationService;

    public ConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @GetMapping
    public ApiResponse<List<ConversationResponse>> list() {
        return ApiResponse.ok(conversationService.list(SecurityUtils.currentUserId()));
    }

    @PostMapping
    public ApiResponse<ConversationResponse> create(@Valid @RequestBody(required = false) CreateConversationRequest request) {
        return ApiResponse.ok(conversationService.create(SecurityUtils.currentUserId(),
                request == null ? new CreateConversationRequest() : request));
    }

    @PutMapping("/{id}")
    public ApiResponse<ConversationResponse> rename(@PathVariable Long id,
                                                    @Valid @RequestBody RenameConversationRequest request) {
        return ApiResponse.ok(conversationService.rename(SecurityUtils.currentUserId(), id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        conversationService.delete(SecurityUtils.currentUserId(), id);
        return ApiResponse.ok();
    }

    @GetMapping("/{id}/messages")
    public ApiResponse<List<MessageResponse>> messages(@PathVariable Long id) {
        return ApiResponse.ok(conversationService.listMessages(SecurityUtils.currentUserId(), id));
    }
}
