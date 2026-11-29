package mr.armp.certification.identity;

import java.io.IOException;
import java.util.List;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
class IdentitySecurity {

    static final String LOGIN_SESSION = "armp.login";

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http, AccountAuthentication accounts) throws Exception {
        return http
                .requestCache(cache -> cache.disable())
                .logout(logout -> logout.disable())
                .exceptionHandling(errors -> errors.authenticationEntryPoint(
                        (request, response, failure) -> response.setStatus(401)))
                .authorizeHttpRequests(routes -> routes
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/health", "/api/v1/auth/csrf").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/auth/me").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/logout").authenticated()
                        .requestMatchers("/api/v1/admin/notifications", "/api/v1/admin/notifications/**").hasRole("ADMIN")
                        .requestMatchers("/api/v1/users", "/api/v1/users/**").hasAnyRole("ADMIN", "MANAGER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/categories").hasRole("EXPERT")
                        .requestMatchers(HttpMethod.GET, "/api/v1/question-versions",
                                "/api/v1/question-versions/{id}").hasAnyRole("EXPERT", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/question-approvals", "/api/v1/question-approvals/{id}",
                                "/api/v1/exam-templates/categories").hasRole("MANAGER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/categories", "/api/v1/categories/{id}/archive",
                                "/api/v1/questions", "/api/v1/questions/{id}/versions",
                                "/api/v1/question-versions/{id}/submit").hasRole("EXPERT")
                        .requestMatchers(HttpMethod.POST, "/api/v1/question-versions/{id}/approve",
                                "/api/v1/question-versions/{id}/reject").hasRole("MANAGER")
                        .requestMatchers("/api/v1/question-imports/**").hasRole("EXPERT")
                        .requestMatchers("/api/v1/certificate-signatory", "/api/v1/certificate-signatory/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/candidate/sessions").hasRole("CANDIDATE")
                        .requestMatchers(HttpMethod.POST, "/api/v1/sessions/{id}/approve").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/sessions").hasRole("MANAGER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/sessions/{id}").hasAnyRole("ADMIN", "MANAGER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/sessions/{id}/start", "/api/v1/sessions/{id}/candidates", "/api/v1/sessions/{id}/cancel",
                                "/api/v1/sessions/{id}/close", "/api/v1/sessions/{id}/late-admissions").hasRole("MANAGER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/sessions/{id}/ready",
                                "/api/v1/sessions/{id}/enter").hasRole("CANDIDATE")
                        .requestMatchers(HttpMethod.GET, "/api/v1/sessions/{id}/my-attempt").hasRole("CANDIDATE")
                        .requestMatchers(HttpMethod.GET, "/api/v1/attempts/me/current").hasRole("CANDIDATE")
                        .requestMatchers(HttpMethod.GET, "/api/v1/attempts/{attemptId}/result",
                                "/api/v1/attempts/{attemptId}/certificate", "/api/v1/attempts/{attemptId}/justification").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/certificates/verify",
                                "/api/v1/certificate-requests/{id}").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/certificate-requests").hasRole("MANAGER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/certificate-requests").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/audit-events", "/api/v1/audit-events/export").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/reports/activity",
                                "/api/v1/reports/approval-queues/admin").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/reports/approval-queues/questions").hasRole("MANAGER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/reports/exams", "/api/v1/reports/sessions",
                                "/api/v1/reports/pedagogical-activity", "/api/v1/reports/dashboard")
                                .hasAnyRole("ADMIN", "MANAGER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/reports/results/{attemptId}/export").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/reports/results", "/api/v1/reports/results/{attemptId}",
                                "/api/v1/reports/export")
                                .hasAnyRole("ADMIN", "MANAGER")
                        .requestMatchers(HttpMethod.GET, "/api/v1/reports/question-bank")
                                .hasAnyRole("ADMIN", "EXPERT")
                        .requestMatchers(HttpMethod.GET, "/api/v1/certificates/{number}/reprint").hasRole("MANAGER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/certificates/{number}/corrections").hasRole("MANAGER")
                        .requestMatchers(HttpMethod.POST, "/api/v1/certificate-requests/{id}/decision").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/attempts/{attemptId}/submit", "/api/v1/attempts/{attemptId}/heartbeat", "/api/v1/attempts/{attemptId}/network-incident").hasRole("CANDIDATE")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/attempts/{attemptId}/answers/{questionVersionId}")
                                .hasRole("CANDIDATE")
                        .requestMatchers(HttpMethod.GET, "/api/v1/exam-templates",
                                "/api/v1/exam-templates/versions/{versionId}").hasAnyRole("ADMIN", "MANAGER", "EXPERT")
                        .requestMatchers(HttpMethod.POST, "/api/v1/exam-templates",
                                "/api/v1/exam-templates/{id}/versions/{versionId}/revise",
                                "/api/v1/exam-templates/{id}/versions/{versionId}/submit",
                                "/api/v1/exam-templates/{id}/versions/{versionId}/activate").hasRole("MANAGER")
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/exam-templates/{id}/versions/{versionId}/approve",
                                "/api/v1/exam-templates/{id}/versions/{versionId}/reject").hasRole("ADMIN")
                        .anyRequest().denyAll())
                .addFilterBefore(new SessionAccountFilter(accounts), AnonymousAuthenticationFilter.class)
                .build();
    }

    private static final class SessionAccountFilter extends OncePerRequestFilter {

        private final AccountAuthentication accounts;

        private SessionAccountFilter(AccountAuthentication accounts) {
            this.accounts = accounts;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            var session = request.getSession(false);
            if (session != null && session.getAttribute(LOGIN_SESSION) instanceof AccountAuthentication.LoginSession login) {
                var profile = accounts.currentProfile(login);
                if (profile != null) {
                    var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + profile.role()));
                    var authentication = UsernamePasswordAuthenticationToken.authenticated(profile, null, authorities);
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
            chain.doFilter(request, response);
        }
    }
}
