package com.vt.application.user;

import com.vt.application.port.PhoneCipher;
import com.vt.application.port.SmsCodeSender;
import com.vt.application.port.SmsCodeStore;
import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * 短信验证码：5 分钟有效、60 秒重发间隔、单号每日 10 条、错 5 次作废。
 */
@Service
public class SmsCodeService {

    private static final Duration CODE_TTL = Duration.ofMinutes(5);
    private static final Duration COOLDOWN = Duration.ofSeconds(60);
    private static final Duration FAIL_TTL = Duration.ofMinutes(5);
    private static final Duration DAILY_TTL = Duration.ofDays(1);
    private static final int DAILY_LIMIT = 10;
    private static final int MAX_FAILURES = 5;
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final PhoneCipher phoneCipher;
    private final SmsCodeStore store;
    private final SmsCodeSender sender;

    public SmsCodeService(PhoneCipher phoneCipher, SmsCodeStore store, SmsCodeSender sender) {
        this.phoneCipher = phoneCipher;
        this.store = store;
        this.sender = sender;
    }

    public void send(String phone) {
        String hash = phoneCipher.hash(phone);
        if (store.has(cooldownKey(hash))) {
            throw new DomainException(DomainError.SMS_SEND_TOO_FREQUENT);
        }
        long dailyCount = store.increment(dailyKey(hash), DAILY_TTL);
        if (dailyCount > DAILY_LIMIT) {
            throw new DomainException(DomainError.SMS_SEND_TOO_FREQUENT);
        }
        String code = sender.send(phone);
        store.put(codeKey(hash), code, CODE_TTL);
        store.put(cooldownKey(hash), "1", COOLDOWN);
        store.remove(failureKey(hash));
    }

    public void verify(String phone, String code) {
        if (code == null || code.isBlank()) {
            throw new DomainException(DomainError.SMS_CODE_INVALID);
        }
        String hash = phoneCipher.hash(phone);
        String stored = store.get(codeKey(hash)).orElseThrow(() -> new DomainException(DomainError.SMS_CODE_INVALID));
        if (!MessageDigest.isEqual(stored.getBytes(StandardCharsets.UTF_8), code.getBytes(StandardCharsets.UTF_8))) {
            long failures = store.increment(failureKey(hash), FAIL_TTL);
            if (failures >= MAX_FAILURES) {
                store.remove(codeKey(hash));
            }
            throw new DomainException(DomainError.SMS_CODE_INVALID);
        }
        store.remove(codeKey(hash));
        store.remove(failureKey(hash));
    }

    private String codeKey(String hash) {
        return "vt:sms:" + hash;
    }

    private String cooldownKey(String hash) {
        return "vt:sms:cooldown:" + hash;
    }

    private String dailyKey(String hash) {
        return "vt:sms:daily:" + hash + ":" + LocalDate.now(ZONE);
    }

    private String failureKey(String hash) {
        return "vt:sms:fail:" + hash;
    }
}
