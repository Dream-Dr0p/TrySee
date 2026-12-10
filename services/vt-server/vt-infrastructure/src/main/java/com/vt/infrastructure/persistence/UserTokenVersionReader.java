package com.vt.infrastructure.persistence;

import com.vt.application.port.TokenVersionReader;
import com.vt.infrastructure.persistence.mapper.UserMapper;
import org.springframework.stereotype.Component;

@Component
public class UserTokenVersionReader implements TokenVersionReader {

    private final UserMapper userMapper;

    public UserTokenVersionReader(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public int currentVersion(long userId) {
        Integer version = userMapper.selectTokenVersion(userId);
        return version == null ? -1 : version;
    }
}
