# Changelog

**English** | [简体中文](CHANGELOG.zh-CN.md)

This file records all notable changes to FastDDD, following the [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) format;
versioning follows [Semantic Versioning](https://semver.org/).

For the full version baselines and compatibility lines see [docs/COMPATIBILITY_MATRIX.md](docs/COMPATIBILITY_MATRIX.md);
for business-system upgrade steps see [docs/UPGRADE_GUIDE.md](docs/UPGRADE_GUIDE.md).

---

## [Unreleased]

### Fixed

- **Default logging back to Spring Boot's console format** (`fast-ddd-web`, `fast-ddd-monitor`): both modules shipped a `logback-spring.xml` in their jar, and an application without a logging configuration of its own had it loaded by Spring Boot. The console printed JSON, a hardcoded log file `logs/fast-ddd-web.log` was written, and the application's `logging.file.name`, `logging.pattern.console`, `logging.structured.format.*` and `logging.logback.rollingpolicy.*` had no effect. The jars no longer carry a logging configuration that Spring Boot loads on its own; applications log by Spring Boot's defaults.
- **The ELK template logged nothing without an active profile** (`fast-ddd-monitor`): the root logger of `logback-elk.xml` was defined only in the `dev`, `test` and `prod` profile blocks, so with no profile or a profile with another name the application logged nothing at all. Everything except `test` and `prod` now logs the development way (console and files).
- **Slow queries never reached `logs/slow-query.log`** (`fast-ddd-monitor`): slow queries were logged by the recorder's own logger like any other SQL, so the slow query file wired up in the ELK template stayed empty. Slow queries are now logged by a logger named `SLOW_QUERY`.

### Changed

- Projects that need JSON logs configure it after upgrading, one of:
  - `logging.structured.format.console: logstash` (or `ecs`), Spring Boot's built-in structured logging.
  - `logging.config: classpath:logback-elk.xml` (requires `fast-ddd-monitor`), which writes SQL monitoring logs and slow query logs as separate JSON files.
- The logger of slow query logs changed from `com.gallop.fastddd.monitor.sql.SqlMonitoringExecutionRecorder` to `SLOW_QUERY`. Projects that filter or alert on the logger name have to follow.
- A project whose own `logback-spring.xml` uses `LogstashEncoder`, and received `logstash-logback-encoder` through `fast-ddd-web` so far, has to declare the dependency itself (its version is managed by `fastddd-bom`).

## [1.1.4] - 2026-12-09

### Fixed

- **Interface documentation blank or answering 500** (`fast-ddd-web`, `fast-ddd-security-starter`): several causes, all fixed.
  - With `knife4j.enable=true`, `/v3/api-docs` and every group answered 500 (`NoSuchMethodError … getGroupConfigs()`). knife4j 4.5.0's `Knife4jOpenApiCustomizer` is compiled against springdoc 2.3 and does not find the method under springdoc 2.8. It is replaced by an equivalent class written against springdoc 2.8 in the framework, with the same features (`x-setting`, `x-markdownFiles`, `@ApiSupport` ordering), however the knife4j bean is registered.
  - With the security module on the default whitelist, the knife4j page was blank: `/webjars/**` was missing from the default whitelist, so the scripts and styles the page references answered 401 (#9).
  - `/v3/api-docs/**` was written as a base64 string (knife4j showed an empty shell and "文档请求异常"), or wrapped into `{code,message,data}` by the response wrapper (#9).
  - With swagger-ui switched off and only the knife4j page left, the page reported "Knife4j文档请求异常": the `swagger-config` endpoint the page needs is provided again.
- **The framework's own documentation switches had no effect** (`fast-ddd-web`): `fastddd.web.openapi.enabled`, `fastddd.web.knife4j.enabled`, `.enhance`, `.production`, `.basic.*` and `.setting.*` now take effect. With the documentation off, `/v3/api-docs/**`, `/swagger-ui/**` and `/doc.html` answer 404 (before: still reachable; 500 when switched off with the native properties).
- **The knife4j page downloaded its static files on every open** (`fast-ddd-web`): the scripts, styles, fonts and images the page references are cached by the browser for 7 days; `/doc.html` itself is not cached. Before, the tabs on the right stayed blank when an endpoint was clicked while the backend was restarting.
- **Interface documentation answered 500 in projects without the security module** (`fast-ddd-web`): the global exception handler no longer references Spring Security classes.
- **The project's own endpoints were missing from the built-in groups** (`fast-ddd-web`): the `business-api` group now also includes the endpoints under `/api/**`.
- **Endpoints returning `String` answered 500** (`fast-ddd-web`): with response wrapping on, a client asking for `Accept: text/plain` and similar types got 500; the raw string is returned now.
- **Misleading error when `JWT_SECRET` is not set** (`fast-ddd-security-starter`): the error said the key was shorter than 64 bytes; it now names the variable that was not resolved.
- **Documentation**: the integration guide and the reference manuals state that `fastddd.security.http.permit-all-paths` replaces the default whitelist as a whole, and the example no longer omits the default paths; the `fastddd-maven-plugin` version is corrected to 1.0.7 and the `generate-code` example passes `driverClassName`.

### Changed

- The default whitelist now includes `/webjars/**`.
- The byte converter (`ByteArrayHttpMessageConverter`) is first again: endpoints returning `byte[]` are no longer serialized as base64 strings; other output is unchanged.
- `@RequestBody byte[]` is no longer decoded through Jackson under `Content-Type: application/json`; the raw request body is passed on. Before, the body had to be a JSON string holding base64, otherwise the endpoint answered 500.
- Response wrapping no longer handles `byte[]` and the interface documentation (`/v3/api-docs/**`, `swagger-config`).
- With response wrapping on, an endpoint returning `String` that is asked for `text/plain`, `text/html`, `+json` and similar types returns the raw string (before: 500); with `Accept: application/json` the envelope is still returned.
- The `business-api` group now also includes `/api/**` and excludes the framework's own authentication endpoints; `/api/**` endpoints shipped inside dependencies appear in this group too.
- Start-up fails when `fastddd.security.jwt.secret` still contains an unresolved `${…}` placeholder; the error names the variable that is not set.
- `GlobalExceptionHandler.rethrowSecurityExceptions` is `@Deprecated` and is no longer an exception-handler method.
- Projects that configure `fastddd.security.http.permit-all-paths` themselves still replace the whitelist as a whole; the documentation paths have to be listed there.
- Documentation switches that had no effect before now work: `fastddd.web.openapi.enabled`, `fastddd.web.knife4j.enabled`, `.enhance`, `.production`, `.basic.*`, `.setting.*`. Check your configuration for these properties before upgrading.
- With the documentation off, `/v3/api-docs/**`, `/swagger-ui/**` and `/doc.html` all answer 404 (before: some stayed reachable; switching them off with the native properties answered 500).
- Contradictory configuration fails start-up, and the message lists every problem at once. Configurations that used to start and fail now: the same switch written twice with different values; a switch value other than `true`/`false` (`yes`, `on`, `1`); an interface language other than `zh-CN` or `en-US`; basic authentication on without user name and password; enhancement explicitly off while production masking, basic authentication or UI settings are configured.
- Production masking, basic authentication or UI settings switch the knife4j enhancement on automatically; `knife4j.enable: true` is no longer needed for them.
- The `openapi` profile no longer defines the groups twice; `business-api` follows the framework's definition. The defaults of `Knife4jProperties` now match the actual behaviour: with nothing configured the enhancement is off and the UI settings are knife4j's own defaults.
- The knife4j page's static files are cached by the browser for 7 days; `/doc.html` is not cached. Pages that were already open before the upgrade have to be reloaded once.
- The server address is only written into the documentation when `fastddd.web.openapi.server.url` is configured (before: `http://localhost:8080` was written even when unset).

### Compatibility

- BOM artifact set unchanged (18 artifacts, `FrameworkBomAllowlistTest`-guarded); platform baseline unchanged (Java 21 / Spring Boot 3.5.16, springdoc 2.8.17, knife4j 4.5.0), five managed dependencies move to fixed versions (see Security). No configuration property was renamed or removed.
- Upgrade: change the BOM version from `1.1.3` to `1.1.4`. Check your configuration first; see the "1.1.4 patch note" in `docs/UPGRADE_GUIDE.md`.

### Security

- Dependencies with known vulnerabilities move to the lowest version that fixes every CVE reported for it (source: an OWASP Dependency-Check scan of 1.1.3): Netty 4.1.135.Final → 4.1.138.Final, Jackson 2.21.4 → 2.21.5, Log4j2 2.24.3 → 2.25.5, Commons Lang 3.17.0 → 3.18.0, Hutool 5.8.34 → 5.8.40.
- Projects with parent = `spring-boot-starter-parent`: add `<commons-lang3.version>3.18.0</commons-lang3.version>` to `pom.xml`, next to `<tomcat.version>`. Netty, Jackson and Log4j2 arrive through `fastddd-bom`; there is nothing to declare for them. Projects that only import `fastddd-bom` need no change. See "Security-Fix Version Properties" in `docs/UPGRADE_GUIDE.md`.

## [1.1.3] - 2026-10-27

### Added

- **AI structured-interview prompt contract (v3d keys + interview templates)** (`fast-ddd-ai-spring-boot-starter`): the analysis and refine prompts now recognize the additive `interview`/`clarifications` keys — the refine retention sentence covers both (preserved verbatim unless the user instruction explicitly changes them), and the skeleton checklist lists them as optional item 8 (kept as-is when present in the input, never fabricated); the analyze prompt gains an optional clarifications-context section where clarified facts take precedence over ambiguous PRD wording. A new template pair `ddd-interview-system`/`ddd-interview-user` drives the multi-round structured interview: a strict two-form output contract — form 1 emits the next clarification questions (`question`/`expects` with the controlled values `text`/`select`/`multi`, optional `options`; at most 5 per round, no repeated questions), form 2 emits the complete ten-key proposal (schema sample byte-identical to the analyze template); mixing the two forms is forbidden and an empty questions array must not be emitted when clarification is already sufficient. Additive only: `content_schema` stays `v1`, no key removed, canonical key order appends the two keys after the existing ten.

### Compatibility

- BOM artifact set unchanged (18 artifacts, `FrameworkBomAllowlistTest`-guarded). Zero migration; dependency baseline unchanged (Java 21 / Spring Boot 3.5.16). The Studio consumption chain (interview wizard step, proposal regeneration from clarifications) lands with the Studio-side release train.

## [1.1.2] - 2026-10-26

### Added

- **AI behavior-view prompt contract (v3c keys)** (`fast-ddd-ai-spring-boot-starter`): the analyze system prompt now demonstrates the four behavior-face keys in its JSON schema sample — `commands` (`name`/`aggregateName`/`description`), `events` (`name`/`aggregateName`/`description`), `policies` (`triggerEvent`/`reactionCommand`/`description`) and `behaviors` (scenarios with `name`/`kind` `SEQUENCE`|`PROCESS` and `steps`: `from`/`to`/`label`/`messageKind` for sequence messages, label-only steps for process flows); the refine prompt retention sentence now covers all four keys (preserved verbatim unless the user instruction explicitly changes them); the skeleton prompt lists them as optional checklist item 7 (emit only when identifiable from the PRD). Additive only: `content_schema` stays `v1`, no key removed, canonical key order appends the four keys after the existing six.

### Compatibility

- BOM artifact set unchanged (18 artifacts, `FrameworkBomAllowlistTest`-guarded). Zero migration; dependency baseline unchanged (Java 21 / Spring Boot 3.5.16). The Studio consumption chain (typed columns, behavior view with sequence/process sub-views, PlantUML export) lands with the Studio-side release train.

## [1.1.1] - 2026-10-25

### Fixed

- **Audit-log masking hardening** (`fast-ddd-security-starter`): `AuditLogAspect.maskSensitiveJson` now matches sensitive keys by suffix family (`[A-Za-z0-9_]*(?:[pP]assword|[sS]ecret|[tT]oken)`) — compound keys such as `oldPassword`/`newPassword`/`clientSecret` that the previous five exact keys missed are covered — and masks escaped values as a whole (no early truncation on `\"`, which previously leaked tail plaintext and split the product JSON). Protects framework direct consumers writing audit params; Studio-side was already fully sealed (`logParams=false` + `WRITE_ONLY` payloads).

### Added

- **AI context-map prompt contract (v3b keys)** (`fast-ddd-ai-spring-boot-starter`): the analyze system prompt now demonstrates `contextRelationships` (`from`/`to`/`pattern`/`description`) between bounded contexts and `aggregates[].contexts` in its JSON schema sample; the refine prompt carries an explicit retention sentence (these keys are preserved verbatim unless the user instruction explicitly changes them); the skeleton prompt lists `contextRelationships` in its output checklist. Additive only: `boundedContexts` stays a flat string list, `content_schema` stays `v1`, no key is removed. The Studio consumption chain (typed columns, ER-map view, PlantUML grouping) lands with the Studio-side release train.

### Compatibility

- BOM artifact set unchanged (18 artifacts, `FrameworkBomAllowlistTest`-guarded). Zero migration; dependency baseline unchanged (Java 21 / Spring Boot 3.5.16).

## [1.1.0] - 2026-10-24

### Added

- **Optional identity capability — Feishu integration** (four new modules managed by `fastddd-bom`: `fast-ddd-identity-core`, `fast-ddd-identity-reference-pg`, `fast-ddd-identity-spring-boot-starter`, `fast-ddd-identity-feishu`): login (authorization-code flow with state/browser binding), worker tokens, directory mirror & incremental sync, and an audit actor bridge. Wholly gated by `fastddd.identity.enabled` (default **off**) — a consumer that imports no `fast-ddd-identity-*` dependency sees zero behavior change relative to 1.0.0 (compatibility note in [docs/COMPATIBILITY_MATRIX.md](docs/COMPATIBILITY_MATRIX.md)).
- **Security-starter identity bridge** (`fast-ddd-security-starter`): optional `AuditActorProvider`, `LocalAuthConfigurationGuard`, and audit-log aspect/entity extension points — active only when the identity modules are present.
- **AI field-design prompt contract: `defaultValue`** (`fast-ddd-ai-spring-boot-starter`): `ddd-fields-user.txt` now demonstrates and mandates a `defaultValue` key for fields carrying a business default (omitted otherwise — never `null`), completing the Studio consumption chain (projection → entity `default_value` → DDL `DEFAULT` in PostgreSQL/Oracle/MySQL/H2).
- **Consumer-tests coverage**: `identity-*` and `security-*` invoker scenarios (directory, directory-sync, directory-feishu, feishu-login, host-security, session-postgres, worker, disabled; local-auth-off, minimal, nodb, custom-config, with-database) plus `bom-revision-isolation`.
- **TCK harness artifacts** (`fast-ddd-identity-core`): a `test-jar` classifier is produced in source-build reactors for TCK dogfood; it is intentionally **not** part of the published GA artifact set (288-file candidate form preserved).

### Compatibility

- The BOM manages 18 artifacts (14 core + 4 identity); `FrameworkBomAllowlistTest` guards the set.
- Core runtime lineage: 13 modules are byte-identical to v1.0.2 in `src/main`; `fast-ddd-security-starter` carries only the 5-file identity bridge face (W2-era, covered by the M2 gates). Pre-1.1.0 consumers see no core behavior change.

### Migration

- Identity adopters: the reference PG adapter requires host-owned schema migrations V1–V3 (+ V4 directory increment) and, optionally, `V1__sys_audit_log_actor_columns`; see the module configuration metadata and javadoc.

## [1.0.2] - 2026-10-12

### Added

- **TableMetadata semantic expansion (additive-nullable)** (`fast-ddd-common`): three new nullable `String` columns — `aggregateName`, `dddRole`, `relationsSummary` — with no initializers, so pre-1.0.2 JSON payloads deserialize with the three columns left `null` (locked by `TableMetadataJsonCompatibilityTest`). Downstream codegen templates consume them as semantic annotations and must keep `<#if x?? && x>` / `${x!''}` guarded forms — unguarded interpolation throws on pre-1.0.2 jars. Content is additive at semver-minor volume carried on the patch slot per the single-1.0.2-from-trunk release decision — a disclosed deviation from the matrix's "PATCH = bug fixes only" wording.

### Fixed

- **`ddd-refine-user.txt` prompt contract** (`fast-ddd-ai-spring-boot-starter`): the "(skeleton, no field details)" heading and the blanket "no need to output the fields array" rule conflicted with the actual full-payload input and with consumers that require hand-edited field definitions to be preserved in the output JSON (Studio's manual-changes appendix). Wording now states the general rule and explicitly carves out hand-edited fields.

## [1.0.1] - 2026-10-05

### Fixed

- **Audit success semantics for failed business requests** (`fast-ddd-security-starter`, behavior change — read before upgrading): the `@AuditLog` aspect now judges the audited method's return envelope after a normal return. A returned `ApiResponse` — directly or as the body of a one-layer `ResponseEntity` wrapper — with `code != 200` (per `ApiResponse#isSuccess()`'s hard 200 check; `null` code counts as failure) is recorded as `success = 0`, and the envelope message is carried into `error_message` when non-blank. Previously the aspect set `success = true` unconditionally after a normal return, so controllers that catch business exceptions and translate them into failure envelopes (HTTP 200/400 returned normally, no exception thrown) were **always audited as successes** — most visibly, failed logins on the framework's built-in `/api/auth/login` endpoint.
  - Judgment boundary: only the two explicit envelope shapes above are judged. Non-envelope returns (raw DTOs, `String`), `ResponseEntity` bodies that are `null` or not an `ApiResponse`, and async return types whose eventual result is not settled at aspect time keep the legacy `success = true`.
  - The guard never affects the audited request path: any failure inside the guard (including envelope subclasses overriding `isFailure()`/`getMessage()` to throw) falls back to legacy `success = true` with a debug log; and when `fast-ddd-web` is absent from the consumer classpath (optional dependency) the guard stays dormant.
  - **Rollback switch**: set `fastddd.security.audit.result-judging.enabled=false` to restore 1.0.0 always-success semantics (default `true`). The key is matched by `@Value` with no relaxed binding — use the exact kebab-case literal above; camelCase variants silently fall back to the default.

## [1.0.0] - 2026-09-13

First official release baseline: **JDK 21 + Spring Boot 3.5.16**.
This version was driven by UPG-000 through UPG-010 of `JDK21_SPRING_BOOT_3_5_UPGRADE_PLAN.md`,
as a deterministic upgrade from the JDK 17 / Boot 3.4.5 development snapshot.

> **Re-issue note (2026-09-13, Owner decision).** The internal delivery of 1.0.0 from 2026-09-10
> was withdrawn and re-issued in the same version slot: pre-verification confirmed the old artifacts
> had no consumers (both pilot projects consume `com.gallop.fastddd:1.0.0-jdk21-rc1`, not this GA),
> were never deployed, and were never delivered externally. The old tag objects, target commits and
> artifact bytes are archived with SHA-256 fingerprints under
> `.fastddd-releases/internal-v1.0.0-r2/evidence/withdrawn-internal-v1.0.0/`; the old internal
> release repo is isolated and marked withdrawn. The "Re-issued additions" subsection below lists
> what the re-issued bits add over the withdrawn bits — documentation and registration changes
> only, **no runtime code changes**.

### Re-issued additions (2026-09-13, vs the withdrawn 2026-09-10 bits)

- **Added — documentation internationalization (L2)**: the root `README.md` became the English master with a new `README.zh-CN.md` mirror; P0/P1 batch — 17 reference documents received `*.zh-CN.md` counterparts (guides, API reference, compatibility matrix, upgrade documentation).
- **Changed — governance archive relocation**: 30 internal governance / evolution documents moved out of the repository to the out-of-repo private archive `fastddd-docs-internal`; references in retained documents fixed (docs index, compatibility matrix, upgrade entry, ID-migration guide, Jackson configuration, ADR-007). The repository now carries Community-safe content only.
- **Changed — release-status documentation** synchronized for the GA 1.0.0 coordinates: migration guide and version literals finalized.
- **Changed — version registrations unified on `1.0.0`** (Owner decision 2026-09-13): the unpublished `1.0.0-jdk21` version plan is abandoned; the root and `fastddd-bom` default `revision` return to `1.0.0-SNAPSHOT` and the consumer-tests IT defaults follow. Historical rc1 records unchanged.
- **Fixed — English canon** translation finalization plus adversarial-review remediation across the documentation set.
- **Fixed — `Outbox` MySQL test javadoc**: removed a machine-local JDK path (desensitization).

### Added

- **CI-friendly version governance**: the `${revision}` property is the single version entry of the reactor, driving all 27 module versions uniformly; combined with `flatten-maven-plugin` (`resolveCiFriendliesOnly`), `${revision}` is resolved to a literal in published POMs — satisfying both "versions enter the reactor through one property only" and "published POM versions are already resolved".
- **`fastddd-bom` unified dependency-contract module**: business projects simply `import` this BOM to get consistent versions of all FastDDD modules and the recommended third-party dependencies, without declaring versions themselves. The BOM is a standalone POM; its published artifact is self-contained (no environment-property leakage).
- **Maven Enforcer build gates**: `requireJavaVersion[21,)`, `requireMavenVersion[3.9.0,4.0.0)`, `requirePluginVersions` (all plugin versions explicit), `banDuplicatePomDependencyVersions`.
- **JDK 21 compile baseline**: root pom `java.version=21` + `maven.compiler.release`; artifacts are class major version 65.
- **Spring Boot 3.5.16 + deterministic dependency alignment**: Spring AI 1.1.8, SpringDoc 2.8.17, Knife4j 4.5.0, MyBatis-Plus 3.5.12, MyBatis-Spring 3.0.4, Druid `druid-spring-boot-3-starter` 1.2.28, mysql-connector-j 9.7.0, Micrometer 1.15.12 (eliminating legacy version splits), Jackson 2.21.x (Boot-managed).
- **PMD 7**: `maven-pmd-plugin` upgraded to 3.24.0 (PMD 7.3.0), supporting `targetJdk=21`.
- **Maven Wrapper**: `./mvnw` pins Maven 3.9.5, unifying CI and local Maven versions.
- **Docker JDK 21**: build stage `maven:3.9.9-eclipse-temurin-21`, runtime stage `eclipse-temurin:21-jre-alpine`.
- **Version-governance documentation**: added `docs/COMPATIBILITY_MATRIX.md`, `docs/UPGRADE_GUIDE.md`, `docs/RELEASE_CHECKLIST.md`.

### Changed

- Spring Boot 3.4.5 → **3.5.16**; JDK 17 → **JDK 21** (compile and runtime).
- Druid coordinate migration: `druid-spring-boot-starter` (Boot 2 coordinate) → **`druid-spring-boot-3-starter`** (4 references).
- MySQL driver migration: `mysql:mysql-connector-java` → **`com.mysql:mysql-connector-j`** 9.7.0 (6 references).
- Removed hand-managed version properties (mysql-connector / micrometer / lombok / freemarker / junit / testcontainers), delegating uniformly to Spring Boot BOM management and eliminating version splits.
- `application-dev.yml`: fixed a duplicated top-level `fastddd:` key (Boot 3.5 SnakeYAML strict parsing rejects duplicate keys).

### Fixed

- **B-01**: `PerformanceIntegrationTest.testBatchInsertPerformance` failed because "logical delete → re-insert of the same username" hit the `username` UNIQUE constraint; switched to a physical `DELETE` via an injected `JdbcTemplate`. Full gate: 356 tests / 0 failures.
- Pre-existing `<relativePath>` error in `fast-ddd-examples/pom.xml` (`../../pom.xml` → `../pom.xml`).
- Cleaned up two invalid `<includeStackTrace>` attributes in `fast-ddd-web/logback-spring.xml` that were ignored by logstash-encoder.

### Known Limitations / carried over (not blocking 1.0.0)

- **CI runner not deployed**: the remote is an internal Gitea instance; `.github/workflows/*.yml` are declarative files with no runner executing them; the JDK 21 / wrapper / `./mvnw` / PMD 7 changes form an "effective once CI is ready" baseline, to be verified after a runner is deployed.
- **`checkstyle.xml` rules file missing**: `configLocation=checkstyle.xml` but the repository has no such file; the code-quality step runs with `continue-on-error` tolerance; adding the rules file is a separate task.
- **External-infrastructure runtime smoke tests pending**: Redis, Elasticsearch, RocketMQ distributed chains, and Docker build/startup health checks had no corresponding runtimes on the dev machine — only compile/context-level verification; smoke tests to be added once the deployment environment or Docker is ready.
- **`SecurityIntegrationTest` class-level `@Disabled`**: self-referencing `@SpringBootTest(classes=itself)` context-loading problem; pre-existing test debt (not introduced by this upgrade, not added to pass the gate).
- **Mockito self-attach warning**: inline mock self-attachment under JDK 21 (all green, coverage normal); coexistence of an explicit mockito agent with the JaCoCo argLine is deferred to the JDK 25+ migration.
- **BOM and root pom dependency lists duplicated**: to reduce reactor-resolution risk this time, the root pom's `<dependencyManagement>` stayed unchanged and the BOM mirrors the list independently. Registered as known technical debt; from 1.0.1 the root pom converges by importing the BOM (with separate reactor-resolution verification).

### 1.0.1 roadmap (registered must-do items)

- **Binary-compatibility checks (japicmp / Revapi)**: 1.0.0 has no GA baseline jar, so japicmp has no baseline to compare against; after the first GA baseline is established, every release from 1.0.1 on gets an API-compatibility check.
- **Root pom delegates to the BOM**: the root pom's `<dependencyManagement>` switches to `import` `fastddd-bom`, achieving a single source of dependency versions.
- **Generation templates switch to the BOM**: archetype-resources / FreeMarker generation templates import `fastddd-bom` by default, giving generated business projects the unified dependency contract out of the box.

---

## Pre-upgrade development snapshot (archived, unmaintained)

| Item | Value |
|----|----|
| Java | 17 |
| Spring Boot | 3.4.5 |
| FastDDD version string | `1.0.0-SNAPSHOT` |
| Status | archived as Git tag `baseline/jdk17-boot3.4.5` only, no longer maintained |

> This snapshot carries no external compatibility-line commitment. All business systems in development should upgrade to the JDK 21 / Boot 3.5.16 baseline together with 1.0.0
> (see [docs/UPGRADE_GUIDE.md](docs/UPGRADE_GUIDE.md) and UPG-011).
