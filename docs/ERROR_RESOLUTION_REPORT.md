# FreshBulk – Error Resolution Report

**Date:** 2026-12-23  
**Workspace:** `D:\Whole Sale Vegetables\Arun Wholesale Mandi`

---

## 1. Fixes Applied by File

| File | Resolution Applied |
|---|---|
| `backend/pom.xml` | Added `spring-boot-starter-flyway` (required in Spring Boot `4.0.0` for `FlywayAutoConfiguration` and `spring.flyway.*`), added `spring-boot-configuration-processor` (`optional`), pinned `<version>${lombok.version}</version>` and `<version>${project.parent.version}</version>` inside `maven-compiler-plugin` `<annotationProcessorPaths>`, enabled `<parameters>true</parameters>`, and replaced standalone `flyway-core` declaration cleanly (pulled via starter). |
| `backend/.mvn/settings.xml` & `backend/.mvn/maven.config` | Added project-scoped Maven settings redirecting `flyway-community-db-support` metadata requests to Maven Central (`https://repo.maven.apache.org/maven2`), eliminating the GitHub Packages HTTP `401` warning without hardcoding tokens or editing global `~/.m2/settings.xml`. |
| `backend/src/main/resources/META-INF/additional-spring-configuration-metadata.json` | Documented custom `app.version`, `app.cors.allowed-origins`, `app.swagger.enabled`, `app.seed.dev-data`, and `app.super-admin.*` properties for VS Code Spring Boot Language Server. |
| `backend/src/main/resources/application.yml` | Removed redundant `spring.jpa.properties.hibernate.dialect` (Hibernate `7.1.8.Final` auto-detects `MySQLDialect`) and removed IntelliJ-only `#noinspection SpringBootApplicationProperties` comments. |
| `backend/src/main/java/com/freshbulk/service/AddressService.java` | Fixed `applyFields()` to trim and persist `req.getRecipientName()` and optional `req.getDistrict()`. |
| `backend/src/main/java/com/freshbulk/config/SecurityConfig.java` | Removed redundant `@Bean AuthenticationProvider` so Spring Security auto-configures `DaoAuthenticationProvider` using `CustomUserDetailsService` and `Sha256PreHashingBCryptPasswordEncoder(12)`, eliminating the startup `InitializeUserDetailsBeanManagerConfigurer` warning. |
| `AccountNotApprovedException.java`, `BadRequestException.java`, `DuplicateResourceException.java`, `InvalidTokenException.java`, `RateLimitExceededException.java`, `ResourceNotFoundException.java`, `UserRoleId.java`, `CustomUserDetails.java` | Added `private static final long serialVersionUID = 1L;`. |
| `backend/src/test/java/com/freshbulk/Phase3AuthAndSecurityTest.java` | Updated two deprecated Jackson 3 `JsonNode.asText()` calls to `asString()`, and added `customerAddressCrudPersistsRecipientNameDefaultAndIndianPin()` to verify `AddressService`. |
| `.vscode/settings.json` | Configured `"java.jdt.ls.java.home"` and `"java.configuration.runtimes"` (`JavaSE-21`) pointing explicitly to observed `C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot`, enabled `"java.jdt.ls.lombokSupport.enabled": true`, `"java.import.maven.enabled": true`, `"java.import.gradle.enabled": false`, `"spring-boot.ls.java.home"`, and switched `"java.compile.nullAnalysis.mode"` from `"automatic"` to `"interactive"`. |
| `scripts/start-backend.ps1`, `scripts/start-frontend.ps1`, `scripts/check-health.ps1`, `scripts/check-environment.ps1` | Added pre-flight port `8080` / `5173` conflict inspection, quoted `.env` value trimming, Java/Node/MySQL checks, and live API health checks without printing secrets. |

---

## 2. Manual VS Code Action Required for Conflicting Extension

`code --list-extensions` showed **both** `oracle.oracle-java@27.0.1` and `redhat.java@1.59.0` (`vscjava.vscode-java-pack@0.31.2`) installed simultaneously. Running Oracle's NetBeans Java extension alongside Red Hat Java causes duplicate indexing and unresolved Lombok diagnostics.

To clear cached stale errors in VS Code:
1. Disable (or uninstall) **`oracle.oracle-java`** for this workspace so only **Extension Pack for Java (`vscjava.vscode-java-pack` / `redhat.java`)** handles Java indexing.
2. Open Command Palette (`Ctrl+Shift+P`) and run:
   - `Java: Clean Java Language Server Workspace` -> **Restart and Delete**
   - After reload completes, run `Maven: Reload All Projects` (or `Java: Import Java Projects into Workspace`) and allow indexing to finish.
