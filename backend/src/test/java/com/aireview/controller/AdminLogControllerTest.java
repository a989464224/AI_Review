package com.aireview.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aireview.support.AbstractIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** 管理员日志查询接口端到端：鉴权（401/403/200）、size 上限、不接受任意文件路径。 */
class AdminLogControllerTest extends AbstractIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;

    private static final String PASSWORD = "Secret123!";

    @BeforeEach
    void resetData() {
        jdbcTemplate.execute("TRUNCATE TABLE `sys_user_role`");
        jdbcTemplate.execute("TRUNCATE TABLE `sys_user_sso_binding`");
        jdbcTemplate.execute("TRUNCATE TABLE `sys_login_log`");
        jdbcTemplate.execute("TRUNCATE TABLE `user`");
        jdbcTemplate.execute("DELETE FROM `instance_setting` WHERE name = 'GENERAL'");
    }

    @Test
    void unauthenticatedReturns401() throws Exception {
        mockMvc.perform(get("/api/admin/logs")).andExpect(status().isUnauthorized());
    }

    @Test
    void nonAdminReturns403() throws Exception {
        register("root"); // 首个注册用户 = admin
        String userToken = register("bob"); // 普通用户

        mockMvc.perform(get("/api/admin/logs").header("Authorization", "Bearer " + userToken))
            .andExpect(status().isForbidden());
    }

    @Test
    void adminCanQueryLogs() throws Exception {
        String adminToken = register("root");

        mockMvc.perform(get("/api/admin/logs").header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.items").isArray())
            .andExpect(jsonPath("$.data.total").isNumber())
            .andExpect(jsonPath("$.data.page").value(1))
            .andExpect(jsonPath("$.data.size").value(20))
            .andExpect(jsonPath("$.data.hasMore").isBoolean());
    }

    @Test
    void sizeOver100IsCapped() throws Exception {
        String adminToken = register("root");

        mockMvc.perform(get("/api/admin/logs?size=200").header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.size").value(100));
    }

    @Test
    void ignoresArbitraryFilePathParams() throws Exception {
        String adminToken = register("root");

        String body = mockMvc.perform(get("/api/admin/logs?file=../../pom.xml&path=/etc/passwd")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.items").isArray())
            .andReturn().getResponse().getContentAsString();

        // 不能通过参数读到日志目录之外的文件内容
        assertThat(body).doesNotContain("<project", "root:x:");
    }

    private String register(String username) throws Exception {
        ObjectNode node = objectMapper.createObjectNode()
            .put("username", username)
            .put("password", PASSWORD);
        String body = mockMvc.perform(post("/api/auth/register")
                .contentType(APPLICATION_JSON)
                .content(node.toString()))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        JsonNode data = objectMapper.readTree(body).path("data");
        return data.path("accessToken").asText();
    }
}
