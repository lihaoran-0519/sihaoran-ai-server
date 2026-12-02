package cn.sihaoran.ai.service;

import cn.sihaoran.ai.common.BusinessException;
import cn.sihaoran.ai.dto.admin.AdminUserResponse;
import cn.sihaoran.ai.dto.admin.UpdateQuotaRequest;
import cn.sihaoran.ai.dto.admin.UpdateStatusRequest;
import cn.sihaoran.ai.entity.User;
import cn.sihaoran.ai.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AdminService {

    private final UserRepository userRepository;

    public AdminService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<AdminUserResponse> listUsers() {
        return userRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
                .map(AdminUserResponse::from)
                .toList();
    }

    @Transactional
    public AdminUserResponse updateQuota(Long userId, UpdateQuotaRequest request) {
        User user = requireUser(userId);
        long quota = request.getTokenQuota();
        long used = user.getTokenUsed() == null ? 0L : user.getTokenUsed();
        if (quota < used) {
            throw new BusinessException("总额度不能小于已用额度 (" + used + ")");
        }
        user.setTokenQuota(quota);
        return AdminUserResponse.from(userRepository.save(user));
    }

    @Transactional
    public AdminUserResponse updateStatus(Long userId, Long operatorId, UpdateStatusRequest request) {
        if (userId.equals(operatorId) && request.getStatus() != null && request.getStatus() == 0) {
            throw new BusinessException("不能禁用自己的账号");
        }
        User user = requireUser(userId);
        user.setStatus(request.getStatus());
        return AdminUserResponse.from(userRepository.save(user));
    }

    private User requireUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(404, "用户不存在"));
    }
}
