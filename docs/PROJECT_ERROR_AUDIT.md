# FreshBulk / Arun Wholesale Mandi – Project Error Audit

**Audit Date:** 2026-12-23  
**Workspace:** `D:\Whole Sale Vegetables\Arun Wholesale Mandi`  
**Stack:** Java 21 LTS (`21.0.13.1`), Spring Boot `4.0.0`, Maven Wrapper `3.10.2`, Lombok `1.18.42`, Flyway `11.14.1`, MySQL `8.0.46` (`freshbulk_db`), React `19.1.0`, Vite `7.3.8`, Tailwind CSS `v4.1.4`

---

## 1. Initial Symptom Summary

The user observed **2,000+ VS Code Problems** (approx. `1,000+` errors and `806` warnings), red underlines in `AddressService.java`, `CorsConfig.java`, `JwtProperties.java`, `MailConfig.java`, `SecurityConfig.java`, `ForbiddenActionException.java`, `AccountNotApprovedException.java`, `application*.yml`, and `pom.xml`, plus:
- Unresolved Lombok method errors (`req.getCountry()`, `req.getPostalCode()`, `req.isDefault()`, `address.setUser(user)`, `address.setDefault(makeDefault)`)
- Maven metadata warning: `Could not transfer metadata from flyway-community-db-support: HTTP Status 401`
- Intermittent backend runtime symptoms (`Port 8080 was already in use`, `Unable to reach the FreshBulk backend server. Please verify the API is running.`)

---

## 2. Classification of Diagnostics & Root Causes

| Category | Findings | Genuine vs. IDE / Config Root Cause |
|---|---|---|
| **1. Java Compilation Errors** | `0` compiler errors in `javac 21.0.13.1` across all `189` main + `8` test files (`mvnw clean compile` exited `0`). | All `1,000+` red underlines in `AddressService.java` and sibling classes were **VS Code language-server diagnostics**, not `javac` errors. |
| **2. Lombok Annotation Processing** | `pom.xml` `<annotationProcessorPaths>` omitted explicit `<version>${lombok.version}</version>`; VS Code lacked explicit JDK 21 runtime / Lombok / Maven settings AND had **conflicting Java extensions** installed (`oracle.oracle-java@27.0.1` alongside `redhat.java@1.59.0` / `vscjava.vscode-java-pack@0.31.2`) on a machine with JDK 21, JDK 25, and JDK 27. | Dual root cause: conflicting Java language servers (`oracle.oracle-java` vs `redhat.java`) + missing explicit `java.jdt.ls.java.home` / `java.configuration.runtimes` / `java.jdt.ls.lombokSupport.enabled` + missing `<version>${lombok.version}</version>` in `pom.xml` `<annotationProcessorPaths>`. |
| **3. Spring Boot 4 / Flyway Dependency Gap** | `pom.xml` (on Spring Boot `4.0.0`) included `flyway-core` and `flyway-mysql` directly, **missing `spring-boot-starter-flyway`** (Spring Boot 4 modularized Flyway auto-configuration & `spring.flyway.*` metadata into `spring-boot-starter-flyway`). | Genuine configuration/dependency bug masked by `#noinspection SpringBootApplicationProperties` in `application.yml`. |
| **4. Flyway HTTP 401 Maven Warning** | Upstream `org.flywaydb:flyway-parent` declares `<repository><id>flyway-community-db-support</id><url>https://maven.pkg.github.com/flyway/flyway-community-db-support</url></repository>`, causing GitHub Packages HTTP `401` on unauthenticated prefix/metadata lookups. | Upstream transitive repository declaration; neutralizable locally via project Maven mirror config. |
| **5. Spring Configuration Metadata & YAML** | `application.yml` contained custom `app.*` properties without `spring-boot-configuration-processor` or `additional-spring-configuration-metadata.json`, redundant `hibernate.dialect: MySQLDialect`, and IntelliJ-only `#noinspection` comments. | IDE / Spring Boot Language Server unknown-property warnings (`806` warning contributors). |
| **6. Null-Analysis & Serializable Warnings** | `.vscode/settings.json` set `"java.compile.nullAnalysis.mode": "automatic"` against Spring Boot 4 / Spring Framework 7 (`@NullMarked` JSpecify annotations), triggering widespread false-positive null warnings; `6` exceptions, `UserRoleId`, and `CustomUserDetails` lacked `serialVersionUID`; `Phase3AuthAndSecurityTest` used deprecated Jackson 3 `JsonNode.asText()`. | Real minor Java fixes (`serialVersionUID`, `.asString()`) + aggressive JDT `automatic` null-analysis mode on Spring Boot 4. |
| **7. Service Bug Caught During Code Audit** | `AddressService.applyFields()` omitted copying `req.getRecipientName()` (and `req.getDistrict()`) into `Address`, even though `Address.recipientName` is `@NotBlank` / `nullable = false`. | Genuine backend bug in `AddressService.java`. |
| **8. Spring Security Startup Warning** | `SecurityConfig` defined `@Bean AuthenticationProvider` alongside `@Service CustomUserDetailsService` + `@Bean PasswordEncoder`, triggering `InitializeUserDetailsBeanManagerConfigurer` startup `WARN`. | Redundant `@Bean AuthenticationProvider` registration. |
| **9. Frontend Lint / Test / Build** | `eslint .` (`0` errors), `vitest` (`15/15`), `vite build` (`0` errors). Local `frontend/.env.local` points cleanly to `http://localhost:8080/api/v1`. | Healthy; no frontend compilation bugs. |
| **10. Port / Startup Workflow** | Earlier `"Unable to reach FreshBulk backend server"` and `"Port 8080 already in use"` occurred when backend wasn't running or when duplicate launches collided without pre-flight port inspection. | Operational / startup-script check gap. |
