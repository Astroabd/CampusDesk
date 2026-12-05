package org.abduljaleel.frontend.config;

import jakarta.servlet.DispatcherType;
import java.net.http.HttpClient;
import java.time.Duration;
import org.abduljaleel.frontend.security.SessionExpiryFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.web.client.RestClient;

@Configuration
public class WebConfiguration {
  @Bean
  public SecurityFilterChain webSecurity(HttpSecurity http) throws Exception {
    return http.httpBasic(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .securityContext(
            c -> c.securityContextRepository(new HttpSessionSecurityContextRepository()))
        .authorizeHttpRequests(
            a ->
                a.dispatcherTypeMatchers(DispatcherType.ERROR)
                    .permitAll()
                    .requestMatchers(
                        "/",
                        "/login",
                        "/register", "/register/success",
                        "/guides/**",
                        "/privacy",
                        "/accessibility",
                        "/legal",
                        "/css/**",
                        "/js/**",
                        "/images/**",
                        "/fonts/**",
                        "/actuator/health",
                        "/error")
                    .permitAll()
                    .requestMatchers("/manage/**")
                    .hasRole("SUPPORT")
                    .requestMatchers(org.springframework.http.HttpMethod.POST, "/tickets").hasRole("LEARNER")
                    .requestMatchers("/tickets/new", "/tickets/*/edit", "/tickets/*/delete")
                    .hasRole("LEARNER")
                    .requestMatchers("/tickets/*/take", "/tickets/*/resolve").hasRole("SUPPORT")
                    .anyRequest().authenticated())
        .headers(
            h ->
                h.contentSecurityPolicy(
                    c ->
                        c.policyDirectives(
                            "default-src 'self'; script-src 'self'; style-src 'self'; img-src"
                                + " 'self'; font-src 'self'; connect-src 'self'; form-action"
                                + " 'self'; frame-ancestors 'none'; base-uri 'self'")))
        .exceptionHandling(
            e -> e.authenticationEntryPoint((req, res, x) -> res.sendRedirect("/login")))
        .logout(
            l ->
                l.logoutUrl("/logout")
                    .logoutSuccessUrl("/login?logout")
                    .invalidateHttpSession(true)
                    .deleteCookies("CAMPUSDESKSESSION"))
        .addFilterBefore(new SessionExpiryFilter(), CsrfFilter.class)
        .build();
  }

  @Bean
  public org.springframework.security.core.userdetails.UserDetailsService noLocalAccounts() {
    return username -> {
      throw new org.springframework.security.core.userdetails.UsernameNotFoundException(
          "Authentication is handled by the authentication service.");
    };
  }

  @Bean
  public org.springframework.security.web.authentication.session.SessionAuthenticationStrategy loginSessionStrategy() {
    return new org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy(
        java.util.List.of(new org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy(),
            new org.springframework.security.web.csrf.CsrfAuthenticationStrategy(
                new org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository())));
  }

  @Bean
  public RestClient apiRestClient(
      RestClient.Builder builder, @Value("${app.gateway-url}") String gateway) {
    var factory =
        new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
    factory.setReadTimeout(Duration.ofSeconds(5));
    return builder.baseUrl(gateway).requestFactory(factory).build();
  }
}
