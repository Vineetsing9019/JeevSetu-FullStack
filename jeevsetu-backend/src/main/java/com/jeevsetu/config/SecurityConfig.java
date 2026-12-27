package com.jeevsetu.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import jakarta.servlet.http.HttpServletResponse;

// Who can open which API
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    private JwtTokenFilter jwtTokenFilter;

    @Value("${app.cors.allowed-origins}")
    private List<String> allowedOrigins;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();      // passwords are saved as a BCrypt hash
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // Safe-by-default response headers (browsers never downgrade to http, no sniffing, no framing)
            .headers(headers -> headers
                .contentTypeOptions(Customizer.withDefaults())                 // X-Content-Type-Options: nosniff
                .frameOptions(frame -> frame.deny())                           // X-Frame-Options: DENY (no clickjacking)
                .httpStrictTransportSecurity(hsts -> hsts                       // HSTS (only sent over https, so localhost is unaffected)
                        .includeSubDomains(true).maxAgeInSeconds(31536000))
                .referrerPolicy(ref -> ref.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                // Permissions-Policy: a page served by this API (only Swagger UI) may never use these
                .permissionsPolicyHeader(p -> p.policy("geolocation=(), camera=(), microphone=()")))
            .authorizeHttpRequests(auth -> auth
                // "my SOS" and "I'm helping" need a login (must come before the open /api/cases/{id} rule)
                .requestMatchers(HttpMethod.GET, "/api/cases/my", "/api/cases/helping").authenticated()
                // open to everyone: login, health check, photos
                .requestMatchers("/api/auth/**", "/api/ping", "/api/photos/**", "/error").permitAll()
                // Actuator health check (only this one is switched on, see application.properties)
                .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                // API docs (Swagger UI and the OpenAPI JSON)
                .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                // reading SOS, clinics and helplines is open (a shared WhatsApp link opens without login)
                .requestMatchers(HttpMethod.GET, "/api/cases", "/api/cases/counts", "/api/cases/{id}", "/api/stats",
                        "/api/clinics", "/api/clinics/{id}", "/api/helplines").permitAll()
                // admin only
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                // everything else: any logged-in user
                .anyRequest().authenticated())
            .exceptionHandling(e -> e
                // not logged in (or blocked) -> 401
                .authenticationEntryPoint((request, response, ex) ->
                        writeJson(response, 401, "Please log in again."))
                // logged in but not the admin -> 403
                .accessDeniedHandler((request, response, ex) ->
                        writeJson(response, 403, "Only the admin can do this.")))
            .addFilterBefore(jwtTokenFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    // writes the same problem detail JSON as every other error (GlobalExceptionHandler)
    private void writeJson(HttpServletResponse response, int status, String message) throws java.io.IOException {
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");   // else Tomcat writes ISO-8859-1 and a non-English letter breaks
        response.setContentType("application/problem+json");
        response.getWriter().write(GlobalExceptionHandler.problemJson(status, message));
    }

    // CORS: allow the React app (another port / GitHub Pages) to call this API
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        // let React read "Retry-After" on a 429 (too many requests), to say how long to wait,
        // and "X-Request-Id" (the id of this request in the server log)
        config.setExposedHeaders(List.of("Retry-After", RequestIdFilter.HEADER));
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
