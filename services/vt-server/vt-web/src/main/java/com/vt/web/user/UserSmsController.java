package com.vt.web.user;

import com.vt.application.user.SmsCodeService;
import com.vt.web.api.UserSmsApi;
import com.vt.web.common.ErrorCode;
import com.vt.web.common.TraceIdFilter;
import com.vt.web.dto.PlainResponse;
import com.vt.web.dto.SmsCodeRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户端短信验证码。频控与存储由 application 层编排。
 */
@RestController
public class UserSmsController implements UserSmsApi {

    private final SmsCodeService smsCodeService;

    public UserSmsController(SmsCodeService smsCodeService) {
        this.smsCodeService = smsCodeService;
    }

    @Override
    public ResponseEntity<PlainResponse> sendSmsCode(SmsCodeRequest request) {
        smsCodeService.send(request.getPhone());

        PlainResponse response = new PlainResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        return ResponseEntity.ok(response);
    }
}
