# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

**phoss-SMP** is a complete SMP (Service Metadata Publisher) server implementing the Peppol SMP 1.x, OASIS BDXR SMP 1.0, and OASIS BDXR SMP 2.0 specifications. It provides a management GUI and supports three pluggable storage backends: XML (file-based), SQL (MySQL/PostgreSQL/Oracle/DB2/SQLServer), and MongoDB.

Current version: `8.8.1`. License: MPL 2.0 + Apache 2.0.

## Build Commands

```bash
# Full build
mvn clean install

# Skip tests
mvn clean install -DskipTests

# Build a specific module
mvn clean install -pl phoss-smp-webapp-sql

# Run tests (requires database - see below)
mvn test -pl phoss-smp-webapp-sql

# Run a single test class
mvn test -Dtest=ServiceGroupInterfaceTest -pl phoss-smp-webapp-sql

# Run a single test method
mvn test -Dtest=ServiceGroupInterfaceTest#testSpecificMethod -pl phoss-smp-webapp-sql
```

**Requirement:** Java 17+ (v8.0+). Maven 3.6+.

### Test Database Setup

Integration tests require live database services. Start them with Docker before running tests:

```bash
docker compose -f unittest-db-docker-compose.yml up
```

This starts PostgreSQL on port 5432 and MongoDB on port 27017. Test configuration lives in `src/test/resources/test-smp-server-sql.properties` (and equivalent for other backends).

### Local Development with Jetty

Run the SMP directly from the IDE without deploying a WAR:

- XML backend: run `RunInJettySMPSERVER_XML` (in `phoss-smp-webapp-xml`)
- SQL backend: run `RunInJettySMPSERVER_SQL` (in `phoss-smp-webapp-sql`)

Default local URL: `http://localhost:90`. Default credentials: `admin@helger.com` / `password`.

For local configuration overrides, place settings in `private-application.properties` alongside `application.properties` — this file is gitignored and takes precedence, so you avoid modifying the committed defaults.

## Module Architecture

The project follows a layered architecture with a backend strategy pattern:

```
phoss-smp-parent-pom (root)
├── phoss-smp-backend          # Core: interfaces, domain model, REST API logic, config
├── phoss-smp-backend-sql      # SQL persistence (JDBC + Flyway migrations)
├── phoss-smp-backend-mongodb  # MongoDB persistence
├── phoss-smp-backend-xml      # XML file-based persistence
├── phoss-smp-webapp           # Core web layer: servlets, UI pages, REST filters
├── phoss-smp-webapp-sql       # Deployable WAR = webapp + backend-sql
├── phoss-smp-webapp-mongodb   # Deployable WAR = webapp + backend-mongodb
└── phoss-smp-webapp-xml       # Deployable WAR = webapp + backend-xml
```

Only the `phoss-smp-webapp-*` modules produce deployable WAR files. The others are libraries.

If dependent Helger libraries (e.g. `ph-oton`) are at SNAPSHOT versions, build them locally first before building this project.

## Backend Plugin System

Backends are registered via Java `ServiceLoader` SPI. Each backend module contains:
- An `ISMPBackendRegistrarSPI` implementation that registers itself with a string ID (`"sql"`, `"mongodb"`, `"xml"`)
- An `ISMPManagerProvider` implementation that vends all manager instances for that backend

The active backend is selected via `smp.backend` in `application.properties`. All backend-specific manager classes implement interfaces defined in `phoss-smp-backend`.

`ISMPTimestampManager` (8.9.0+, modelled after phase4 `IAS4TimestampManager`) is the single source of the current date and time with millisecond precision: `SMPMetaManager.getTimestampMgr ()`. It is static, so it is also available before `SMPMetaManager` is initialised, and a provider may replace it via `ISMPManagerProvider.createTimestampMgr ()`. All production code uses it instead of `PDTFactory.getCurrent...` (test code may still use `PDTFactory`); new code must do the same.

To implement a **custom backend**, follow the pattern of `phoss-smp-backend-xml`:
1. Create a backend sub-project implementing `ISMPManagerProvider` and `ISMPBackendRegistrarSPI`
2. Create a webapp sub-project that references your backend

### Read-only mode (8.8.0+, issue #592)

