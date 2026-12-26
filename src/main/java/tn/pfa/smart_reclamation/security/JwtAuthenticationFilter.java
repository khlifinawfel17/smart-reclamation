package tn.pfa.smart_reclamation.security;

import java.io.IOException;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import tn.pfa.smart_reclamation.exception.InvalidTokenException;

public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwt;
    private final DatabaseUserDetailsService accounts;
    private final SecurityErrors errors;
    private final RequestMatcher publicRoutes;

    public JwtAuthenticationFilter(JwtService jwt, DatabaseUserDetailsService accounts, SecurityErrors errors,
                                   RequestMatcher publicRoutes) {
        this.jwt = jwt;
        this.accounts = accounts;
        this.errors = errors;
        this.publicRoutes = publicRoutes;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return publicRoutes.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        var headers = request.getHeaders("Authorization");
        if (headers.hasMoreElements()) {
            String header = headers.nextElement();
            if (headers.hasMoreElements() || !header.regionMatches(true, 0, "Bearer ", 0, 7)) {
                errors.write(request, response, HttpStatus.UNAUTHORIZED, "Authentification Bearer requise.");
                return;
            }
            try {
                var identity = jwt.identity(header.substring(7).trim());
                var account = accounts.loadUserByUsername(identity.username());
                if (account.id() != identity.userId()) throw new InvalidTokenException("Jeton invalide.");
                if (!account.isEnabled()) {
                    errors.write(request, response, HttpStatus.FORBIDDEN, "Ce compte est désactivé.");
                    return;
                }
                var authentication = UsernamePasswordAuthenticationToken.authenticated(
                        account.getUsername(), null, account.getAuthorities());
                var context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(authentication);
                SecurityContextHolder.setContext(context);
            } catch (InvalidTokenException ex) {
                errors.write(request, response, HttpStatus.UNAUTHORIZED, ex.getMessage());
                return;
            } catch (UsernameNotFoundException ex) {
                errors.write(request, response, HttpStatus.UNAUTHORIZED, "Jeton invalide.");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
