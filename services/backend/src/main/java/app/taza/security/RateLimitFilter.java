package app.taza.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.web.filter.OncePerRequestFilter;

public class RateLimitFilter extends OncePerRequestFilter {

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        int limit = limitFor(path);
        if (limit > 0) {
            String key = clientIp(request) + "|" + bucket(path);
            Window window = windows.computeIfAbsent(key, ignored -> new Window());
            long now = System.currentTimeMillis();
            synchronized (window) {
                if (now - window.startedAt > 60_000) {
                    window.startedAt = now;
                    window.count.set(0);
                }
                if (window.count.incrementAndGet() > limit) {
                    response.setStatus(429);
                    response.setContentType("application/json");
                    response.getWriter().write("{\"error\":{\"code\":\"RATE_LIMITED\",\"message\":\"Too many requests. Try again in a minute.\",\"details\":{}}}");
                    return;
                }
            }
        }
        filterChain.doFilter(request, response);
    }

    private int limitFor(String path) {
        if (path.startsWith("/api/v1/auth/")) {
            return 30;
        }
        if (path.startsWith("/api/v1/public/")) {
            return 60;
        }
        if (path.startsWith("/api/v1/")) {
            return 600;
        }
        return 0;
    }

    private String bucket(String path) {
        if (path.startsWith("/api/v1/auth/")) {
            return "auth";
        }
        if (path.startsWith("/api/v1/public/")) {
            return "public";
        }
        return "api";
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private static final class Window {
        private long startedAt = System.currentTimeMillis();
        private final AtomicInteger count = new AtomicInteger();
    }
}
