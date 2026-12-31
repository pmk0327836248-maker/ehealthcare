package com.ehealthcare.ehealthcare.config;

import com.ehealthcare.ehealthcare.common.AppConstants;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/css/**", "/js/**", "/images/**", "/login", "/error", "/access-denied").permitAll()
                        .requestMatchers("/kiosk/**").permitAll() // PKG02: Bệnh nhân thao tác tự do không cần đăng nhập
                        .requestMatchers("/admin/**").hasRole("ADMIN")       // PKG01: Nhân viên quản lý
                        .requestMatchers("/clinic/**").hasRole("DOCTOR")     // PKG03: Bác sĩ
                        .requestMatchers("/pharmacy/**").hasRole("PHARMACY") // PKG04: NV Quầy thuốc & Thu ngân
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .usernameParameter("tenDangNhap")
                        .passwordParameter("matKhau")
                        .successHandler(authenticationSuccessHandler())
                        .failureHandler(authenticationFailureHandler())
                        .permitAll()
                )
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll()
                )
                .exceptionHandling(ex -> ex
                        .accessDeniedPage("/access-denied")
                );

        return http.build();
    }

    @Bean
    public AuthenticationSuccessHandler authenticationSuccessHandler() {
        return (request, response, authentication) -> {
            CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
            String targetUrl = switch (user.getVaiTro()) {
                case AppConstants.ROLE_ADMIN -> "/admin/patients"; // Mặc định mở M09a
                case AppConstants.ROLE_DOCTOR -> "/clinic";        // Mở M05a
                case AppConstants.ROLE_PHARMACY -> "/pharmacy";    // Mở M06a
                default -> "/login?error";
            };
            response.sendRedirect(request.getContextPath() + targetUrl);
        };
    }

    @Bean
    public AuthenticationFailureHandler authenticationFailureHandler() {
        return (request, response, exception) -> {
            if (exception instanceof LockedException || exception instanceof DisabledException) {
                response.sendRedirect(request.getContextPath() + "/login?locked");
            } else {
                response.sendRedirect(request.getContextPath() + "/login?error");
            }
        };
    }
}