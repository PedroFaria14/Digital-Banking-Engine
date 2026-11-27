package com.finora.banking.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "com.finora.banking", importOptions = ImportOption.DoNotIncludeTests.class)
class DependencyRulesTest {

    @ArchTest
    static final ArchRule domainDependsOnlyOnJavaAndItself = classes()
            .that().resideInAPackage("com.finora.banking.domain..")
            .should().onlyDependOnClassesThat().resideInAnyPackage("java..", "com.finora.banking.domain..");

    @ArchTest
    static final ArchRule applicationDependsOnlyOnInnerLayers = classes()
            .that().resideInAPackage("com.finora.banking.application..")
            .should().onlyDependOnClassesThat().resideInAnyPackage(
                    "java..", "com.finora.banking.application..", "com.finora.banking.domain..");

    @ArchTest
    static final ArchRule adaptersDoNotDependOnComposition = noClasses()
            .that().resideInAPackage("com.finora.banking.adapter..")
            .should().dependOnClassesThat().resideInAPackage("com.finora.banking.infrastructure..");

    // These features are explicitly outside the reviewed exception scope. Adding one must fail CI.
    @ArchTest
    static final ArchRule noXsltViewRendering = noClasses()
            .that().resideInAPackage("com.finora.banking..")
            .should().dependOnClassesThat().resideInAPackage("org.springframework.web.servlet.view.xslt..");

    @ArchTest
    static final ArchRule noSseOrDynamicViewFragments = noClasses()
            .that().resideInAPackage("com.finora.banking..")
            .should().dependOnClassesThat().haveNameMatching(
                    "org\\.springframework\\.web\\.servlet\\.(mvc\\.method\\.annotation\\.(SseEmitter|ResponseBodyEmitter)|view\\.FragmentsRendering|ModelAndView).*"
            );
}
