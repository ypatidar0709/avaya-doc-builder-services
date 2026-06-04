# avaya-doc-builder-services

Spring Boot 3.3 / Java 21 rebuild of the legacy **eproject-iso** Japple/Rhino *ASD Self-Serve
SOW / DOS / SDD document-generation engine*. It replaces the eight server-side `*.rs` pages
(`asd{sow,auth,dos}request.rs` + the `*common.rs` engines) with a controller + four cohesive
services, while preserving the upstream contract so `avaya-asd-web-services` works unchanged.

Implements the plan in `eproject-iso/claude/app_scan` (sections 01–04). Per project decision this
build uses **Spring Data JPA** (not MyBatis) and **docx4j 11.x**.

## Build & run

```bash
./mvnw clean package          # builds the bootable jar (tests included)
./mvnw test                   # unit tests only
java -jar target/avaya-doc-builder-services-1.0.0-SNAPSHOT.jar
```

DB connection is externalised (no hard-coded creds — the legacy `applicationContext.xml` smell is
remediated). Set `ORACLE_URL`, `ORACLE_USER`, `ORACLE_PASSWORD` (see `application.yml`). Hibernate
runs with `ddl-auto=none` — it maps the existing PeopleSoft-derived tables and never alters them.

## API

| Endpoint | Legacy page | Notes |
|---|---|---|
| `POST /api/v1/sow-requests/{id}/sow` | asdsowrequest.rs | SOW/SDD; non-transactional |
| `POST /api/v1/sow-requests/{id}/auth` | asdauthrequest.rs | builds project + attachments; **transactional** |
| `POST /api/v1/sow-requests/{id}/dos` | asddosrequest.rs | budgetary; non-transactional |
| `GET  /api/v1/sow-requests/{id}/document` | (SOWDocumentRequest) | streams the stored `.docx` |
| `GET  /eproject-iso/japple?PAGE=…&temp.id=…` | Japple servlet | **compatibility shim** — upstream needs no change |

Response mirrors the legacy result contract: `{ code, message, sowId }` (`0` success / `1` business
error / Oracle code), `message` capped at 1024. Swagger UI at `/swagger-ui.html`.

## Architecture map (legacy → Spring)

| Legacy `.rs` | Spring component(s) |
|---|---|
| `asdsscommon.rs` (lifecycle) | `lifecycle/` — `RequestLifecycleService`, `RequestType`, `InterviewContext`, `SqlErrorTranslator` |
| `asd{sow,auth,dos}request.rs` | `lifecycle/strategy/` — `SowRequestStrategy`, `AuthRequestStrategy`, `DosRequestStrategy` |
| `xmlimportcommon.rs` (90 KB) | `ipt/` — `IptImportService`, `sax/QandAContentHandler`, `model/IptNode`, `handler/` registry, `ImportResult` |
| `documentbuildercommon.rs` (129 KB) | `content/` — `DocumentContentService`, `macro/MacroEngine` (GraalVM JS), `macro/OfferMacroRoot`, `table/` |
| `documentooxml.rs` | `render/DocxRenderingService`, `render/HtmlTidy` (jsoup) |
| `documentooxmlcommon.rs` | `render/docx4j/` — `WordmlPrimitives`, `StyleApplier`, `HeaderFooterBuilder` |
| named SQL statements | `data/` — JPA entities + repositories; `integration/` clients |

### Macro engine

The legacy `<@expr@>`, `{{preprocess}}`, `{{locationRepeater}}`, `<!expr!>` macros run **unchanged**
inside a sandboxed GraalVM Polyglot JS context (`MacroEngine`). The ~80 offer-aggregation helpers
are exposed via `OfferMacroRoot` (host access `EXPLICIT`, no `Java.type`). This is the plan's
lowest-pricing/layout-drift strategy — see plan §3.3.

## Porting status

The orchestration, lifecycle, transaction boundary, result-code contract, template-format matrix,
styling spec (Arial Unicode MS, heading sizes/colours, 720-twip margins, page-number field) and the
macro/IPT/render pipeline wiring are implemented and tested. The deep bodies marked `TODO(port)` —
the full per-offer SubCategory handler registry, the ~80 aggregation-helper internals, content
accessor resolution, and the named-SQL bodies (`BuildOpportunityFromASDSSRequest`,
`ASDSSRequestCustomerSelect`, File Manager `storeFile`, etc.) — are the remaining 1:1 work from
`documentbuildercommon.rs` / `xmlimportcommon.rs` and the DB scan. Each is a clearly-marked seam.

Use the plan's golden-file harness (§4–5) to validate ported pieces against the legacy `.rs` output
(HTML IR → WordML → visual) before cutover.
"# avaya-doc-builder-services" 
