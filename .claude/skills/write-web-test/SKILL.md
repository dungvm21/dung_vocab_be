---
name: write-web-test
description: Write a @WebMvcTest controller test matching this project's exact pattern (real JWT filter via WebTestConfig, TestPrincipals, @MockBean set, csrf, 403/400 pins). Use when adding or fixing controller web tests, or when MockMvc tests fail oddly.
---

# Write Web Test (@WebMvcTest pattern)

Reference impls: `StudyControllerWebTest`, `ReviewControllerWebTest`, `DeckControllerWebTest` (under `<context>/infrastructure/adapter/in/web/` in test sources).

## Required skeleton

```java
@WebMvcTest(StudyController.class)
@Import({SecurityConfig.class, WebTestConfig.class})
class StudyControllerWebTest {

    @Autowired MockMvc mockMvc;

    @MockBean StudyService studyService;          // the port.in the controller uses
    @MockBean JwtService jwtService;              // always
    @MockBean AppUserDetailsService appUserDetailsService;  // always
```

- Location: `src/test/java/com/example/quizlet/<context>/infrastructure/adapter/in/web/<Controller>WebTest.java`
- `SecurityConfig` = `identity.infrastructure.config.SecurityConfig`. `WebTestConfig` = `support.WebTestConfig`. Both REQUIRED — without them the filter chain isn't tested.

## Critical gotchas (all bit us before)

1. **`WebTestConfig` provides a REAL `JwtAuthenticationFilter`.** A Mockito-mocked filter never calls `chain.doFilter` → every request dies with empty response. Never mock the filter.
2. **Principals: use `TestPrincipals.auth(userId)`** (static import from `support`). Spring-security-test's `user()` post-processor is NOT a `UserPrincipal` → `@AuthenticationPrincipal` resolves null → NPE in controller.
3. **`csrf()`** required on every POST/PUT/DELETE builder.
4. **Anonymous denied = 403 with EMPTY body** (Spring default, no `ErrorResponse`). Assert only `.andExpect(status().isForbidden())`.
5. **Validation-message assertions: prefix only.** Bean Validation with multiple violated constraints (e.g. blank username hits `@NotBlank` AND `@Size`) → `putIfAbsent` picks an arbitrary message. Assert `jsonPath("$.message").value(startsWith("..."))` or just that `message` exists.
6. **Mockito: never mix a raw value with `any()` in one stub** — use `eq(...)` for raw args: `when(svc.generateQuiz(eq(42L), eq(7L), eq(10), any(), any()))`.

## What to pin per endpoint

Minimum 3 cases:
- Happy path (authenticated) → status + full JSON shape
- Anonymous → 403 (or public-route behavior)
- Bad input → 400 + error shape

If the route is under a public prefix but authenticated (e.g. `/api/decks/me`), also pin the public-vs-private routing behavior — matcher order is load-bearing (see `SecurityMatcherOrderWebTest`).

## Run

```bash
./gradlew test --tests "com.example.quizlet.study.infrastructure.adapter.in.web.StudyControllerWebTest"
```

Web tests need no Docker (no Spring context boot — slice only). Integration tests do (see `run-tests` skill).
