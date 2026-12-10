package com.vt;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 视探后端启动类。
 *
 * <p>迭代 0 只保证模块装配与技术栈可运行，业务能力随迭代逐步加入。</p>
 */
@SpringBootApplication
@EnableScheduling
public class VtApplication {

    public static void main(String[] args) {
        SpringApplication.run(VtApplication.class, args);
    }
}
