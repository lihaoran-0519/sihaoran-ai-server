package cn.sihaoran.ai.controller;

import cn.sihaoran.ai.dto.chat.ChatRequest;
import cn.sihaoran.ai.security.SecurityUtils;
import cn.sihaoran.ai.service.ChatService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    /**
     * SSE 事件：
     * - meta: { conversationId, userMessageId, model }
     * - delta: { content }
     * - done:  { assistantMessageId, content, ... }
     * - error: { message }
     */
    @PostMapping(value = "/completions", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter completions(@Valid @RequestBody ChatRequest request,
                                  HttpServletResponse response) {
        // 直接返回 SseEmitter；不要在 return 前 send，也不要用 ResponseEntity 包一层
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-cache, no-transform");
        response.setHeader("X-Accel-Buffering", "no");
        response.setHeader(HttpHeaders.CONNECTION, "keep-alive");
        return chatService.streamChat(SecurityUtils.currentUserId(), request);
    }
}
