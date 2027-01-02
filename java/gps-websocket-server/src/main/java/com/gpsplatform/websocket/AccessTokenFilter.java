package com.gpsplatform.websocket;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 要求请求带有 access_token 参数，并记录访问者。
 *
 * <p>只检查参数是否存在，不校验 token 内容，与 C# 版一致（原代码留有“去验证服务器验证token”的待办）。
 */
class AccessTokenFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(AccessTokenFilter.class);
    private static final int LOGGED_TOKEN_LENGTH = 8;

    /** 示例页面本身不含数据，不需要 token。 */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.endsWith(".html") || path.startsWith("/js/") || path.startsWith("/lib/") || path.startsWith("/webjars/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = request.getParameter("access_token");
        if (token == null || token.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getOutputStream().write("auth error".getBytes(StandardCharsets.UTF_8));
            return;
        }
        String realIp = request.getHeader("X-Real-IP");
        log.info("{},{},{}", realIp == null ? request.getRemoteAddr() : realIp, request.getHeader("User-Agent"),
                token.length() > LOGGED_TOKEN_LENGTH ? token.substring(0, LOGGED_TOKEN_LENGTH) + "..." : token);
        chain.doFilter(request, response);
    }
}
