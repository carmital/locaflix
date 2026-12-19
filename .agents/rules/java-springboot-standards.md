# Java 25 LTS & Spring Boot 4.1.x Coding Standards

These coding standards are mandatory for all backend code in `server/`.

---

## 1. Modern Java 25 Language Standards

1. **Native `record` + `@RecordBuilder` for All Immutable Data Carriers**:
   - Use Java 25 `record` types (annotated with `@RecordBuilder` from `io.soabase.record-builder` when fluent `.builder()` or `.with...()` copies are useful) for all REST request/response DTOs, `FFprobe` JSON models, `@ConfigurationProperties` bindings, and value objects.
   - Validate invariants inside compact constructors (`Objects.requireNonNull`, range checks) and defensively copy collections (`List.copyOf(...)`, `Set.copyOf(...)`).
2. **Sealed Types & Exhaustive Pattern Matching**:
   - Model finite domain states and outcomes (e.g., `StreamingDecision`, device pairing states, token verification results) using `sealed interface ... permits ...` with `record` implementations.
   - Always use exhaustive `switch` expressions with type pattern matching (`case DirectPlay(var mime, var chunk) -> ...`). Avoid catch-all `default` branches on sealed types so the compiler enforces exhaustiveness.
3. **Virtual Threads, `ScopedValue` & `StructuredTaskScope`**:
   - Keep `spring.threads.virtual.enabled=true` enabled globally. Never pool virtual threads in fixed thread pools.
   - Use **`ScopedValue` (JEP 506)** instead of `ThreadLocal` for immutable per-request / virtual-thread context propagation (e.g., `userId`, `ClientPlatform`, trace context).
   - Supervise multi-step concurrent work and external subprocesses (`ffprobe`, `ffmpeg`) using **`StructuredTaskScope` (JEP 505, `--enable-preview` in JDK 25)**, draining `stdout` and `stderr` concurrently on virtual threads without blocking OS carrier threads.
   - Guarantee subprocess cleanup (`process.destroyForcibly()`) in `finally` blocks or scope shutdown hooks on timeout or cancellation.
4. **Java 25 Idioms (Unnamed Patterns, Stream Gatherers & Flexible Constructors)**:
   - Use **Unnamed Variables & Patterns (`_`, JEP 456)** for intentionally ignored catch exceptions, lambda parameters, and record pattern fields (`case DirectPlay(final var mime, _)`).
   - Use **Stream Gatherers (`Stream.gather(Gatherers.windowFixed(...))`, JEP 485)** for chunked batching (e.g., SQLite WAL ingestion batches, storyboard grid rows) instead of manual index/`subList` loops.
   - Use **Flexible Constructor Bodies (JEP 513)** for pre-`super(...)` / pre-`this(...)` argument validation and normalization where helpful.
5. **Null Safety, `final` Parameters & Modern NIO**:
   - Mark **every method and constructor parameter `final` by default** (e.g., `public MediaItemDto getMedia(final Long id)`) unless there is a concrete, documented justification not to.
   - Never return `null` for collections or maps; return `List.of()`, `Set.of()`, or `Map.of()`.
   - Return `Optional<T>` from lookups that may be absent; never use `Optional` as a field or method parameter.
   - Use `java.nio.file.Path` and `java.nio.file.Files` exclusively (never `java.io.File`), validating `resolvedPath.normalize().startsWith(allowedRoot.normalize())` against path traversal.

---

## 2. Pragmatic Scoped Lombok & MapStruct Standards

We follow a **Pragmatic Hybrid** standard combining Java 25 `record`s, `@RecordBuilder`, `MapStruct`, and strictly scoped Lombok to maximize human readability during code review:

1. **Allowed Lombok Annotations**:
   - **Spring Beans (`@Service`, `@RestController`, `@Component`, Filters)**: Use `@Slf4j` and `@RequiredArgsConstructor` with `private final` fields for clean constructor injection and logging.
   - **JPA `@Entity` Classes**: Use `@Getter`, `@Setter`, and `@NoArgsConstructor` (protected/public as required by JPA) to avoid getter/setter boilerplate on mutable entities.
2. **Prohibited Lombok Usage**:
   - **NEVER** use `@Data`, `@EqualsAndHashCode`, `@ToString`, or `@AllArgsConstructor` on JPA `@Entity` classes (prevents Hibernate `LazyInitializationException`, accidental full-graph loading, and `HashSet` corruption across transient-to-managed ID transitions).
   - **NEVER** use Lombok `@Value`, `@Data`, or `@Builder` for DTOs, configs, or value objects—use native Java 25 `record` + `@RecordBuilder` instead.
   - **NEVER** import Lombok `val`/`var`; use standard Java `var` only when the concrete type is obvious on the right-hand side.
