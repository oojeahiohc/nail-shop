package com.nailshop.controller;

import com.nailshop.dto.auth.UserSummary;
import com.nailshop.dto.common.ErrorResponse;
import com.nailshop.dto.common.ErrorResponse.FieldError;
import com.nailshop.service.AuthService.AccountPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.transaction.annotation.Transactional;

// 로그인 및 로그아웃 요청 처리, 인증 세션 생성 및 종료
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final HttpSessionSecurityContextRepository contextRepository;
    private final HttpSessionCsrfTokenRepository csrfRepository;
    private final SessionRegistry sessionRegistry;

    public AuthController(AuthenticationManager authenticationManager,
            HttpSessionSecurityContextRepository contextRepository,
            HttpSessionCsrfTokenRepository csrfRepository,
            SessionRegistry sessionRegistry) {
        this.authenticationManager = authenticationManager;
        this.contextRepository = contextRepository;
        this.csrfRepository = csrfRepository;
        this.sessionRegistry = sessionRegistry;
    }

    @Transactional // 사용자 조회 행 잠금을 인증 및 세션 등록 완료까지 유지
    @PostMapping(value = "/login",
            consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<?> login(
    		@RequestParam(name = "username", defaultValue = "") String username,
    		@RequestParam(name = "password", defaultValue = "") String password,
            HttpServletRequest request, HttpServletResponse response) {

        var errors = new ArrayList<FieldError>();

        if (username.isBlank() || username.length() > 50) {
            errors.add(new FieldError("username", "아이디는 1~50자로 입력해 주세요."));
        }
        if (password.isBlank()
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            errors.add(new FieldError("password", "비밀번호 입력값을 확인해 주세요."));
        }
        if (!errors.isEmpty()) {
            return ResponseEntity.badRequest().body(new ErrorResponse(
                    "INVALID_INPUT", "입력값을 확인해 주세요.", errors));
        }

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(
                            username, password));
        } catch (BadCredentialsException e) {
            return ResponseEntity.status(401).body(ErrorResponse.of(
                    "INVALID_CREDENTIALS", "아이디 또는 비밀번호가 올바르지 않습니다."));
        }

        // 로그인 성공 시 기존 세션 ID와 CSRF 토큰 교체
        request.getSession();
        request.changeSessionId();
        csrfRepository.saveToken(null, request, response);

        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);

        // 다음 HTTP 요청에서도 인증이 유지되도록 세션에 저장
        contextRepository.saveContext(context, request, response);

        var user = (AccountPrincipal) authentication.getPrincipal();
        // 사용자 이름이 변경되어도 동일한 계정의 세션 조회 가능
        sessionRegistry.registerNewSession(request.getSession().getId(), user.getId());
        return ResponseEntity.ok(new UserSummary(
                user.getId(), user.getDisplayName(), user.getRole()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(Authentication authentication,
            HttpServletRequest request, HttpServletResponse response) {

        // CSRF 토큰 삭제
        csrfRepository.saveToken(null, request, response);

        var handler = new SecurityContextLogoutHandler();
        handler.setSecurityContextRepository(contextRepository);

        // HTTP 세션 무효화 및 인증 정보 제거
        handler.logout(request, response, authentication);

        return ResponseEntity.noContent().build();
    }
}