# Interview Practical Guide: CRUD vs JWT vs JWT + Refresh Token

Think of it as **CRUD = Core layers**, and **JWT = Core layers + Security layer**.

---

### 1. Normal CRUD (WITHOUT JWT)
You only need the **basic 5 layers** (no Spring Security, no JJWT):

- **`pom.xml`:** Web, Data JPA, Validation, MySQL Driver, Lombok
- **`application.yml`:** DB URL, username, password, `ddl-auto: update`
- **`entity/`:** `User` (`@Entity`)
- **`repository/`:** `UserRepository extends JpaRepository<User, Long>`
- **`dto/`:** `UserRequest` (or `CreateUserRequest` / `UpdateUserRequest`), `UserResponse`, `ApiErrorResponse`
- **`service/` + `service/impl/`:** `UserService`, `UserServiceImpl` (`create`, `getAll`, `getById`, `update`, `delete`)
- **`controller/`:** `UserController` (`/api/users` — `POST`, `GET`, `PUT`, `DELETE`)
- **`exception/`:** `ResourceNotFoundException`, `DuplicateResourceException`, `GlobalExceptionHandler`

*(If they don't even ask for `login`, you still hash `password` with `BCryptPasswordEncoder` if storing passwords, or skip password hashing if it's purely non-auth CRUD.)*

---

### 2. CRUD WITH JWT (+ Refresh Token)
Keep **everything from #1**, and simply **add these extra pieces**:

- **`pom.xml` additions:** `spring-boot-starter-security` + `jjwt-api`, `jjwt-impl`, `jjwt-jackson`
- **`application.yml` additions:** `jwt.secret`, `jwt.access-expiration-ms`, `jwt.refresh-expiration-ms`
- **`entity/` + `repository/` additions:**
  - `RefreshToken` + `RefreshTokenRepository` *(only needed if they ask for refresh tokens / logout)*
- **`dto/` additions:** `RegisterRequest`, `LoginRequest`, `RefreshTokenRequest`, `AuthResponse`
- **`security/` package (the 4 core classes):**
  1. `JwtService` — generate/validate/extract claims from tokens
  2. `CustomUserDetailsService` — loads `User` from DB by email for Spring Security
  3. `JwtAuthenticationFilter` — reads `Authorization: Bearer <token>` and sets `SecurityContextHolder`
  4. `SecurityConfig` — stateless session, permit `/api/auth/**`, protect `/api/users/**`, `BCryptPasswordEncoder`, `AuthenticationManager`
- **`service/` + `service/impl/` additions:**
  - `AuthService` / `AuthServiceImpl` (`register`, `login`, `refresh`, `logout`)
  - `RefreshTokenService` / `RefreshTokenServiceImpl` *(if using refresh tokens)*
- **`controller/` addition:** `AuthController` (`/api/auth/**`)
- **`exception/` addition:** `TokenException` (returns `401`)

---

### Quick Side-by-Side Rule for Interviews

| Layer | Without JWT | With JWT | With JWT + Refresh Token |
|-------|-------------|----------|--------------------------|
| `pom.xml` | Web, JPA, Validation, MySQL, Lombok | + Security, JJWT | Same |
| `entity/` & `repository/` | `User` | Same | + `RefreshToken` |
| `security/` | None | `JwtService`, `CustomUserDetailsService`, `JwtAuthenticationFilter`, `SecurityConfig` | Same (+ `type` claim check) |
| `service/` & `impl/` | `UserService` | + `AuthService` | + `RefreshTokenService` |
| `controller/` | `UserController` | + `AuthController` (`register`, `login`) | + `refresh`, `logout` |
| `POST /api/users` | Creates user directly | Replaced by `POST /api/auth/register` | Same |

**Tip:** Always build in this order in a practical round so your app runs cleanly early:
**`pom.xml` → `application.yml` → Entity → Repo → DTO → Service/Impl → Controller → Exception Handler → *(then)* Security/JWT → *(optional)* RBAC.**

---

### 3. Adding Role-Based Access Control (RBAC)
If they ask for `USER` vs `ADMIN` permissions on top of JWT:

- **`entity/`:** `Role` enum (`USER`, `ADMIN`) + `@Enumerated(EnumType.STRING) private Role role = Role.USER;` on `User`
- **`config/`:** `DataInitializer` (`CommandLineRunner`) to seed a default `ADMIN` account on startup (public `/register` always assigns `USER`)
- **`dto/`:** `role` in `UserResponse` + `UpdateRoleRequest` (never let users edit `role` in `UpdateUserRequest`)
- **`security/`:**
  - `CustomUserDetailsService` → pass `new SimpleGrantedAuthority("ROLE_" + user.getRole().name())`
  - `JwtService` → add `"role"` claim to access token
  - `SecurityConfig` → add `@EnableMethodSecurity`
  - `UserSecurity` → optional `isOwner(userId, authentication)` helper for owner-or-admin checks
- **`controller/`:** annotate endpoints with `@PreAuthorize("hasRole('ADMIN')")` or `@PreAuthorize("hasRole('ADMIN') or @userSecurity.isOwner(#id, authentication)")`
- **`exception/`:** handle `AccessDeniedException` in `GlobalExceptionHandler` so denied `@PreAuthorize` calls return `403` (not `500`)
