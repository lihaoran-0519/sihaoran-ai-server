package cn.sihaoran.ai.dto.auth;

import cn.sihaoran.ai.entity.User;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresInSeconds,
        UserProfile user
) {
    public record UserProfile(
            Long id,
            String username,
            String email,
            String role,
            Long tokenQuota,
            Long tokenUsed,
            Long tokenRemaining
    ) {
        public static UserProfile from(User user) {
            long quota = user.getTokenQuota() == null ? 0L : user.getTokenQuota();
            long used = user.getTokenUsed() == null ? 0L : user.getTokenUsed();
            return new UserProfile(
                    user.getId(),
                    user.getUsername(),
                    user.getEmail(),
                    user.getRole(),
                    quota,
                    used,
                    Math.max(0L, quota - used)
            );
        }
    }
}
