# Modern Java / Spring notes (pre-interview review sheet)

One line per feature, appended the first time it appears in the project.

- record: immutable data class that auto-generates constructor, accessors, equals/hashCode/toString — replaces ~40-line Java 8 POJOs (first used in `user/dto/UserDto.java`)
- text block (`"""`): multi-line string literal without `\n` escapes or `+` concatenation, Java 15+ (first used in `auth/RefreshTokenRepository.java` JPQL)
- `List.of(...)`: compact immutable list factory, Java 9+ — replaces `Collections.unmodifiableList(Arrays.asList(...))` (first used in `auth/JwtAuthFilter.java`)
- `HexFormat`: bytes-to-hex conversion in one call, Java 17+ — replaces the manual `String.format("%02x", b)` loop (first used in `auth/AuthService.java`)
- `var`: local-variable type inference; the compiler infers the type from the right-hand side, Java 10+ (first used in `auth/JwtAuthFilter.java`)
- UUIDv7: time-ordered UUIDs (via uuid-creator) keep B-tree primary key inserts append-only, unlike random v4 which fragments the index (first used in `auth/AuthService.java`)
- switch expression: returns a value, arrow syntax, no fall-through, compiler-enforced exhaustiveness over enums, Java 14+ (first used in `matching/MatchingService.java` status mapping)
- `@Transactional` rollback rules: rolls back on RuntimeException/Error only, not checked exceptions; `noRollbackFor` lets writes commit even when the method throws — needed when an exception *reports* an action that must persist, e.g. refresh-token reuse detection (first used in `auth/AuthService.java`; caught by a failing integration test, good interview story)
- `Stream.toList()`: collects straight to an unmodifiable list, Java 16+ — replaces `.collect(Collectors.toList())` (first used in `matching/MatchingService.java` queue stats)
- `String.lines()` / `strip()` / `isBlank()`: line streaming and Unicode-aware trimming, Java 11+ — replaces `split("\\R")` + `trim()` (first used in `interview/Question.java`)
- enum with constructor + field: constants carry data (`Topic.isLanguageAgnostic()`, `SearchTier.difficultyReach()`) — Java 5 feature, but the idiomatic way to keep a rule next to the constant instead of in a `switch` scattered around the code (first used in `user/Topic.java`)