Enabled with the configuration property `smp.readonly` (`SMPServerConfiguration.isReadOnly ()`, startup only). `SMPWebAppListener.onTheVeryBeginning` copies it into `SMPMetaManager.setReadOnly (boolean)`, which must happen before `SMPMetaManager.initBackendFromConfiguration ()`; at runtime always query `SMPMetaManager.isReadOnly ()`. `SMPRestFilter` reads the configuration directly in its constructor, so that it never registers writable APIs, even if the filter is created before the listener ran.

Web layer in read-only mode:
- `SMPRestFilter` registers only the public read APIs and the two custom property GETs (which keep their optional authentication). It answers 404 for `/secure`, `/logout`, `/ajax`, and for `/api`, `/go`, `/user`, `/userupload` if no REST API matches.
- `SMPWebAppListener`: empty secure menu, no `CAjax`, no `SMPCommonUI`, no Directory callbacks, no export purge job, no statistics on shutdown, in-memory persistent ID factory (also in the SQL and MongoDB listener subclasses). `SMPSecurity.init` does not create the predefined users, roles and user groups.
- `SMPRendererPublic` shows no administration/logout buttons; `SMPStatusProvider` emits `smp.read-only`; `SMPMongoDBReadyProviderExtensionSPI` checks readability instead of writability.
- `SMPServerRESTTestRule` does not update the SMP settings.

Backend in read-only mode (never modified):
- `SMPMetaManager` validates the system migration `ensure-transport-profiles-128` instead of executing it.
- SQL and MongoDB install `SMPReadOnlyPhotonSecurityManagerFactory`, which wraps the backend factory but uses `SMPReadOnlyAuditManager` (audit items are only logged).
- SQL never runs a Flyway migration. If Flyway is enabled (`smp.flyway.enabled`, default), `FlywayMigrator.checkNoPendingMigrations` fails start-up if `info ().pending ()` is not empty; if Flyway is disabled, nothing is checked. Checksums are not validated, because released scripts were edited later.
- MongoDB skips the XML migrations and validates them instead; all index creation goes through `AbstractManagerMongoDB.createIndexUnlessReadOnly`. `MongoClientProvider.isDBReadable ()` reflects the read preference of the connection string.
- `SMPServerTestRule` does not create the administrator user in read-only mode.
- The XML backend rejects the read-only mode on startup (`SMPManagerProviderXML.beforeInitManagers`).

Any new code that writes to the backend at start-up must respect `SMPMetaManager.isReadOnly ()`.

## Key Domain Concepts

- **ServiceGroup**: A participant (identified by participant ID). The top-level entity.
- **ServiceMetadata / ServiceInformation**: Per-document-type routing info for a ServiceGroup.
- **Redirect**: Pointer to another SMP for a specific document type.
- **BusinessCard**: Extended participant info for the Peppol Directory.
- **TransportProfile**: Supported transport protocols (e.g., `peppol-transport-as4-v2_0`).

Manager interfaces for all entities are in `phoss-smp-backend` under `com.helger.phoss.smp.domain.*`. Implementations live in the respective backend modules.

## REST API

Three API variants are implemented in `phoss-smp-backend/src/main/java/com/helger/phoss/smp/restapi/`:
- `SMPServerAPI` — Peppol SMP 1.x
- `BDXR1ServerAPI` — OASIS BDXR SMP 1.0
- `BDXR2ServerAPI` — OASIS BDXR SMP 2.0

`SMPRestFilter` (in `phoss-smp-webapp`) is mapped to `/*` and dispatches incoming requests to the appropriate API class.

### Endpoints

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| GET | `/{ServiceGroupId}` | No | List document types |
| PUT | `/{ServiceGroupId}` | Yes | Create service group |
| DELETE | `/{ServiceGroupId}` | Yes | Delete service group |
| GET | `/{ServiceGroupId}/services/{DocumentTypeId}` | No | Get endpoints |
| PUT | `/{ServiceGroupId}/services/{DocumentTypeId}` | Yes | Define AP endpoints |
| PUT | `/{ServiceGroupId}/services/{DocumentTypeId}/{ProcessId}` | Yes | Add a single endpoint (keeps existing ones) |
| DELETE | `/{ServiceGroupId}/services/{DocumentTypeId}` | Yes | Delete metadata |
| GET | `/businesscard/{ServiceGroupId}` | No | Get business card |
| PUT | `/businesscard/{ServiceGroupId}` | Yes | Create/update business card |
| DELETE | `/businesscard/{ServiceGroupId}` | Yes | Delete business card |
| GET | `/smp-status/` | No | Health/status JSON (disabled by default) |
| GET | `/smp-ready` | No | Backend-aware readiness: HTTP 200 `{"ready":true}` / HTTP 503 `{"ready":false}` |

