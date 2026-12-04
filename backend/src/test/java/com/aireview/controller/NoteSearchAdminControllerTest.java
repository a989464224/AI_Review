package com.aireview.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aireview.support.AbstractIntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 重建入口鉴权：匿名 401、非管理员 403。这两个分支由 {@code JwtInterceptor} 在进入控制器前拒绝，
 * 不依赖 ES 在线。管理员 200 路径由 {@code NoteSearchServiceTest} 直接验证 rebuildAll。
 */
class NoteSearchAdminControllerTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "Secret123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String aliceToken;

    @BeforeEach
    void resetData() throws Exception {
        jdbcTemplate.execute("TRUNCATE TABLE `note`");
        jdbcTemplate.execute("TRUNCATE TABLE `note_tombstone`");
        jdbcTemplate.execute("TRUNCATE TABLE `sys_user_role`");
        jdbcTemplate.execute("TRUNCATE TABLE `user`");
        // 占位首用户 → 自动 ADMIN，确保 alice 是 ROLE_USER
        register("first_admin");
        aliceToken = register("alice");
    }

    @Test
    void rebuildRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/admin/notes/search/rebuild"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    void rebuildForbiddenForNonAdmin() throws Exception {
        mockMvc.perform(post("/api/admin/notes/search/rebuild")
                .header("Authorization", bearer(aliceToken)))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value(403));
    }

    private String register(String username) throws Exception {
        ObjectNode credentials = objectMapper.createObjectNode()
            .put("username", username)
            .put("password", PASSWORD);
        String body = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(credentials.toString()))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).path("data").path("accessToken").asText();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
