package com.nailshop.service;

import com.nailshop.mapper.UserMapper;
import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

// DB에서 로그인 계정 조회, Spring Security 인증에 필요한 사용자 정보 제공
@Service
public class AuthService implements UserDetailsService {

    private final UserMapper userMapper;

    public AuthService(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        var user = userMapper.findByUsername(username);

        if (user == null) {
            throw new UsernameNotFoundException("계정 정보 불일치");
        }

        return new AccountPrincipal(user);
    }

    // 로그인 세션에서 사용자 식별자와 표시 이름 사용
    public static final class AccountPrincipal
            extends org.springframework.security.core.userdetails.User {

        private final Long id;
        private final String displayName;
        private final String role;

        public AccountPrincipal(com.nailshop.domain.User user) {
            super(user.username(), user.passwordHash(),
                    List.of(new SimpleGrantedAuthority("ROLE_" + user.role())));
            this.id = user.id();
            this.displayName = user.name();
            this.role = user.role();
        }

        public Long getId() {
            return id;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getRole() {
            return role;
        }
    }
}