`HEAD /{ServiceGroupId}` and `HEAD /{ServiceGroupId}/services/{DocumentTypeId}` (8.9.0+) are only registered in `SMPRestFilter` if an HTTP caching header is enabled (`SMPRestHttpCacheHelper.isAnyHttpCachingEnabled`). The HEAD executors only use `getSMPServiceGroupLastModification`, `containsSMPRedirect` and `containsSMPServiceInformationWithEndpoint`, never build or sign the response, and send no `ETag`.

### Authentication

- **Bearer Token** (preferred, v6.0.7+): `Authorization: Bearer <token>` — tokens created in Administration > Security > User Tokens
- **Basic Auth** (legacy): `Authorization: Basic Base64(email:password)`

Note: the Remote Query API (`/smpquery/*`) is **disabled by default** for security; enable via `smp.rest.remote.queryapi.disabled=false`.

### Logging of untrusted values (8.9.0+)

Every value that is not under the control of the SMP is escaped with `LogEscapeHelper.getEscaped (...)` from ph-commons (since 12.9.3) before it is logged (CWE-117): REST API path variables (the `sLog` prefixes of the `*ServerAPI` classes are built from escaped values), identifiers (`getURIEncoded ()` is not percent-encoded, and Peppol document type and process values or the `simple` scheme allow control characters), user names from Basic Auth or login forms, migration keys, request bodies and domain objects (`String.valueOf` first), exception messages, `ImportLogger` messages, SML error messages and responses of other SMPs. Escape only the log output: values in responses, in the backend, in audit items or sent to the SML stay unchanged. New log statements must follow this rule.

## Web Layer

The management UI uses the **ph-oton / Photon** framework (Bootstrap 5, server-side HTML generation — not template-based). Key servlet mappings:

| Path | Servlet/Filter | Purpose |
|------|---------------|---------|
| `/*` | `SMPRestFilter` | REST API dispatch |
| `/secure/*` | `SecureApplicationServlet` | Authenticated management UI |
| `/public/*` | `PublicApplicationServlet` | Public info pages |
| `/smp-status/*` | `SMPStatusServlet` | Health/status endpoint |
| `/smp-ready/*` | `SMPReadyServlet` | Readiness probe (backend-aware) |
| `/ping/*` | `PingPongServlet` | Liveness probe |
| `/logout/*` | `SMPLogoutServlet` | Logout |

UI page classes extend `AbstractSMPWebPage`, `AbstractSMPWebPageForm` or `AbstractSMPWebPageSimpleForm`.

### Help texts (8.9.0+)

The help text of a page is the Markdown file `phoss-smp-webapp/src/main/resources/smp/help/{language}/{helpID}.md` (English `en` is the fallback); the help ID is `IWebPage.getHelpID ()` (ph-oton 10.10.1+), by default the page ID. The mechanism lives in ph-oton (10.10.0+): `SMPHelpUI.init` (called from `SMPWebAppListener.initUI`, not in read-only mode) registers a `WebPageHelpProviderList` of the SMP `MarkdownClassPathWebPageHelpProvider` and `BootstrapPagesHelp.getHelpProvider ()` (ph-oton-bootstrap5 1.0.6+, help texts of the admin pages of `BootstrapPagesMenuConfigurator`, which return its `MENU_ADMIN_*` constants as help ID), plus a `BootstrapWebPageHelpRenderer`, in `WebPageHelpSettings`. The SMP provider comes first, so an SMP file named like a `MENU_ADMIN_*` ID overrides the library text, and ph-oton's `AbstractWebPage` adds the help above every page, including the pages provided by ph-oton. So a new help text needs no code change. The placeholders `${DirectoryName}` (the configured Directory name) and `${ExportRetention}` (how long Service Group exports are kept) are replaced on each rendering. Help texts must be derived from the code of the page, and `SMPHelpUITest` checks that each file belongs to a `CMenuSecure` or `BootstrapPagesMenuConfigurator` page ID. Static explanations of a page belong in its help text, not in info boxes on the page; boxes are only for current data and state.

