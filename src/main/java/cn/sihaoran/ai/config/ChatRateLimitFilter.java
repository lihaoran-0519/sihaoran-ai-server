package cn.sihaoran.ai.config;

import cn.sihaoran.ai.common.ApiResponse;
import cn.sihaoran.ai.security.UserPrincipal;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 简易内存限流：每用户每分钟最多 N 次聊天请求。
 * 单机 MVP 够用；多实例以后可换 Redis。
 */
@Component
public class ChatRateLimitFilter extends OncePerRequestFilter {

    private static final int LIMIT_PER_MINUTE = 20;

    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<Long, Window> windows = new ConcurrentHashMap<>();

    public ChatRateLimitFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equalsIgnoreCase(request.getMethod())
                || !request.getRequestURI().endsWith("/chat/completions");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            filterChain.doFilter(request, response);
            return;
        }

        long minute = System.currentTimeMillis() / 60_000L;
        Window window = windows.compute(principal.getId(), (id, existing) -> {
            if (existing == null || existing.minute != minute) {
                return new Window(minute, new AtomicInteger(0));
            }
            return existing;
        });

        if (window.count.incrementAndGet() > LIMIT_PER_MINUTE) {
            response.setStatus(429);
            response.setCharacterEncoding("UTF-8");
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getWriter(),
                    ApiResponse.fail(429, "请求过于频繁，请稍后再试"));
            return;
        }

        filterChain.doFilter(request, response);
    }

    private record Window(long minute, AtomicInteger count) {
    }
}
