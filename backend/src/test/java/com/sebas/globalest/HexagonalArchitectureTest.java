package com.sebas.globalest;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
//Utilizamos una Fluent API para evitar código importado de SpringBoot o Jakarta en
//dominio escrito puramente en Java puro.

@AnalyzeClasses(
        packages = "com.sebas.globalest",
        importOptions = ImportOption.DoNotIncludeTests.class
)

public class HexagonalArchitectureTest {
        @ArchTest
        static final ArchRule domain_should_not_depend_on_spring_or_jpa =
                noClasses()
                        .that().resideInAPackage("..domain..")
                        .should().dependOnClassesThat()
                        .resideInAnyPackage(
                                "org.springframework..",
                                "jakarta.persistence..",
                                "org.locationtech.jts.."
                        )
                        .because("El dominio debe permanecer puro y libre de frameworks (regla de AGENTS.md)");
}
