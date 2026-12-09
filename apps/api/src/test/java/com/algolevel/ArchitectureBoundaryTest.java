package com.algolevel;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(
        packages = "com.algolevel",
        importOptions = {ImportOption.DoNotIncludeTests.class})
public class ArchitectureBoundaryTest {

    // Cardinal rule: No business logic in controllers - controllers should not directly access
    // repositories
    @ArchTest
    static final ArchRule controllers_should_not_depend_on_repositories =
            noClasses()
                    .that()
                    .resideInAPackage("..controller..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage("..repository..");

    // Controllers must be annotated with @RestController or @Controller
    @ArchTest
    static final ArchRule controllers_must_have_controller_annotation =
            classes()
                    .that()
                    .resideInAPackage("..controller..")
                    .should()
                    .beAnnotatedWith(org.springframework.web.bind.annotation.RestController.class)
                    .orShould()
                    .beAnnotatedWith(org.springframework.stereotype.Controller.class);

    // Module boundary enforcement: Execution domain should not access Content domain
    @ArchTest
    static final ArchRule execution_should_not_depend_on_content =
            noClasses()
                    .that()
                    .resideInAPackage("com.algolevel.execution..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage("com.algolevel.content..");

    // Practice module should not depend on Admin module
    @ArchTest
    static final ArchRule practice_should_not_depend_on_admin =
            noClasses()
                    .that()
                    .resideInAPackage("com.algolevel.practice..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage("com.algolevel.admin..");

    // Analytics module boundary: Analytics should not depend on Execution or Auth internals,
    // and Execution should not depend on Analytics
    @ArchTest
    static final ArchRule analytics_module_boundaries =
            noClasses()
                    .that()
                    .resideInAPackage("com.algolevel.analytics..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage("com.algolevel.execution..");

    @ArchTest
    static final ArchRule execution_should_not_depend_on_analytics =
            noClasses()
                    .that()
                    .resideInAPackage("com.algolevel.execution..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage("com.algolevel.analytics..");

    // Auth may depend on User through its public API (services/DTOs) only
    @ArchTest
    static final ArchRule auth_must_not_access_user_persistence_internals =
            noClasses()
                    .that()
                    .resideInAPackage("com.algolevel.auth..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.algolevel.user.entity..", "com.algolevel.user.repository..");

    // Nothing outside Auth may touch token entities or repositories
    @ArchTest
    static final ArchRule nothing_outside_auth_may_touch_token_tables =
            noClasses()
                    .that()
                    .resideOutsideOfPackage("com.algolevel.auth..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.algolevel.auth.entity..", "com.algolevel.auth.repository..");

    // Only Content module may touch content entities or repositories
    @ArchTest
    static final ArchRule nothing_outside_content_may_touch_content_tables =
            noClasses()
                    .that()
                    .resideOutsideOfPackage("com.algolevel.content..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.algolevel.content.entity..", "com.algolevel.content.repository..");

    // Only Progress module may touch progress entities or repositories
    @ArchTest
    static final ArchRule nothing_outside_progress_may_touch_progress_tables =
            noClasses()
                    .that()
                    .resideOutsideOfPackage("com.algolevel.progress..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.algolevel.progress.entity..",
                            "com.algolevel.progress.repository..");

    // Only Quiz module may touch quiz entities or repositories
    @ArchTest
    static final ArchRule nothing_outside_quiz_may_touch_quiz_tables =
            noClasses()
                    .that()
                    .resideOutsideOfPackage("com.algolevel.quiz..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.algolevel.quiz.entity..", "com.algolevel.quiz.repository..");

    // Only Practice module may touch practice submission/status entities or repositories
    @ArchTest
    static final ArchRule nothing_outside_practice_may_touch_practice_tables =
            noClasses()
                    .that()
                    .resideOutsideOfPackage("com.algolevel.practice..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.algolevel.practice.entity..",
                            "com.algolevel.practice.repository..");

    // Execution & Practice domain services must depend only on ExecutionPort, never
    // adapters/clients
    @ArchTest
    static final ArchRule domain_must_not_import_execution_adapters_or_clients =
            noClasses()
                    .that()
                    .resideInAnyPackage(
                            "com.algolevel.execution.service..", "com.algolevel.practice..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.algolevel.execution.adapter..",
                            "com.algolevel.execution.client..");

    // Only Content and Common modules may use Spring Cache or RedisCacheConfig directly
    @ArchTest
    static final ArchRule only_content_and_common_may_use_cache_abstraction =
            noClasses()
                    .that()
                    .resideOutsideOfPackages("com.algolevel.content..", "com.algolevel.common..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.algolevel.common.cache..", "org.springframework.cache..");

    // Study persistence entities/repositories are private to the study module
    @ArchTest
    static final ArchRule study_persistence_is_private_to_study_module =
            noClasses()
                    .that()
                    .resideOutsideOfPackage("com.algolevel.study..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "com.algolevel.study.entity..", "com.algolevel.study.repository..");
}
