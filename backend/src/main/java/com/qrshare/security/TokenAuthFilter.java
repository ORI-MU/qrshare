package com.qrshare.security;
import com.qrshare.entity.User;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.List;
@Component
public class TokenAuthFilter extends OncePerRequestFilter {
    private final TokenService tokenService;
    public TokenAuthFilter(TokenService tokenService) { this.tokenService = tokenService; }
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ") && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = header.substring(7).trim();
            tokenService.resolve(token).ifPresent(user -> {
                UserPrincipal p = new UserPrincipal(user.getId(), user.getUsername(), user.getDisplayName(), user.getRole());
                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(p, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())));
                SecurityContextHolder.getContext().setAuthentication(auth);
                request.setAttribute("authToken", token);
            });
        }
        chain.doFilter(request, response);
    }
}
