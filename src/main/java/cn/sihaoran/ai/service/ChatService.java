package cn.sihaoran.ai.service;

import cn.sihaoran.ai.common.BusinessException;
import cn.sihaoran.ai.config.AppProperties;
import cn.sihaoran.ai.dto.chat.ChatRequest;
import cn.sihaoran.ai.entity.Conversation;
import cn.sihaoran.ai.entity.Message;
import cn.sihaoran.ai.entity.MessageRole;
import cn.sihaoran.ai.entity.User;
import cn.sihaoran.ai.llm.LlmChatMessage;
import cn.sihaoran.ai.llm.LlmUsage;
import cn.sihaoran.ai.llm.OpenAiCompatibleClient;
import cn.sihaoran.ai.repository.MessageRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);
    private static final long SSE_TIMEOUT_MS = 180_000L;
    private final ConversationService conversationService;
    private final MessageRepository messageRepository;
    private final MessageWriteService messageWriteService;
    private final OpenAiCompatibleClient llmClient;
    private final AppProperties appProperties;
    private final QuotaService quotaService;
    private final LlmModelService llmModelService;
    private final ExecutorService executor = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "llm-stream");
        t.setDaemon(true);
        return t;
    });

    public ChatService(ConversationService conversationService,
                       MessageRepository messageRepository,
                       MessageWriteService messageWriteService,
                       OpenAiCompatibleClient llmClient,
                       AppProperties appProperties,
                       QuotaService quotaService,
                       LlmModelService llmModelService) {
        this.conversationService = conversationService;
        this.messageRepository = messageRepository;
        this.messageWriteService = messageWriteService;
        this.llmClient = llmClient;
        this.appProperties = appProperties;
        this.quotaService = quotaService;
        this.llmModelService = llmModelService;
    }

    public SseEmitter streamChat(Long userId, ChatRequest request) {
        quotaService.assertHasQuota(userId);
        LlmModelService.ResolvedEndpoint endpoint = llmModelService.requireEndpoint(request.getModel());

        Conversation conversation = conversationService.requireOwned(userId, request.getConversationId());
        String userContent = request.getContent().trim();
        if (!StringUtils.hasText(userContent)) {
            throw new BusinessException("消息内容不能为空");
        }

        Message userMessage = messageWriteService.save(conversation.getId(), MessageRole.USER, userContent);
        messageWriteService.updateTitleIfDefault(conversation, userContent);

        List<LlmChatMessage> history = buildHistory(conversation.getId());

        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        emitter.onTimeout(() -> log.info("SSE timeout, conversationId={}", conversation.getId()));
        emitter.onCompletion(() -> log.debug("SSE completed, conversationId={}", conversation.getId()));
        emitter.onError(ex -> log.info("SSE error, conversationId={}: {}", conversation.getId(), ex.toString()));

        // 必须先 return emitter，再在异步线程里 send；return 前 send 会导致 emitter 提前 complete
        executor.execute(() -> doStream(emitter, userId, conversation.getId(), history, userMessage.getId(), endpoint));
        return emitter;
    }

    private void doStream(SseEmitter emitter,
                          Long userId,
                          Long conversationId,
                          List<LlmChatMessage> history,
                          Long userMessageId,
                          LlmModelService.ResolvedEndpoint endpoint) {
        StringBuilder full = new StringBuilder();
        try {
            // 稍等一拍，确保 MVC 已把 emitter 绑定到响应
            Thread.sleep(20);

            sendEvent(emitter, "meta", Map.of(
                    "conversationId", conversationId,
                    "userMessageId", userMessageId,
                    "model", endpoint.modelId()
            ));

            LlmUsage usage = llmClient.streamChat(endpoint, history, delta -> {
                full.append(delta);
                try {
                    sendEvent(emitter, "delta", Map.of("content", delta));
                } catch (IOException e) {
                    throw new StreamInterruptedException(e);
                } catch (IllegalStateException e) {
                    throw new StreamInterruptedException(e);
                }
            });

            Message assistant = messageWriteService.save(conversationId, MessageRole.ASSISTANT, full.toString());
            User after = quotaService.consumeTokens(userId, usage);

            Map<String, Object> done = new HashMap<>();
            done.put("assistantMessageId", assistant.getId());
            done.put("content", full.toString());
            done.put("model", endpoint.modelId());
            done.put("tokenUsedDelta", usage.totalTokens());
            done.put("tokenQuota", after.getTokenQuota());
            done.put("tokenUsed", after.getTokenUsed());
            done.put("tokenRemaining", after.remainingTokens());
            sendEvent(emitter, "done", done);
            safeComplete(emitter);
        } catch (StreamInterruptedException ex) {
            log.info("SSE client disconnected, conversationId={}", conversationId);
            persistPartialAssistant(conversationId, full.toString());
            safeComplete(emitter);
        } catch (BusinessException ex) {
            persistPartialAssistant(conversationId, full.toString());
            try {
                sendEvent(emitter, "error", Map.of("message", ex.getMessage()));
            } catch (Exception ignored) {
                // ignore
            }
            safeComplete(emitter);
        } catch (Exception ex) {
            log.error("Chat stream error, conversationId={}", conversationId, ex);
            persistPartialAssistant(conversationId, full.toString());
            try {
                sendEvent(emitter, "error", Map.of("message", "生成失败，请稍后重试"));
            } catch (Exception ignored) {
                // ignore
            }
            safeComplete(emitter);
        }
    }

    private void safeComplete(SseEmitter emitter) {
        try {
            emitter.complete();
        } catch (Exception ignored) {
            // ignore
        }
    }

    private void persistPartialAssistant(Long conversationId, String content) {
        if (!StringUtils.hasText(content)) {
            return;
        }
        try {
            messageWriteService.save(conversationId, MessageRole.ASSISTANT, content);
        } catch (Exception e) {
            log.warn("Failed to persist partial assistant message", e);
        }
    }

    private List<LlmChatMessage> buildHistory(Long conversationId) {
        int limit = Math.max(2, appProperties.getLlm().getMaxHistoryMessages());
        List<Message> recent = messageRepository.findTop50ByConversationIdOrderByIdDesc(conversationId);
        Collections.reverse(recent);
        if (recent.size() > limit) {
            recent = recent.subList(recent.size() - limit, recent.size());
        }
        List<LlmChatMessage> result = new ArrayList<>(recent.size());
        for (Message m : recent) {
            result.add(new LlmChatMessage(m.getRole(), m.getContent()));
        }
        return result;
    }

    private void sendEvent(SseEmitter emitter, String event, Object data) throws IOException {
        emitter.send(SseEmitter.event().name(event).data(data));
    }

    private static class StreamInterruptedException extends RuntimeException {
        StreamInterruptedException(Throwable cause) {
            super(cause);
        }
    }
}
