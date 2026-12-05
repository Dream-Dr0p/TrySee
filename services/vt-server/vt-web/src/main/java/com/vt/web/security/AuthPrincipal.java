package com.vt.web.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * 认证后的当前调用者。数据库主键（id）只在服务端内部流转，绝不进入响应 DTO。
 */
public record AuthPrincipal(String publicId, Long id, String clientType, Set<String> roles) {

    public Collection<GrantedAuthority> authorities() {
        if (roles == null || roles.isEmpty()) {
            return List.of();
        }
        return roles.stream()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
    }

    public boolean isAdmin() {
        return "admin".equals(clientType);
    }
}
