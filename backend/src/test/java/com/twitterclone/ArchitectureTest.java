package com.twitterclone;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import org.springframework.data.repository.Repository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RestController;

/** Enforces the architecture rules described in the README, so they cannot erode silently. */
@AnalyzeClasses(packages = "com.twitterclone", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule controllersDoNotUseRepositories = noClasses()
            .that()
            .areAnnotatedWith(RestController.class)
            .should()
            .dependOnClassesThat()
            .areAssignableTo(Repository.class)
            .because("controllers go through services");

    @ArchTest
    static final ArchRule controllersDoNotExposeEntities = noClasses()
            .that()
            .areAnnotatedWith(RestController.class)
            .should()
            .dependOnClassesThat()
            .areAnnotatedWith(Entity.class)
            .because("controllers only receive and return DTOs");

    @ArchTest
    static final ArchRule repositoriesAreOnlyUsedByServices = noClasses()
            .that()
            .areNotAnnotatedWith(Service.class)
            .and()
            .areNotAssignableTo(Repository.class)
            .should()
            .dependOnClassesThat()
            .areAssignableTo(Repository.class)
            .because("business logic and transactions live in services");

    @ArchTest
    static final ArchRule servicesDoNotDependOnTheWebLayer = noClasses()
            .that()
            .areAnnotatedWith(Service.class)
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("org.springframework.web..", "jakarta.servlet..")
            .orShould()
            .dependOnClassesThat()
            .areAnnotatedWith(RestController.class)
            .because("services must not know about HTTP");

    @ArchTest
    static final ArchRule dataAccessOnlyInRepositories = noClasses()
            .that()
            .haveSimpleNameNotEndingWith("Repository")
            .and()
            .haveSimpleNameNotEndingWith("RepositoryImpl")
            .should()
            .dependOnClassesThat()
            .areAssignableTo(EntityManager.class)
            .orShould()
            .dependOnClassesThat()
            .areAssignableTo(JdbcTemplate.class)
            .orShould()
            .dependOnClassesThat()
            .areAssignableTo(NamedParameterJdbcTemplate.class)
            .orShould()
            .dependOnClassesThat()
            .areAssignableTo(JdbcClient.class)
            .because("SQL and queries live only in repositories");

    @ArchTest
    static final ArchRule commonDoesNotDependOnFeatures = noClasses()
            .that()
            .resideInAPackage("com.twitterclone.common..")
            .should()
            .dependOnClassesThat(
                    resideInAPackage("com.twitterclone..").and(not(resideInAPackage("com.twitterclone.common.."))))
            .because("common holds cross-cutting code that every feature can use");

    @ArchTest
    static final ArchRule featuresAreFreeOfCycles =
            slices().matching("com.twitterclone.(*)..").should().beFreeOfCycles();
}
