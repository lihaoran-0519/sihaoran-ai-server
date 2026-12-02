package cn.sihaoran.ai.service;

import cn.sihaoran.ai.common.BusinessException;
import cn.sihaoran.ai.entity.User;
import cn.sihaoran.ai.llm.LlmUsage;
import cn.sihaoran.ai.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QuotaService {

    public static final int QUOTA_EXCEEDED_CODE = 429;

    private final UserRepository userRepository;

    public QuotaService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public void assertHasQuota(Long userId) {
        User user = requireUser(userId);
        if (!user.hasQuotaRemaining()) {
            throw new BusinessException(QUOTA_EXCEEDED_CODE, "额度已用尽，请联系管理员");
        }
    }

    @Transactional
    public User consumeTokens(Long userId, LlmUsage usage) {
        long delta = usage == null ? 0L : usage.totalTokens();
        if (delta > 0) {
            userRepository.addTokenUsed(userId, delta);
        }
        return requireUser(userId);
    }

    private User requireUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(404, "用户不存在"));
    }
}
