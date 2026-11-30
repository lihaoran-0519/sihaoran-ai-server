package cn.sihaoran.ai.dto.message;

import java.time.Instant;

public record MessageResponse(
        Long id,
        String role,
        String content,
        Instant createdAt
) {
}
