package org.abduljaleel.knowledge.config;

import jakarta.servlet.DispatcherType;
import org.abduljaleel.knowledge.dto.ErrorResponse;
import org.abduljaleel.knowledge.security.JwtAuthenticationFilter;
import org.abduljaleel.knowledge.service.JwtService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Configuration
public class SecurityConfig {
    @Bean
    public AuthenticationEntryPoint authenticationEntryPoint(JsonMapper mapper) {
        return (request, response, exception) -> {
            response.setStatus(401);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            mapper.writeValue(response.getWriter(), new ErrorResponse(401,
                    "Authentication is required or the token is invalid.", LocalDateTime.now(ZoneOffset.UTC)));
        };
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService,
            AuthenticationEntryPoint entryPoint, JsonMapper mapper) throws Exception {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService, entryPoint);
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .logout(logout -> logout.disable())
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**",
                                "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/guides", "/api/v1/guides/**").permitAll()
                        .requestMatchers("/api/v1/guides", "/api/v1/guides/**").hasRole("SUPPORT")
                        .anyRequest().denyAll())
                .exceptionHandling(errors -> errors.authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler((request, response, exception) -> {
                            response.setStatus(403);
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            mapper.writeValue(response.getWriter(), new ErrorResponse(403,
                                    "You are not allowed to perform this action.", LocalDateTime.now(ZoneOffset.UTC)));
                        }))
                .addFilterBefore(filter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
