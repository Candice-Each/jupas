package com.rightpick.jupas.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class ApiKeyFilter extends OncePerRequestFilter {

    private final JupasBusinessConfig config;
    private final JdbcTemplate jdbcTemplate;

    public ApiKeyFilter(JupasBusinessConfig config, JdbcTemplate jdbcTemplate) {
        this.config = config;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        if (!config.isApiKeyAuthEnabled() || !req.getRequestURI().startsWith("/v1/")) {
            chain.doFilter(req, res);
            return;
        }
        String apiKey = req.getHeader("X-API-Key");
        if (apiKey == null || apiKey.isBlank()) {
            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            res.setContentType("application/json;charset=UTF-8");
            res.getWriter().write("{\"error\":\"MISSING_API_KEY\",\"message\":\"Missing X-API-Key header\"}");
            return;
        }
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM api_clients WHERE api_key = ? AND is_active = 1",
                Integer.class, apiKey
        );
        if (count == null || count == 0) {
            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            res.setContentType("application/json;charset=UTF-8");
            res.getWriter().write("{\"error\":\"INVALID_API_KEY\",\"message\":\"Invalid or inactive API key\"}");
            return;
        }
        chain.doFilter(req, res);
    }
}
