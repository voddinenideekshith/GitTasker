package com.example.springdemo.controller;

import com.example.springdemo.service.TaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TaskControllerTest {
    @Mock
    private TaskService service;
    @Mock
    private Model model;
    @Mock
    private RedirectAttributes redirectAttributes;
    @InjectMocks
    private TaskController controller;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void testList() {
        when(service.listForOwner(any(com.example.springdemo.security.OwnerIdentity.class))).thenReturn(List.of());
        String view = controller.list(null, model);
        assertEquals("tasks/index", view);
        verify(model).addAttribute(eq("tasks"), anyList());
    }

    @Test
    void testCreateForm() {
        String view = controller.createForm(model);
        assertEquals("tasks/form", view);
    }

    @Test
    void testEditFormNotFound() {
        when(service.findByIdForOwner(eq("1"), any(com.example.springdemo.security.OwnerIdentity.class))).thenReturn(Optional.empty());
        String view = controller.editForm("1", null, model, redirectAttributes);
        assertEquals("redirect:/tasks", view);
    }

    @Test
    void testListLoadFailureShowsErrorNotEmptyWorkspace() {
        var principal = mock(org.springframework.security.oauth2.core.user.OAuth2User.class);
        when(principal.getAttribute("login")).thenReturn("alice");
        when(principal.getAttribute("id")).thenReturn(42);
        when(service.listForOwner(any(com.example.springdemo.security.OwnerIdentity.class)))
                .thenThrow(new RuntimeException("mongo down"));
        String view = controller.list(principal, model);
        assertEquals("tasks/index", view);
        verify(model).addAttribute(eq("loadError"), eq(true));
        verify(model).addAttribute(eq("error"), anyString());
        // Auth state must stay truthful on failure, not flip to guest.
        verify(model).addAttribute(eq("isAuthenticated"), eq(true));
    }
}
