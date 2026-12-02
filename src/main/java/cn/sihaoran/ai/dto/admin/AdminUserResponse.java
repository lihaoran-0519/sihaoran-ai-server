package cn.sihaoran.ai.dto.admin;

import cn.sihaoran.ai.entity.User;

import java.time.Instant;

public record AdminUserResponse(
        Long id,
        String username,
        String email,
        String role,
        Integer status,
        Long tokenQuota,
        Long tokenUsed,
        Long tokenRemaining,
        Instant createdAt
) {
    public static AdminUserResponse from(User user) {
        long quota = user.getTokenQuota() == null ? 0L : user.getTokenQuota();
        long used = user.getTokenUsed() == null ? 0L : user.getTokenUsed();
        return new AdminUserResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getRole(),
                user.getStatus(),
                quota,
                used,
                Math.max(0L, quota - used),
                user.getCreatedAt()
        );
    }
}
