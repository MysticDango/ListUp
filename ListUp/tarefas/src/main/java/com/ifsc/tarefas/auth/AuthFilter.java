package com.ifsc.tarefas.auth;

import java.io.IOException;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class AuthFilter extends OncePerRequestFilter {

    private final AuthRepository authRepository;
    private final JwtUtil jwtUtil;
    private final AntPathMatcher antPathMatcher = new AntPathMatcher();

    public AuthFilter(AuthRepository authRepository, JwtUtil jwtUtil) {
        this.authRepository = authRepository;
        this.jwtUtil = jwtUtil;
    }

    private static final Set<String> PUBLIC_PATHS = Set.of(
            "/login/**",
            "/login",
            "/register/**",
            "/register",
            "/css/**",
            "/js/**",
            "/images/**",
            "/webjars/**",
            "/h2-console/**",
            "/login.css/**",
            "/register.css/**",
            "/fonts/**",
            "/"
    );

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return PUBLIC_PATHS.stream().anyMatch(p -> antPathMatcher.match(p, path))
                || "OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {

        String token = extractToken(req);

        var authUser = authRepository.validate(token);

        if (authUser.isEmpty()) {
            String accept = req.getHeader("Accept");

            if (accept != null && accept.contains("text/html")) {
                res.sendRedirect("/login?redirect=" + req.getRequestURI());
                return;
            }

            res.setStatus(HttpStatus.UNAUTHORIZED.value());
            res.setContentType("application/json");
            res.getWriter().write("{\"error\": \"Unauthorized\"}");
            return;
        }

        AuthUser user = authUser.get();

        req.setAttribute("AUTH_USER", user.username());
        req.setAttribute("AUTH_ROLE", user.role());

        chain.doFilter(req, res);
    }

    private String extractToken(HttpServletRequest req) {
        if (req.getCookies() != null) {
            for (Cookie c : req.getCookies()) {
                if ("AUTH_TOKEN".equals(c.getName())) {
                    return c.getValue();
                }
            }
        }

        String authHeader = req.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }

        return null;
    }
}
