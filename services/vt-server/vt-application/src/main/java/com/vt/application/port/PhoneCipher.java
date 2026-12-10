package com.vt.application.port;

/**
 * 手机号可逆加密与登录查找哈希。
 */
public interface PhoneCipher {

    String hash(String phone);

    String encrypt(String phone);

    String decrypt(String cipherText);
}
