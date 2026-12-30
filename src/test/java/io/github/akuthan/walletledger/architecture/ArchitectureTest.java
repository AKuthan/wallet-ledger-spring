package io.github.akuthan.walletledger.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.beans.factory.annotation.Autowired;

/** Enforces the hexagonal layout: dependencies point inwards only. */
@AnalyzeClasses(
    packages = "io.github.akuthan.walletledger",
    importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

  @ArchTest
  static final ArchRule domainIsFrameworkFree =
      noClasses()
          .that()
          .resideInAPackage("..domain..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "org.springframework..",
              "jakarta.persistence..",
              "org.hibernate..",
              "com.fasterxml.jackson..",
              "org.apache.kafka..");

  @ArchTest
  static final ArchRule domainDependsOnNothingElseInTheApplication =
      noClasses()
          .that()
          .resideInAPackage("..domain..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage("..application..", "..adapters..", "..config..");

  @ArchTest
  static final ArchRule applicationDoesNotKnowAdaptersOrConfiguration =
      noClasses()
          .that()
          .resideInAPackage("..application..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage("..adapters..", "..config..");

  @ArchTest
  static final ArchRule applicationDoesNotUseInfrastructureLibraries =
      noClasses()
          .that()
          .resideInAPackage("..application..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "jakarta.persistence..",
              "org.hibernate..",
              "org.apache.kafka..",
              "org.springframework.kafka..",
              "org.springframework.data.redis..",
              "org.springframework.web..",
              "jakarta.servlet..");

  @ArchTest
  static final ArchRule adaptersAreIndependentOfEachOther =
      slices().matching("..adapters.(*)..").should().notDependOnEachOther();

  @ArchTest
  static final ArchRule persistenceTechnologyStaysInThePersistenceAdapter =
      noClasses()
          .that()
          .resideOutsideOfPackage("..adapters.persistence..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage("jakarta.persistence..", "org.hibernate..");

  @ArchTest
  static final ArchRule inboundPortsAreInterfaces =
      classes()
          .that()
          .resideInAPackage("..application.port..")
          .and()
          .haveSimpleNameNotEndingWith("Command")
          .should()
          .beInterfaces();

  @ArchTest
  static final ArchRule noFieldInjection = noFields().should().beAnnotatedWith(Autowired.class);
}
