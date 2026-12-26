package tn.pfa.smart_reclamation.config;

import java.net.URI;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.web.cors.*;
import tn.pfa.smart_reclamation.security.*;

@org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
@Configuration
public class SecurityConfig {
    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, JwtService jwt, DatabaseUserDetailsService accounts,
                                    SecurityErrors errors, CorsConfigurationSource apiCors) {
        var paths = PathPatternRequestMatcher.withDefaults();
        var open = new OrRequestMatcher(paths.matcher(HttpMethod.POST, "/api/auth/register"),
                paths.matcher(HttpMethod.POST, "/api/auth/login"));
        http.csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(apiCors))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(
                        "default-src 'self'; script-src 'self'; style-src 'self'; font-src 'self'; img-src 'self' data:; connect-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'")))
                .authorizeHttpRequests(rules -> rules.requestMatchers(open).permitAll()
                        .requestMatchers(HttpMethod.GET, "/healthz", "/", "/index.html", "/login.html", "/register.html",
                                "/manifest.webmanifest", "/service-worker.js", "/offline.html", "/images/icons/**",
                                "/css/**", "/js/**", "/assets/**", "/client/*.html",
                                "/employee/dashboard.html", "/employee/reclamations.html", "/employee/reclamation-details.html", "/admin/dashboard.html",
                                "/admin/employees.html", "/admin/employee-details.html", "/admin/assignments.html",
                                "/admin/reports.html", "/admin/statistics.html", "/admin/reclamations.html", "/admin/reclamation-details.html").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint((req, res, ex) -> errors.write(req, res, HttpStatus.UNAUTHORIZED, "Authentification requise."))
                        .accessDeniedHandler((req, res, ex) -> errors.write(req, res, HttpStatus.FORBIDDEN, "Accès refusé.")))
                .addFilterBefore(new JwtAuthenticationFilter(jwt, accounts, errors, open), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    CorsConfigurationSource apiCors(@Value("${app.cors.origin:}") String origin) {
        var cors = new CorsConfiguration();
        if (!origin.isBlank()) {
            URI uri = URI.create(origin);
            if (!List.of("http", "https").contains(uri.getScheme()) || uri.getHost() == null
                    || uri.getUserInfo() != null || !uri.getPath().isEmpty() || uri.getQuery() != null || uri.getFragment() != null) {
                throw new IllegalArgumentException("Origine CORS invalide.");
            }
            cors.setAllowedOrigins(List.of(origin));
        }
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setAllowCredentials(false);
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }
}
