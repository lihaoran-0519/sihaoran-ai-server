package cn.sihaoran.ai.service;

import cn.sihaoran.ai.entity.Conversation;
import cn.sihaoran.ai.entity.Message;
import cn.sihaoran.ai.repository.ConversationRepository;
import cn.sihaoran.ai.repository.MessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MessageWriteService {

    private final MessageRepository messageRepository;
    private final ConversationRepository conversationRepository;

    public MessageWriteService(MessageRepository messageRepository,
                               ConversationRepository conversationRepository) {
        this.messageRepository = messageRepository;
        this.conversationRepository = conversationRepository;
    }

    @Transactional
    public Message save(Long conversationId, String role, String content) {
        Message message = new Message();
        message.setConversationId(conversationId);
        message.setRole(role);
        message.setContent(content);
        Message saved = messageRepository.save(message);
        conversationRepository.findById(conversationId).ifPresent(c -> {
            c.touch();
            conversationRepository.save(c);
        });
        return saved;
    }

    @Transactional
    public void updateTitleIfDefault(Conversation conversation, String firstUserContent) {
        if (!"新对话".equals(conversation.getTitle())) {
            return;
        }
        String title = firstUserContent.length() > 30
                ? firstUserContent.substring(0, 30) + "…"
                : firstUserContent;
        conversation.setTitle(title);
        conversation.touch();
        conversationRepository.save(conversation);
    }
}
