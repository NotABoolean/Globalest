package com.sebas.globalest;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.base.DescribedPredicate.alwaysTrue;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * Guardas automáticas de Arquitectura Hexagonal y separación por módulos (AGENTS.md).
 */
@AnalyzeClasses(
        packages = "com.sebas.globalest",
        importOptions = ImportOption.DoNotIncludeTests.class
)
public class HexagonalArchitectureTest {

    @ArchTest
    static final ArchRule domain_should_not_depend_on_frameworks =
            noClasses()
                    .that().resideInAPackage("..domain..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "org.springframework..",
                            "jakarta.persistence..",
                            "jakarta.validation..",
                            "jakarta.servlet..",
                            "org.hibernate..",
                            "org.locationtech.jts..",
                            "tools.jackson..",
                            "com.fasterxml.jackson..",
                            "org.slf4j.."
                    )
                    .because("El dominio debe permanecer Java puro y libre de frameworks (regla de AGENTS.md)");

    @ArchTest
    static final ArchRule domain_should_not_depend_on_outer_layers =
            noClasses()
                    .that().resideInAPackage("..domain..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("..application..", "..infrastructure..")
                    .because("Las dependencias deben apuntar siempre hacia dentro (hacia el dominio)");

    @ArchTest
    static final ArchRule application_should_not_depend_on_web_security_or_persistence =
            noClasses()
                    .that().resideInAPackage("..application..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "..infrastructure..",
                            "org.springframework.web..",
                            "org.springframework.security..",
                            "jakarta.persistence..",
                            "jakarta.servlet.."
                    )
                    .because("Los casos de uso solo orquestan el dominio mediante puertos");

    @ArchTest
    static final ArchRule web_adapters_should_not_depend_on_out_adapters_or_jpa =
            noClasses()
                    .that().resideInAPackage("..adapter.in.web..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("..adapter.out..", "jakarta.persistence..")
                    .because("Los controladores REST no deben saltarse los casos de uso ni exponer JPA");

    @ArchTest
    static final ArchRule domain_models_should_be_free_of_module_cycles =
            slices()
                    .matching("com.sebas.globalest.(*)..")
                    .namingSlices("$1")
                    .should().beFreeOfCycles()
                    .ignoreDependency(resideInAPackage("..shared.."), alwaysTrue())
                    .ignoreDependency(alwaysTrue(), resideInAPackage("..shared.."))
                    .because("Los módulos de negocio no deben crear dependencias circulares");
}
