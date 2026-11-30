package cn.sihaoran.ai.service;

import cn.sihaoran.ai.common.BusinessException;
import cn.sihaoran.ai.dto.conversation.ConversationResponse;
import cn.sihaoran.ai.dto.conversation.CreateConversationRequest;
import cn.sihaoran.ai.dto.conversation.RenameConversationRequest;
import cn.sihaoran.ai.dto.message.MessageResponse;
import cn.sihaoran.ai.entity.Conversation;
import cn.sihaoran.ai.entity.Message;
import cn.sihaoran.ai.repository.ConversationRepository;
import cn.sihaoran.ai.repository.MessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
public class ConversationService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;

    public ConversationService(ConversationRepository conversationRepository,
                               MessageRepository messageRepository) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
    }

    @Transactional(readOnly = true)
    public List<ConversationResponse> list(Long userId) {
        return conversationRepository.findByUserIdOrderByUpdatedAtDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ConversationResponse create(Long userId, CreateConversationRequest request) {
        Conversation conversation = new Conversation();
        conversation.setUserId(userId);
        if (request != null && StringUtils.hasText(request.getTitle())) {
            conversation.setTitle(request.getTitle().trim());
        }
        conversationRepository.save(conversation);
        return toResponse(conversation);
    }

    @Transactional
    public ConversationResponse rename(Long userId, Long conversationId, RenameConversationRequest request) {
        Conversation conversation = requireOwned(userId, conversationId);
        conversation.setTitle(request.getTitle().trim());
        return toResponse(conversation);
    }

    @Transactional
    public void delete(Long userId, Long conversationId) {
        Conversation conversation = requireOwned(userId, conversationId);
        messageRepository.deleteByConversationId(conversation.getId());
        conversationRepository.delete(conversation);
    }

    @Transactional(readOnly = true)
    public List<MessageResponse> listMessages(Long userId, Long conversationId) {
        requireOwned(userId, conversationId);
        return messageRepository.findByConversationIdOrderByIdAsc(conversationId).stream()
                .map(m -> new MessageResponse(m.getId(), m.getRole(), m.getContent(), m.getCreatedAt()))
                .toList();
    }

    public Conversation requireOwned(Long userId, Long conversationId) {
        return conversationRepository.findByIdAndUserId(conversationId, userId)
                .orElseThrow(() -> new BusinessException(404, "会话不存在"));
    }

    private ConversationResponse toResponse(Conversation conversation) {
        return new ConversationResponse(
                conversation.getId(),
                conversation.getTitle(),
                conversation.getCreatedAt(),
                conversation.getUpdatedAt()
        );
    }
}
