package jupas.api;

import jupas.core.JupasBusinessConfig;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 基础鉴权与防刷限流过滤器：
 * - /v1/health 免鉴权（供部署监控探针使用）
 * - 开启 api-key-auth-enabled 时校验 X-API-Key 并按 api_clients.rate_limit_per_min 限流
 * - 对 /v1/jupas/ai-chat 额外施加单 IP/Key 每分钟 20 次防刷上限，避免公网暴露被刷爆大模型额度
 */
@Component
public class ApiKeyFilter extends OncePerRequestFilter {

    private static final int AI_CHAT_DEFAULT_RPM = 20;

    private final JupasBusinessConfig config;
    private final JdbcTemplate jdbcTemplate;
    private final ConcurrentHashMap<String, WindowCounter> counters = new ConcurrentHashMap<>();

    private static class WindowCounter {
        volatile long minuteBucket;
        final AtomicInteger count = new AtomicInteger(0);

        WindowCounter(long bucket) {
            this.minuteBucket = bucket;
        }
    }

    public ApiKeyFilter(JupasBusinessConfig config, JdbcTemplate jdbcTemplate) {
        this.config = config;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String uri = req.getRequestURI();
        if (!uri.startsWith("/v1/") || "/v1/health".equals(uri)) {
            chain.doFilter(req, res);
            return;
        }

        String callerId = req.getRemoteAddr();
        int limitPerMin = Integer.MAX_VALUE;

        if (config.isApiKeyAuthEnabled()) {
            String apiKey = req.getHeader("X-API-Key");
            if (apiKey == null || apiKey.isBlank()) {
                writeJsonError(res, HttpServletResponse.SC_UNAUTHORIZED, "MISSING_API_KEY", "Missing X-API-Key header");
                return;
            }
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT rate_limit_per_min FROM api_clients WHERE api_key = ? AND is_active = 1 LIMIT 1",
                    apiKey
            );
            if (rows.isEmpty()) {
                writeJsonError(res, HttpServletResponse.SC_UNAUTHORIZED, "INVALID_API_KEY", "Invalid or inactive API key");
                return;
            }
            callerId = apiKey;
            Object rpm = rows.get(0).get("rate_limit_per_min");
            limitPerMin = (rpm instanceof Number n && n.intValue() > 0) ? n.intValue() : 60;
        }

        boolean isAiChat = uri.startsWith("/v1/jupas/ai-chat");
        int effectiveLimit = isAiChat ? Math.min(limitPerMin, AI_CHAT_DEFAULT_RPM) : limitPerMin;
        if (effectiveLimit < Integer.MAX_VALUE) {
            String bucketKey = callerId + (isAiChat ? ":ai" : ":std");
            if (!tryAcquire(bucketKey, effectiveLimit)) {
                writeJsonError(res, 429, "RATE_LIMIT_EXCEEDED", "请求过于频繁，请 1 分钟后重试（上限 " + effectiveLimit + " 次/分钟）");
                return;
            }
        }

        chain.doFilter(req, res);
    }

    private boolean tryAcquire(String key, int maxPerMinute) {
        long currentMinute = System.currentTimeMillis() / 60_000L;
        WindowCounter counter = counters.computeIfAbsent(key, k -> new WindowCounter(currentMinute));
        synchronized (counter) {
            if (counter.minuteBucket != currentMinute) {
                counter.minuteBucket = currentMinute;
                counter.count.set(0);
            }
            return counter.count.incrementAndGet() <= maxPerMinute;
        }
    }

    private void writeJsonError(HttpServletResponse res, int status, String code, String msg) throws IOException {
        res.setStatus(status);
        res.setContentType("application/json;charset=UTF-8");
        String escapedMsg = msg.replace("\"", "\\\"");
        res.getWriter().write("{\"code\":\"" + code + "\",\"message\":\"" + escapedMsg + "\",\"data\":null}");
    }
}
