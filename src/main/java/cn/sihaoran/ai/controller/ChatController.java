package cn.sihaoran.ai.controller;

import cn.sihaoran.ai.dto.chat.ChatRequest;
import cn.sihaoran.ai.security.SecurityUtils;
import cn.sihaoran.ai.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
    public ResponseEntity<SseEmitter> completions(@Valid @RequestBody ChatRequest request) {
        SseEmitter emitter = chatService.streamChat(SecurityUtils.currentUserId(), request);
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-cache, no-transform")
                .header("X-Accel-Buffering", "no")
                .contentType(MediaType.TEXT_EVENT_STREAM)
                .body(emitter);
    }
}
