# User Management System (Spring Boot + MySQL + JWT & Refresh Token)

A clean, interview-ready REST API backend built with **Java**, **Spring Boot 3.4**, **Spring Security**, **Spring Data JPA**, **MySQL**, and **JJWT**.

## Features

- User fields: `name`, `email`, `mobile`, `password` (BCrypt-hashed), `state`, `country`, `hobbies` (stored as a separate `user_hobbies` table via `@ElementCollection`)
- **JWT Access Token** (15 min expiry, `type: "access"`)
- **JWT Refresh Token** (7 days expiry, `type: "refresh"`, stored in MySQL `refresh_tokens` table)
- **Refresh Token Rotation**: calling `/api/auth/refresh` revokes the old refresh token and issues a brand-new access + refresh token pair
- **Logout**: revokes the refresh token in MySQL so it cannot be reused
- **Access vs Refresh Token Separation**: refresh tokens are rejected if sent in the `Authorization: Bearer` header
- **Role-Based Access Control (RBAC)**: `USER` and `ADMIN` roles (`@EnableMethodSecurity` + `@PreAuthorize`), `role` claim embedded in access JWT, default `ADMIN` seeded on startup
- **Full User CRUD** protected by JWT and role/ownership rules
- **Input Validation** + **Global Exception Handler** with consistent JSON errors

## Project Structure

```text
src/main/java/com/example/usermanagement/
├── UserManagementApplication.java
├── controller/
│   ├── AuthController.java          # register, login, refresh, logout
│   └── UserController.java          # me, getAll, getById, update, delete
├── dto/
│   ├── ApiErrorResponse.java
│   ├── AuthResponse.java
│   ├── LoginRequest.java
│   ├── MessageResponse.java
│   ├── RefreshTokenRequest.java
│   ├── RegisterRequest.java
│   ├── UpdateUserRequest.java
│   └── UserResponse.java
├── entity/
│   ├── RefreshToken.java            # refresh_tokens table
│   └── User.java                    # users + user_hobbies tables
├── exception/
│   ├── DuplicateResourceException.java
│   ├── GlobalExceptionHandler.java
│   ├── ResourceNotFoundException.java
│   └── TokenException.java
├── repository/
│   ├── RefreshTokenRepository.java
│   └── UserRepository.java
├── security/
│   ├── CustomUserDetailsService.java
│   ├── JwtAuthenticationFilter.java
│   ├── JwtService.java
│   └── SecurityConfig.java
└── service/
    ├── AuthService.java
    ├── RefreshTokenService.java
    ├── UserService.java
    └── impl/
        ├── AuthServiceImpl.java
        ├── RefreshTokenServiceImpl.java
        └── UserServiceImpl.java
```

## Prerequisites & Setup

1. **Java 17+** (you have JDK 22 installed at `/Library/Java/JavaVirtualMachines/jdk-22.jdk/Contents/Home`)
2. **Maven** (`brew install maven`, or open the project directly in IntelliJ IDEA / Eclipse)
3. **MySQL** running on `localhost:3306`

Update DB credentials in `src/main/resources/application.yml` (or set environment variables `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`):

```yaml
spring:
  datasource:
    username: ${DB_USERNAME:root}
    password: ${DB_PASSWORD:root}
```

The database `user_management_db` is created automatically (`createDatabaseIfNotExist=true`), and Hibernate creates the `users`, `user_hobbies`, and `refresh_tokens` tables automatically (`ddl-auto=update`).

### Run the App

```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-22.jdk/Contents/Home
mvn spring-boot:run
```

### Run Integration Tests (uses H2 in-memory DB, no MySQL needed)

```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-22.jdk/Contents/Home
mvn test
```

## API Endpoints

Import `postman_collection.json` into Postman — it automatically stores `accessToken`, `refreshToken`, and `userId` after Register, Login, and Refresh!

### Auth (Public)

| Method | Endpoint | Description |
|--------|----------|-------------|
| `POST` | `/api/auth/register` | Register a new user, returns access + refresh token |
| `POST` | `/api/auth/login` | Login with email & password, returns access + refresh token |
| `POST` | `/api/auth/refresh` | Exchange valid refresh token for a new token pair (rotates old one) |
| `POST` | `/api/auth/logout` | Revoke the refresh token |

### Users (Protected — Header: `Authorization: Bearer <accessToken>`)

| Method | Endpoint | Access | Description |
|--------|----------|--------|-------------|
| `GET` | `/api/users/me` | `USER`, `ADMIN` | Get currently authenticated user's profile |
| `GET` | `/api/users` | `ADMIN` | List all users |
| `GET` | `/api/users/{id}` | `ADMIN` or owner | Get user by ID |
| `PUT` | `/api/users/{id}` | `ADMIN` or owner | Update user fields (cannot self-change role) |
| `PUT` | `/api/users/{id}/role` | `ADMIN` | Promote/demote a user (`{"role": "ADMIN"}` or `"USER"`) |
| `DELETE` | `/api/users/{id}` | `ADMIN` | Delete user and their refresh tokens |

> **Default Admin (seeded on startup):** `admin@example.com` / `Admin@123` (override via `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `ADMIN_NAME`, `ADMIN_MOBILE` in `application.yml` or environment variables). Public `/api/auth/register` always assigns `USER`. If you already created the `users` table before adding `role`, drop/recreate the table once so Hibernate applies the `role` column cleanly.

## Quick `curl` Test

```bash
# 1. Register
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Jay Parmar",
    "email": "jay@example.com",
    "mobile": "9876543210",
    "password": "Password123",
    "state": "Gujarat",
    "country": "India",
    "hobbies": ["Coding", "Cricket", "Reading"]
  }'

# 2. Login
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email": "jay@example.com", "password": "Password123"}'

# 3. Get current user (replace <ACCESS_TOKEN>)
curl http://localhost:8080/api/users/me \
  -H "Authorization: Bearer <ACCESS_TOKEN>"

# 4. Refresh token (replace <REFRESH_TOKEN>)
curl -X POST http://localhost:8080/api/auth/refresh \
  -H "Content-Type: application/json" \
  -d '{"refreshToken": "<REFRESH_TOKEN>"}'

# 5. Logout
curl -X POST http://localhost:8080/api/auth/logout \
  -H "Content-Type: application/json" \
  -d '{"refreshToken": "<REFRESH_TOKEN>"}'
```

## Interview Practical Checklist (Order to Build Fast)

1. **Dependencies (`pom.xml`)**: Web, Data JPA, Security, Validation, MySQL Driver, JJWT (`api`, `impl`, `jackson`), Lombok.
2. **Entities + Repositories**: `User` (with `@ElementCollection` for `hobbies`) and `RefreshToken` (`token`, `user`, `expiryDate`, `revoked`).
3. **DTOs**: Keep request/response separate so you never leak `password`.
4. **JWT Layer**: `JwtService` (generate/validate access & refresh tokens with `type` claim) -> `CustomUserDetailsService` -> `JwtAuthenticationFilter` -> `SecurityConfig` (stateless, permit `/api/auth/**`, authenticate everything else, `BCryptPasswordEncoder`).
5. **Services + Controllers**: `AuthService`/`AuthController` (register, login, refresh with rotation, logout) and `UserService`/`UserController` (CRUD).
6. **Global Exception Handler**: Handle validation (`400`), auth/token (`401`), not found (`404`), and duplicates (`409`).
7. **Test Flow**: Register -> call `/me` without token (`401`) -> call `/me` with access token (`200`) -> refresh (`200`) -> reuse old refresh token (`401`) -> logout -> refresh again (`401`).
