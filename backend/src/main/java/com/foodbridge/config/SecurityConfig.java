package com.foodbridge.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // KNOWN RISK (docs/decisions.md): CSRF protection is still switched off.
            // Mitigation: the session cookie is SameSite=Lax and the page and the API share one address.
            // Switching it on needs token handling in the web page and in every test.
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/register", "/api/auth/login").permitAll()
                .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                // The web page itself (built into the application): open to everyone. The data stays behind the rules below.
                .requestMatchers(HttpMethod.GET, "/", "/index.html", "/favicon.ico", "/assets/**").permitAll()
                // Role rules for routes that arrive in the next days. Owner checks stay in the services.
                .requestMatchers(HttpMethod.POST, "/api/donations").hasRole("DONOR")
                .requestMatchers(HttpMethod.GET, "/api/donations/mine").hasRole("DONOR")
                .requestMatchers(HttpMethod.PATCH, "/api/donations/*/cancel").hasRole("DONOR")
                .requestMatchers(HttpMethod.GET, "/api/donations/*/requests").hasRole("DONOR")
                .requestMatchers(HttpMethod.PATCH, "/api/requests/*/approve", "/api/requests/*/reject").hasRole("DONOR")
                .requestMatchers(HttpMethod.POST, "/api/donations/*/requests").hasRole("RECEIVER")
                .requestMatchers(HttpMethod.GET, "/api/requests/mine").hasRole("RECEIVER")
                .anyRequest().authenticated())
            // Not logged in: answer 401 (the default would be 403).
            .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));
        return http.build();
    }
}
