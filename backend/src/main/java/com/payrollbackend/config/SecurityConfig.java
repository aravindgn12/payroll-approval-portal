package com.payrollbackend.config;

import org.springframework.context.annotation.Lazy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthFilter;

    public SecurityConfig(@Lazy JwtAuthenticationFilter jwtAuthFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
    }
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of("http://localhost:3000")); // frontend origin
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors
                        .configurationSource(corsConfigurationSource()) // <-- reference to your CorsConfigurationSource bean
                )
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/login", "/api/health").permitAll()
                        // Swagger UI and OpenAPI docs
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/us3/batch/grid").hasAnyRole("OPERATOR", "APPROVER")
                        .requestMatchers("/api/us3/batch", "/api/us3/batch/**").hasRole("OPERATOR")
                        // Decisions must use the password-confirmed routes.
                        .requestMatchers("/api/us5/approval/status/**").denyAll()
                        .requestMatchers("/api/us5/approval/**").hasRole("APPROVER")
                        .requestMatchers(HttpMethod.GET, "/api/accounts", "/api/accounts/**").authenticated()
                        .requestMatchers("/api/accounts", "/api/accounts/**").hasRole("OPERATOR")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    // Demo in-memory users; replace with persistent users later
    @Bean
    public UserDetailsService userDetailsService(PasswordEncoder passwordEncoder,
            @Value("${OPERATOR_PASSWORD}") String operatorPassword,
            @Value("${APPROVER_PASSWORD}") String approverPassword,
            @Value("${APPROVER2_PASSWORD}") String secondPassword,
            @Value("${APPROVER3_PASSWORD}") String thirdPassword) {
        var passwords = List.of(operatorPassword, approverPassword, secondPassword, thirdPassword);
        if (passwords.stream().anyMatch(String::isBlank) || passwords.stream().distinct().count() != 4) {
            throw new IllegalArgumentException("Configure four distinct nonblank demo passwords");
        }
        var operator = User.withUsername("operator")
                .password(passwordEncoder.encode(operatorPassword))
                .roles("OPERATOR")
                .build();
        var approver = User.withUsername("approver")
                .password(passwordEncoder.encode(approverPassword))
                .roles("APPROVER")
                .build();
        var approver2 = User.withUsername("approver2")
                .password(passwordEncoder.encode(secondPassword))
                .roles("APPROVER")
                .build();
        var approver3 = User.withUsername("approver3")
                .password(passwordEncoder.encode(thirdPassword))
                .roles("APPROVER")
                .build();
        return new InMemoryUserDetailsManager(operator, approver, approver2, approver3);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationProvider authenticationProvider(UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }
}