3. **MapStruct for Object Mapping (Replaces ModelMapper)**:
   - Use `@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)` interfaces for all Java object-to-object mapping (JPA `@Entity` <-> Java 25 `record` DTOs, nested objects, collections, and `@MappingTarget` in-place entity updates). Never use reflection-based mappers such as `ModelMapper` or `BeanUtils.copyProperties`.
   - In `server/pom.xml`, configure `maven-compiler-plugin` `annotationProcessorPaths` in exact order: `lombok` -> `lombok-mapstruct-binding` -> `mapstruct-processor` -> `record-builder-processor`.

---

## 3. Spring Boot 4.1.x Architecture & Layering

1. **Strict Layer Separation (`controller` -> `service` -> `repository` -> `domain`)**:
   - **Controllers (`@RestController`)**: Handle HTTP routing, header extraction, `@Valid` validation, and `ResponseEntity` construction only. Never inject `@Repository` beans into controllers or return JPA `@Entity` objects in HTTP responses.
   - **Services (`@Service`)**: Own business rules, streaming decisions, subprocess orchestration, and transaction boundaries.
   - **Repositories (`@Repository`)**: Spring Data JPA interfaces with explicit JPQL (`@Query`) or well-named query methods.
2. **Constructor Injection & Validated Properties**:
   - Inject dependencies exclusively via `private final` fields (with `@RequiredArgsConstructor` or a single explicit constructor). Never use field `@Autowired` or setter injection.
   - Bind settings to `@ConfigurationProperties(prefix = "locaflix...")` Java `record`s validated with Jakarta `@Validated` rather than scattered `@Value` annotations.
3. **RFC 9457 Problem Details Error Handling**:
   - Centralize all exception mapping in `@RestControllerAdvice` (`GlobalExceptionHandler`) returning Spring `ProblemDetail` payloads (`status`, `title`, `detail`, `type`, `instance`, `timestamp`). Never expose stack traces or filesystem paths to clients.

---

## 4. Persistence, Transactions & SQLite WAL Rules

1. **Open-In-View Disabled**: Keep `spring.jpa.open-in-view=false`. Fetch needed associations via explicit JPQL `JOIN FETCH` or `@EntityGraph` inside the service layer.
2. **Short Write Transactions & No Subprocess I/O Inside Transactions**:
   - Mark read methods `@Transactional(readOnly = true)`.
   - **Never** execute `ffprobe`, `ffmpeg`, or filesystem walks inside an active `@Transactional` block—finish external I/O first, then persist in a short transaction so SQLite's WAL single-writer lock is never held across I/O.
3. **JPA Entity Discipline**: Specify explicit `@Table(name = "...", indexes = ...)` and `@Column(nullable = ...)` constraints; default all `@ManyToOne` / `@OneToMany` relations to `FetchType.LAZY`.

---

## 5. Streaming, Security & Logging Hygiene

1. **Zero-Heap-Bloat Direct Play**: Serve Direct Play streams via Spring `ResourceRegion` (`HTTP 206 Partial Content`, `Accept-Ranges: bytes`, 4 MB chunk cap) backed by `FileUrlResource` / `PathResource`. Never buffer video files in `byte[]`.
2. **Stateless Security**: Configure Spring Security 7.x via functional Lambda DSL (`SessionCreationPolicy.STATELESS`). Require `Authorization: Bearer <JWT>` on REST APIs, and allow media-scoped HMAC `?streamToken=` tokens only on media/HLS/subtitle/artwork/storyboard GET endpoints.
3. **Logging & Constants**: Use `@Slf4j` parameterized placeholders (`log.info("Starting HLS remux mediaId={} platform={}", mediaId, platform)`). Never use `System.out.println` or `e.printStackTrace()`. Replace magic strings/numbers with named constants.

---

## 6. Testing Standards (JUnit 5 + AssertJ + Mockito + Spring Test)

1. **Naming & Structure**: Name tests `should<ExpectedOutcome>_when<Condition>()` with explicit `// Given`, `// When`, `// Then` comments.
2. **Assertions & Mocking**: Use **AssertJ** (`assertThat`, `assertThatThrownBy`) exclusively and `@ExtendWith(MockitoExtension.class)` for pure unit tests.
3. **4-Tier Package Layout**:
   - `unit/*Test.java`: Fast, zero-Spring-context unit tests (`<50ms`).
   - `component/*SliceTest.java`: `@WebMvcTest` and `@DataJpaTest` slices.
   - `integration/*IntegrationTest.java`: `@SpringBootTest` full-context tests using JUnit `@TempDir` for isolated SQLite WAL DBs and scratch media files.
