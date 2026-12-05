package com.athilaf.flagplatform.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;

/**
 * Minimal API-key auth: a key maps to a role (READ or ADMIN). Demo keys only -- see README for
 * how to override them via environment variables in a real deployment.
 */
public class ApiKeyAuthFilter extends OncePerRequestFilter {

    public static final String API_KEY_HEADER = "X-Api-Key";

    private final Map<String, String> keyToRole;

    public ApiKeyAuthFilter(Map<String, String> keyToRole) {
        this.keyToRole = keyToRole;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String apiKey = request.getHeader(API_KEY_HEADER);
        String role = apiKey == null ? null : keyToRole.get(apiKey);

        if (role != null) {
            var authorities = "ADMIN".equals(role)
                    ? AuthorityUtils.createAuthorityList("ROLE_ADMIN", "ROLE_READ")
                    : AuthorityUtils.createAuthorityList("ROLE_READ");
            var authentication = new UsernamePasswordAuthenticationToken(apiKey, null, authorities);
            SecurityContextHolder.getContext().setAuthentication(authentication);
        }

        chain.doFilter(request, response);
    }
}
