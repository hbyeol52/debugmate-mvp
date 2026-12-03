package com.debugmate.auth;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import com.debugmate.user.UserAccount;
import com.debugmate.user.UserAccountRepository;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;
    private final UserAccountRepository repository;
    public JwtAuthenticationFilter(JwtService jwtService, CustomUserDetailsService userDetailsService,
                                   UserAccountRepository repository) {
        this.jwtService = jwtService; this.userDetailsService = userDetailsService;
        this.repository = repository;
    }
    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = null;
        if (request.getCookies() != null) for (Cookie cookie : request.getCookies())
            if ("debugmate_token".equals(cookie.getName())) token = cookie.getValue();
        if (token != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                String email = jwtService.verifyAndGetEmail(token);
                UserDetails details = userDetailsService.loadUserByUsername(email);
                UserAccount account = repository.findByEmailIgnoreCase(email).orElseThrow();
                if (details.isEnabled() && account.getTokenVersion() == jwtService.verifyAndGetTokenVersion(token))
                    SecurityContextHolder.getContext().setAuthentication(
                        new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities()));
            } catch (Exception ignored) { }
        }
        chain.doFilter(request, response);
    }
}
