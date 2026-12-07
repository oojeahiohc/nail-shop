package com.nailshop.config;

import com.nailshop.dto.common.ErrorResponse;
import com.nailshop.service.AuthService;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.session.ConcurrentSessionFilter;
import org.springframework.security.web.session.HttpSessionEventPublisher;

// 비밀번호 검증 방식, 인증, 접근 권한, 세션 및 CSFR 보안 설정
@Configuration
public class SecurityConfig {

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	AuthenticationManager authenticationManager(AuthService authService, PasswordEncoder encoder) {
		var provider = new DaoAuthenticationProvider(authService);
		provider.setPasswordEncoder(encoder);
		return new ProviderManager(provider);
	}

	@Bean
	HttpSessionSecurityContextRepository securityContextRepository() {
		return new HttpSessionSecurityContextRepository();
	}

	@Bean
	HttpSessionCsrfTokenRepository csrfTokenRepository() {
		return new HttpSessionCsrfTokenRepository();
	}

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, HttpSessionSecurityContextRepository contextRepository,
			HttpSessionCsrfTokenRepository csrfRepository, JsonMapper jsonMapper, SessionRegistry sessionRegistry)
			throws Exception {

		http.authorizeHttpRequests(auth -> auth
				.requestMatchers("/css/**", "/js/**").permitAll()
				.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
				.requestMatchers(HttpMethod.GET, "/login", "/js/auth.js").permitAll()
				.requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
				// 담당자 목록은 공통, 계정 및 설정 관리와 매출은 관리자 전용
				.requestMatchers(HttpMethod.GET, "/api/users/assignees").hasAnyRole("ADMIN", "STAFF")
				.requestMatchers("/api/users", "/api/users/**", "/settings", "/settings/**", "/sales", "/sales/**",
						"/api/sales", "/api/sales/**")
				.hasRole("ADMIN")
				// 기준 데이터 목록은 직원도 조회 가능, 등록 및 수정은 관리자 전용
				.requestMatchers(HttpMethod.GET, "/api/services", "/api/membership-products")
				.hasAnyRole("ADMIN", "STAFF")
				.requestMatchers("/api/services", "/api/services/**", "/api/membership-products",
						"/api/membership-products/**")
				.hasRole("ADMIN").anyRequest().hasAnyRole("ADMIN", "STAFF"))
				.securityContext(context -> context.securityContextRepository(contextRepository))
				.csrf(csrf -> csrf.csrfTokenRepository(csrfRepository)).requestCache(AbstractHttpConfigurer::disable)
				.formLogin(AbstractHttpConfigurer::disable).httpBasic(AbstractHttpConfigurer::disable)
				.logout(AbstractHttpConfigurer::disable)
				.exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, exception) -> {
					// API는 JSON, 화면 요청은 로그인 페이지 이동
					if (request.getRequestURI().startsWith(request.getContextPath() + "/api/")) {
						writeError(response, jsonMapper, 401, "UNAUTHENTICATED", "로그인이 필요합니다.");
					} else {
						response.sendRedirect("/login");
					}
				}).accessDeniedHandler((request, response, exception) -> {
					if (request.getRequestURI().startsWith(request.getContextPath() + "/api/")) {
						boolean csrfError = exception instanceof CsrfException;
						writeError(response, jsonMapper, 403, csrfError ? "INVALID_CSRF" : "FORBIDDEN",
								csrfError ? "요청 보안 토큰이 올바르지 않습니다." : "접근 권한이 없습니다.");
					} else {
						response.sendError(403);
					}
				}));
		// 만료 처리된 세션은 CSRF 및 권한 검사 전에 종료
		http.addFilterBefore(new ConcurrentSessionFilter(sessionRegistry, event -> {
			var request = event.getRequest();
			var response = event.getResponse();

			if (request.getRequestURI().startsWith(request.getContextPath() + "/api/")) {
				writeError(response, jsonMapper, 401, "UNAUTHENTICATED", "로그인이 필요합니다.");
			} else {
				response.sendRedirect("/login");
			}
		}), CsrfFilter.class);

		return http.build();
	}

	@Bean
	SessionRegistry sessionRegistry() {
		return new SessionRegistryImpl();
	}

	// 로그아웃 및 세션 만료 시 등록 정보 제거
	@Bean
	HttpSessionEventPublisher httpSessionEventPublisher() {
		return new HttpSessionEventPublisher();
	}

	private void writeError(HttpServletResponse response, JsonMapper mapper, int status, String code, String message)
			throws IOException {
		response.setStatus(status);
		response.setContentType("application/json;charset=UTF-8");
		mapper.writeValue(response.getOutputStream(), ErrorResponse.of(code, message));
	}
}