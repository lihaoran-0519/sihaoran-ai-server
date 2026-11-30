package cn.sihaoran.ai.dto.auth;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresInSeconds,
        UserProfile user
) {
    public record UserProfile(Long id, String username, String email) {
    }
}
