package com.budiluhur.petshop.frontend.config;

import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

import jakarta.servlet.DispatcherType;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public UserDetailsService adminUserDetailsService(
            @Value("${pawcare.admin.username:admin}") String configuredUsername,
            @Value("${pawcare.admin.password:}") String configuredPassword,
            PasswordEncoder passwordEncoder) {

        String username = configuredUsername.strip();

        if (!username.matches("[A-Za-z0-9._-]{3,64}")) {
            throw new IllegalStateException(
                    "ADMIN_USERNAME harus 3-64 karakter: huruf, angka, titik, _ atau -.");
        }

        if (configuredPassword.isBlank()
                || configuredPassword.codePointCount(0, configuredPassword.length()) < 12
                || configuredPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException(
                    "Atur ADMIN_PASSWORD pada Environment konfigurasi Run frontend. "
                    + "Gunakan minimal 12 karakter dan maksimal 72 byte UTF-8.");
        }

        return new InMemoryUserDetailsManager(
                User.withUsername(username)
                        .password(passwordEncoder.encode(configuredPassword))
                        .roles("ADMIN")
                        .build()
        );
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
                .authorizeHttpRequests(authorize -> authorize
                        .dispatcherTypeMatchers(
                                DispatcherType.ERROR, DispatcherType.FORWARD).permitAll()
                        .requestMatchers(
                                "/admin/login", "/access-denied", "/error",
                                "/css/**", "/images/**", "/js/**", "/favicon.ico").permitAll()
                        .requestMatchers("/admin", "/admin/**", "/cek-backend")
                                .hasRole("ADMIN")
                        .anyRequest().permitAll())
                .formLogin(login -> login
                        .loginPage("/admin/login")
                        .loginProcessingUrl("/admin/login")
                        .defaultSuccessUrl("/admin", true)
                        .failureUrl("/admin/login?error")
                        .permitAll())
                .logout(logout -> logout
                        .logoutUrl("/admin/logout")
                        .logoutSuccessUrl("/admin/login?logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("PAWCARE_SESSION"))
                .requestCache(cache -> cache.disable())
                .sessionManagement(session -> session
                        .sessionFixation(fixation -> fixation.changeSessionId()))
                .exceptionHandling(exceptions -> exceptions
                        .accessDeniedPage("/access-denied"));

        // CSRF protection stays enabled, including public booking forms.
        return http.build();
    }
}