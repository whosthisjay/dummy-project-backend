package com.example.usermanagement;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthAndUserIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullAuthRefreshRbacAndUserCrudFlow() throws Exception {
        String registerPayload = """
                {
                  "name": "Jay Parmar",
                  "email": "jay@example.com",
                  "mobile": "9876543210",
                  "password": "Password123",
                  "state": "Gujarat",
                  "country": "India",
                  "hobbies": ["Coding", "Cricket", "Reading"]
                }
                """;

        // 1. Register -> always gets USER role
        MvcResult registerResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value("jay@example.com"))
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andExpect(jsonPath("$.user.hobbies[0]").value("Coding"))
                .andExpect(jsonPath("$.user.password").doesNotExist())
                .andReturn();

        JsonNode registerJson = objectMapper.readTree(registerResult.getResponse().getContentAsString());
        String userAccessToken = registerJson.get("accessToken").asText();
        String userRefreshToken = registerJson.get("refreshToken").asText();
        long userId = registerJson.get("user").get("id").asLong();

        // 2. Duplicate email should return 409
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerPayload))
                .andExpect(status().isConflict());

        // 3. Protected route without token -> 401
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());

        // 4. Protected route with refresh token -> 401
        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + userRefreshToken))
                .andExpect(status().isUnauthorized());

        // 5. USER can access own profile (/me and /{id})
        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + userAccessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Jay Parmar"));

        mockMvc.perform(get("/api/users/" + userId)
                        .header("Authorization", "Bearer " + userAccessToken))
                .andExpect(status().isOk());

        // 6. USER cannot list all users, change role, or delete users -> 403
        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + userAccessToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/users/" + userId + "/role")
                        .header("Authorization", "Bearer " + userAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/users/" + userId)
                        .header("Authorization", "Bearer " + userAccessToken))
                .andExpect(status().isForbidden());

        // 7. USER can update own profile
        String updatePayload = """
                {
                  "name": "Jay P.",
                  "state": "Maharashtra",
                  "hobbies": ["Music", "Travel"]
                }
                """;
        mockMvc.perform(put("/api/users/" + userId)
                        .header("Authorization", "Bearer " + userAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Jay P."))
                .andExpect(jsonPath("$.state").value("Maharashtra"))
                .andExpect(jsonPath("$.hobbies[0]").value("Music"));

        // 8. Refresh token rotation
        String refreshPayload = "{\"refreshToken\":\"" + userRefreshToken + "\"}";
        MvcResult refreshResult = mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn();

        JsonNode refreshJson = objectMapper.readTree(refreshResult.getResponse().getContentAsString());
        String newRefreshToken = refreshJson.get("refreshToken").asText();

        // 9. Reusing old refresh token must fail -> 401
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshPayload))
                .andExpect(status().isUnauthorized());

        // 10. Logout revokes new refresh token
        String logoutPayload = "{\"refreshToken\":\"" + newRefreshToken + "\"}";
        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(logoutPayload))
                .andExpect(status().isOk());

        // 11. Refresh after logout must fail -> 401
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(logoutPayload))
                .andExpect(status().isUnauthorized());

        // 12. Login as seeded ADMIN
        String adminLoginPayload = """
                {
                  "email": "admin@example.com",
                  "password": "Admin@123"
                }
                """;
        MvcResult adminLoginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adminLoginPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andReturn();

        String adminAccessToken = objectMapper
                .readTree(adminLoginResult.getResponse().getContentAsString())
                .get("accessToken")
                .asText();

        // 13. ADMIN can list all users
        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + adminAccessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // 14. ADMIN can update user role
        mockMvc.perform(put("/api/users/" + userId + "/role")
                        .header("Authorization", "Bearer " + adminAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));

        // 15. ADMIN can delete user
        mockMvc.perform(delete("/api/users/" + userId)
                        .header("Authorization", "Bearer " + adminAccessToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/users/" + userId)
                        .header("Authorization", "Bearer " + adminAccessToken))
                .andExpect(status().isNotFound());
    }
}
