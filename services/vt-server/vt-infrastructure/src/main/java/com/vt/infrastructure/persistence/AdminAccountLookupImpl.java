package com.vt.infrastructure.persistence;

import com.vt.application.port.AdminAccountLookup;
import com.vt.infrastructure.persistence.mapper.AdminUserMapper;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class AdminAccountLookupImpl implements AdminAccountLookup {

    private final AdminUserMapper mapper;

    public AdminAccountLookupImpl(AdminUserMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<AdminAccount> findByUsername(String username) {
        Long id = mapper.findIdByUsername(username);
        if (id == null) {
            return Optional.empty();
        }
        return Optional.of(new AdminAccount(id, mapper.findPublicIdByUsername(username)));
    }
}
