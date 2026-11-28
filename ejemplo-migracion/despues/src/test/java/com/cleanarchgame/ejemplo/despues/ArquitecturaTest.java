package com.cleanarchgame.ejemplo.despues;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * La regla de dependencia, hecha cumplir: el código apunta hacia adentro. En backend/ el juego la hace cumplir con
 * módulos Maven; acá las capas son paquetes de un mismo módulo, así que la vigila este test.
 */
@AnalyzeClasses(packages = "com.cleanarchgame.ejemplo.despues", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquitecturaTest {

    @ArchTest
    static final ArchRule el_dominio_solo_conoce_el_jdk = classes()
            .that().resideInAPackage("..despues.domain..")
            .should().onlyDependOnClassesThat().resideInAnyPackage("..despues.domain..", "java..");

    @ArchTest
    static final ArchRule la_aplicacion_solo_conoce_el_dominio_y_el_jdk = classes()
            .that().resideInAPackage("..despues.application..")
            .should().onlyDependOnClassesThat()
            .resideInAnyPackage("..despues.application..", "..despues.domain..", "java..");

    @ArchTest
    static final ArchRule ni_dominio_ni_aplicacion_conocen_spring_adapters_ni_jdbc = noClasses()
            .that().resideInAnyPackage("..despues.domain..", "..despues.application..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("org.springframework..", "..despues.adapters..", "java.sql..", "javax.sql..");
}
