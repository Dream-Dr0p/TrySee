package com.vt.application.port;

import java.util.Optional;

/**
 * 管理端账号查询端口。审核记录需要真实的 admin_user.id，但登录仍走种子配置。
 */
public interface AdminAccountLookup {

    Optional<AdminAccount> findByUsername(String username);

    record AdminAccount(long id, String publicId) {
    }
}
