package com.example.springdemo.config;

import com.example.springdemo.comments.Comment;
import com.example.springdemo.comments.CommentController;
import com.example.springdemo.comments.CommentService;
import com.example.springdemo.domain.TaskNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Regression tests for the CSRF review finding: cookie-authenticated JSON
 * APIs must reject state-changing requests without a CSRF token, and
 * comment access to a missing/other-owned task must be a 404.
 */
@WebMvcTest(CommentController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "spring.security.oauth2.client.registration.github.client-id=test-client",
        "spring.security.oauth2.client.registration.github.client-secret=test-secret",
        "spring.security.oauth2.client.provider.github.authorization-uri=https://github.com/login/oauth/authorize",
        "spring.security.oauth2.client.provider.github.token-uri=https://github.com/login/oauth/access_token",
        "spring.security.oauth2.client.provider.github.user-info-uri=https://api.github.com/user",
        "spring.security.oauth2.client.provider.github.user-name-attribute=login"
})
class SecurityCsrfTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CommentService commentService;

    private static final String BODY = "{\"taskId\":\"t1\",\"content\":\"hello\"}";

    @Test
    void postCommentWithoutCsrfTokenIsForbidden() throws Exception {
        mockMvc.perform(post("/api/comments")
                        .with(oauth2Login().attributes(a -> {
                            a.put("id", 42);
                            a.put("login", "alice");
                        }))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    void postCommentWithCsrfTokenSucceeds() throws Exception {
        Comment saved = new Comment("t1", "alice", "hello");
        saved.setId("c1");
        when(commentService.addComment(any(), any())).thenReturn(saved);

        mockMvc.perform(post("/api/comments")
                        .with(oauth2Login().attributes(a -> {
                            a.put("id", 42);
                            a.put("login", "alice");
                        }))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isCreated());
    }

    @Test
    void listCommentsForOtherOwnersTaskIs404() throws Exception {
        when(commentService.listByTask(eq("t9"), any()))
                .thenThrow(new TaskNotFoundException("t9"));

        mockMvc.perform(get("/api/comments/task/t9")
                        .with(oauth2Login().attributes(a -> {
                            a.put("id", 42);
                            a.put("login", "alice");
                        })))
                .andExpect(status().isNotFound());
    }
}
