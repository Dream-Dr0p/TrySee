package com.vt.web.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vt.application.port.TokenService;
import com.vt.application.port.TokenVersionReader;
import com.vt.web.common.ErrorCode;
import com.vt.web.common.ErrorResponses;
import com.vt.web.security.JwtAuthenticationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * 双端物理隔离：adminChain 只认 aud=admin，userChain 只认 aud=user。
 *
 * <p>顺序很重要：adminChain 必须先匹配 /api/v1/admin/**，其余走 userChain。</p>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String[] USER_WHITELIST = {
            "/api/v1/auth/sms-code",
            "/api/v1/auth/login",
            "/api/v1/auth/refresh",
            "/actuator/**",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/error"
    };

    private final TokenService tokenService;
    private final TokenVersionReader tokenVersionReader;
    private final ObjectMapper objectMapper;

    public SecurityConfig(TokenService tokenService, TokenVersionReader tokenVersionReader,
                          ObjectMapper objectMapper) {
        this.tokenService = tokenService;
        this.tokenVersionReader = tokenVersionReader;
        this.objectMapper = objectMapper;
    }

    @Bean
    @Order(1)
    public SecurityFilterChain adminFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher("/api/v1/admin/**");
        applyCommon(http);
        http.authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/v1/admin/auth/login", "/api/v1/admin/auth/refresh").permitAll()
                        .anyRequest().hasAnyRole("REVIEWER", "SUPER_ADMIN"))
                .addFilterBefore(new JwtAuthenticationFilter(tokenService, objectMapper,
                                TokenService.CLIENT_ADMIN, null),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain userFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher("/**");
        applyCommon(http);
        http.authorizeHttpRequests(auth -> auth
                        .requestMatchers(USER_WHITELIST).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/user/avatar/*").permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(new JwtAuthenticationFilter(tokenService, objectMapper,
                                TokenService.CLIENT_USER, tokenVersionReader),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private void applyCommon(HttpSecurity http) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, error) ->
                                ErrorResponses.write(response, objectMapper, HttpStatus.UNAUTHORIZED.value(),
                                        ErrorCode.UNAUTHORIZED))
                        .accessDeniedHandler((request, response, error) ->
                                ErrorResponses.write(response, objectMapper, HttpStatus.FORBIDDEN.value(),
                                        ErrorCode.FORBIDDEN)));
    }
}
