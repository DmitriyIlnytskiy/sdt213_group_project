package com.university.sis;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Login and role-based access control over HTTP. */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityApiTests {

    @Autowired MockMvc mvc;

    private String login(String user, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + user + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Matcher m = Pattern.compile("\"token\":\"([^\"]+)\"").matcher(body);
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"10452\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void apiRequiresLogin() throws Exception {
        mvc.perform(get("/api/courses")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/student/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void studentCannotUseAdminApi() throws Exception {
        String token = login("10452", "student123");
        mvc.perform(get("/api/admin/audit").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden());
        mvc.perform(get("/api/student/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.student.id").value("10452"))
                .andExpect(jsonPath("$.student.passwordHash").doesNotExist());
    }

    @Test
    void encodedPathCannotBypassRoleCheck() throws Exception {
        String token = login("10452", "student123");
        // %61 decodes to "a": /api/%61dmin/audit is routed to AdminController
        mvc.perform(get(java.net.URI.create("/api/%61dmin/audit")).header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mvc.perform(get(java.net.URI.create("/api/%61dmin/students/55412")).header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        String adminToken = login("admin", "admin123");
        mvc.perform(get(java.net.URI.create("/api/%73tudent/me")).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCannotUseStudentApiButCanUseAdminApi() throws Exception {
        String token = login("admin", "admin123");
        mvc.perform(get("/api/student/me").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/students/55412").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.holds.length()").value(2));
    }

    @Test
    void logoutInvalidatesToken() throws Exception {
        String token = login("10452", "student123");
        mvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mvc.perform(get("/api/student/me").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
    }

    @Test
    void blockedRegistrationReturnsReadableError() throws Exception {
        String token = login("10452", "student123");
        mvc.perform(post("/api/student/register").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"courseCode\":\"CS-401\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Registration blocked: Prerequisite CS-301 not passed."));
    }
}