Whether the help is shown expanded or only on demand is `SMPHelpUI.isExtendedHelpEnabled ()`, resolved with ph-oton's `UserSettingsHelper` (10.10.0+, phax/ph-oton#62): a session value, otherwise the per-user setting `smp.ui.extendedhelp.enabled` (`SMPHelpUI.USER_SETTING_EXTENDED_HELP`, stored by the `IUserSettingsManager` of the backend: table `smp_secusersetting` (V41) in SQL, collection `user-settings` in MongoDB), otherwise the GUI setting `ISMPSettings.isExtendedHelpEnabled ()` (`smp.ui.extendedhelp.enabled`, default `false`). The *Extended help* navbar button (`CAjax.FUNCTION_TOGGLE_EXTENDED_HELP`) writes the user setting, so the choice is kept across logins. The JDBC user settings manager has no cache, so this costs a query per page.

## SQL Backend Details

- **Connection pooling**: Apache Commons DBCP2, configured via `SMPJDBCConfiguration` / `SMPDataSourceProvider`
- **Migrations**: Flyway, scripts in `phoss-smp-backend-sql/src/main/resources/db/migrate-{mysql,postgresql,oracle,db2}/`
- **Supported databases**: MySQL, PostgreSQL, Oracle, DB2 (set via `target-database` property)
- Manager classes are named `SMP*ManagerJDBC` and live in `com.helger.phoss.smp.backend.sql.mgr`
- Oracle stores an empty string as `NULL`: a column that may receive an empty string must be nullable (on Oracle at least), and mandatory values are read back with `StringHelper.getNotNull (...)` so that all databases behave the same. Since ph-db 8.5.3 a `NULL` CLOB is read as `null`, not as an empty string.
- Oracle and DB2 cannot use a CLOB column in `DISTINCT`, `ORDER BY` or (Oracle) `=` comparisons. Compare in Java and update by primary key, and sort with `DBTableColumnHelper.getLobSortExpression` of ph-db (passed as LOB column names to `SMPJDBCQueryHelper.getOrderByAndPagingClause`).
- `smp_service_group.lastmoddt` (V40) is the last modification of the whole participant (Service Group, Service Information, Endpoints, Redirects), used for the HTTP `Last-Modified` header (#597). Every write path must update it - in the SQL backend inside the same transaction via `SMPServiceGroupManagerJDBC.updateLastModification`, in the XML and MongoDB backends via `ISMPServiceGroupManager.updateSMPServiceGroupLastModification`. The value is an `OffsetDateTime` in UTC (ph-commons `IHasLastModificationOffsetDateTime`, 12.9.0+), always from `SMPMetaManager.getTimestampMgr ().getCurrentDateTimeUTC ()`; SQL stores it as UTC in a plain `TIMESTAMP` column via ph-db `DBTimestampUTC` (8.5.4+) and reads it with `DBResultRow.getAsOffsetDateTimeUTC`, so it is independent of the JVM time zone and of daylight saving time changes (verified on all 5 databases). The endpoint activation and expiration dates still use `DBValueHelper.toTimestamp`, which the drivers convert with the JVM time zone - only correct if all instances use the same `smp.timezone` (default `UTC`). `Last-Modified` is set with ph-web's `UnifiedResponse.setLastModified (OffsetDateTime)` (11.5.2+), and `If-Modified-Since` is parsed strictly as IMF-fixdate with `DateTimeFormatter.RFC_1123_DATE_TIME`. ph-commons before 12.9.0 formatted and parsed RFC 822 dates in the default time zone - phoss-smp requires 12.9.0+. Tests must not rely on `smp.timezone = UTC` (the default) - `RestHttpCacheLastModifiedTest` runs with `Europe/Vienna`. Read it with `ISMPServiceGroupManager.getSMPServiceGroupLastModification` (`null` if the Service Group doesn't exist), which bypasses the Service Group cache.
- The value range of stored texts is limited on purpose and documented on the wiki page Configuration (section "Value range of stored texts"); it is not checked in code. MySQL: the V1 participant tables and `smp_user` use `latin1`, all later tables `utf8` (an alias of `utf8mb3`, 3 bytes). New MySQL tables use `ENGINE=InnoDB DEFAULT CHARSET=utf8` as well, without an explicit `COLLATE`. **This is an explicit exception to the global rule** that every MySQL/MariaDB table uses `utf8mb4`: phoss-SMP deliberately stays with `utf8mb3`, and existing tables are not converted to `utf8mb4`. SQL Server uses `varchar` (range defined by the collation), not `nvarchar`. PostgreSQL, Oracle and DB2 depend on the database encoding.
- Every table has a primary key (since V42, which added the surrogate key `id` to `smp_sys_migration` and `smp_sys_message`); new tables need one as well, a surrogate key if there is no natural one. DB2 needs no `REORG` after adding a column, an identity or a primary key (verified with DB2 12.1).
- A new Flyway migration needs a script for every database (`migrate-{db2,mysql,oracle,postgresql,sqlserver}`), even if only one database is affected - otherwise the versions diverge.

Connection pool properties (v8.0.11+):
```properties
jdbc.pooling.min-connections = 4
jdbc.pooling.max-connections = 8
jdbc.pooling.max-wait.millis = 10000
jdbc.pooling.between-evictions-runs.millis = 300000
jdbc.pooling.min-evictable-idle.millis = 1800000
```

## Configuration

Primary config file: `src/main/resources/application.properties` (in each webapp module). For local overrides use `private-application.properties` (gitignored).

For production deployments, override the config file path with: `-Dconfig.file=/path/to/application.properties`

Key properties:

```properties
# Backend selection
smp.backend = sql   # or: xml, mongodb

# Identifier scheme
smp.identifiertype = peppol   # peppol, peppol-lax, simple, bdxr1, bdxr2, dbnalliance
smp.rest.type = peppol         # peppol or bdxr

# PKI — keystore must contain exactly one certificate; key and keystore passwords must match
smp.keystore.type = pkcs12     # jks, pkcs12, or bcfks
smp.keystore.path = keystore/smp.p12
smp.keystore.password = ...
smp.keystore.key.alias = ...
smp.keystore.key.password = ...

# SQL backend
jdbc.driver = com.mysql.cj.jdbc.Driver
jdbc.url = jdbc:mysql://localhost:3306/smp?...
jdbc.user = smp
jdbc.password = smp
target-database = MySQL        # MySQL, PostgreSQL, Oracle, DB2

# Data directory (use absolute path in production)
webapp.datapath = /var/smp

# Mode flags
global.debug = false           # Set true only in development
global.production = true

# Security (recommended for production)
webapp.security.login.errordetails = false
csp.enabled = true
smp.rest.remote.queryapi.disabled = true
smp.rest.cache.http.lastmodified = false  # Last-Modified / If-Modified-Since for GET SG and SM (OASIS SMP 2.0 section 5.2.2); opt-in
smp.status.enabled = false     # /smp-status/ endpoint; off by default
smp.ready.timeout = 2s         # time limit for the /smp-ready backend checks
smp.totp.enabled = false       # two-factor auth (TOTP) for the management GUI; opt-in, restart required
smp.totp.issuer = ...          # issuer shown in the authenticator app; defaults to the application title
smp.readonly = false           # read-only mode: no GUI, no writing REST APIs, backend never modified; restart required
smp.security.predefined.create = true  # create the predefined users, user groups and roles on startup; false if managed externally
smp.ui.extendedhelp.enabled = true     # GUI setting: show the extended help texts expanded by default; changeable on the "SMP Settings" page

# Reverse proxy support
smp.forceroot = false          # Set true when behind a reverse proxy stripping context path
smp.publicurl = https://smp.example.org
smp.publicurl.mode = request   # request, x-forwarded-header, forwarded-header

# SML integration
sml.enabled = false
sml.smpid = ...

# Directory integration
smp.directory.integration.enabled = false
smp.directory.integration.autoupdate = false

# Human-readable name mappings for UI
webapp.nicename.doctypes.path = /path/to/doctypes.xml
webapp.nicename.processes.path = /path/to/processes.xml
```

### Encoded Slash Handling

Service Group identifiers may contain encoded slashes (`%2F`). Tomcat requires:
```xml
<!-- server.xml Connector -->
encodedSolidusHandling="decode"
```
For Tomcat < 10: set JVM property `org.apache.tomcat.util.buf.UDecoder.ALLOW_ENCODED_SLASH=true`.

## Technology Stack

- **Java 17+**, Maven 3.6+
- **Helger ecosystem**: `ph-commons`, `ph-web`, `ph-oton` (web/UI framework), `ph-db-jdbc`
- **Peppol**: `peppol-commons`, `peppol-smp-client`, `peppol-sml-client`, `peppol-directory-businesscard`
- **Persistence**: Apache Commons DBCP2, Flyway 12, MongoDB driver 5.6.3
- **Logging**: Log4j 2 + SLF4J
- **Testing**: JUnit 4
- **Build plugins**: Felix Bundle Plugin (OSGi), ph-jscompress, ph-csscompress
- **App server**: Tomcat 10.1.x or Jetty 12.x (Jakarta EE 10)
