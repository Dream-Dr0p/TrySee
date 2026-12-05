package com.vt;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;

/**
 * 分层与隔离红线。任何一条变红都说明有人把依赖方向写反了。
 *
 * <p>注意：`com.vt.web` → `com.vt.infrastructure.security/sms` 目前是允许的
 * （JwtCodec、DevSmsCodeStore 直接在 web 中使用），迭代 1 把它们收敛到
 * application 端口后再加「web 不得依赖 infrastructure」这条。</p>
 */
@AnalyzeClasses(packages = "com.vt", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    /** 1. domain 必须零框架：不出现 Spring / Jakarta / MyBatis / MinIO / jjwt。 */
    @ArchTest
    static final ArchRule domain_must_be_framework_free =
            noClasses().that().resideInAPackage("com.vt.domain..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework..",
                            "jakarta..",
                            "com.baomidou..",
                            "org.apache.ibatis..",
                            "io.minio..",
                            "io.jsonwebtoken..");

    /** 2. application 不得反向依赖 web 或 infrastructure。 */
    @ArchTest
    static final ArchRule application_must_not_depend_on_outer_layers =
            noClasses().that().resideInAPackage("com.vt.application..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.vt.web..",
                            "com.vt.infrastructure..");

    /** 3. web 不得直接摸持久化实现（SQL / Mapper 只能在 infrastructure 内）。 */
    @ArchTest
    static final ArchRule web_must_not_depend_on_persistence =
            noClasses().that().resideInAPackage("com.vt.web..")
                    .should().dependOnClassesThat().resideInAPackage("com.vt.infrastructure.persistence..");

    /** 4. 两端包隔离：user 与 admin 不得互相引用（跨端只能走共享的 common/security）。 */
    @ArchTest
    static final ArchRule user_and_admin_controllers_must_not_cross_reference =
            noClasses().that().resideInAPackage("com.vt.web.user..")
                    .should().dependOnClassesThat().resideInAPackage("com.vt.web.admin..")
                    .because("用户端与管理端必须物理隔离，跨端复用要下沉到 common");

    @ArchTest
    static final ArchRule admin_and_user_controllers_must_not_cross_reference =
            noClasses().that().resideInAPackage("com.vt.web.admin..")
                    .should().dependOnClassesThat().resideInAPackage("com.vt.web.user..")
                    .because("用户端与管理端必须物理隔离，跨端复用要下沉到 common");

    /** 5. 对外 DTO 不得暴露数据库主键（字段名 id 且类型 Long）。 */
    @ArchTest
    static final ArchRule dto_must_not_expose_database_id =
            noFields().that().areDeclaredInClassesThat().resideInAPackage("com.vt.web.dto..")
                    .and().haveName("id")
                    .should().haveRawType(Long.class)
                    .because("对外只允许 publicId，Long id 会泄漏自增主键");
}
