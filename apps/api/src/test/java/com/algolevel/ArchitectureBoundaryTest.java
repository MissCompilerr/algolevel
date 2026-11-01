package com.algolevel;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

@AnalyzeClasses(packages = "com.algolevel", importOptions = {ImportOption.DoNotIncludeTests.class})
public class ArchitectureBoundaryTest {

    // Cardinal rule: No business logic in controllers
    @ArchTest
    static final ArchRule controllers_should_not_depend_on_repositories =
        noClasses().that().resideInAPackage("..controller..")
            .should().dependOnClassesThat().resideInAPackage("..repository..");

    // Controllers must be annotated with @RestController or @Controller
    @ArchTest
    static final ArchRule controllers_must_have_controller_annotation =
        classes().that().resideInAPackage("..controller..")
            .should().beAnnotatedWith(org.springframework.web.bind.annotation.RestController.class)
            .orShould().beAnnotatedWith(org.springframework.stereotype.Controller.class);

    // Layered architecture verification across common infrastructure
    @ArchTest
    static final ArchRule domain_modules_should_not_access_internal_packages =
        layeredArchitecture()
            .consideringAllDependencies()
            .layer("Common").definedBy("com.algolevel.common..")
            .layer("Auth").definedBy("com.algolevel.auth..")
            .layer("User").definedBy("com.algolevel.user..")
            .layer("Content").definedBy("com.algolevel.content..")
            .layer("Execution").definedBy("com.algolevel.execution..")
            .whereLayer("Auth").mayOnlyBeAccessedByLayers("Common", "User")
            .whereLayer("Content").mayNotBeAccessedByLayers("Execution");
}

