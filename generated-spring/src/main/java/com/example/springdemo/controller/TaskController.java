package com.example.springdemo.controller;

import com.example.springdemo.domain.Task;
import com.example.springdemo.dto.TaskDto;
import com.example.springdemo.security.OwnerIdentity;
import com.example.springdemo.service.TaskService;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import jakarta.validation.Valid;
import org.springframework.validation.BindingResult;

import java.util.List;

@Controller
@RequestMapping("/tasks")
public class TaskController {

    private static final Logger log = LoggerFactory.getLogger(TaskController.class);

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    private static OwnerIdentity ownerOf(OAuth2User principal) {
        return OwnerIdentity.of(principal);
    }

    @GetMapping
    public String list(@AuthenticationPrincipal OAuth2User oauth2User, Model model) {
        try {
            List<Task> tasks = taskService.listForOwner(ownerOf(oauth2User));
            model.addAttribute("tasks", tasks);
            model.addAttribute("isAuthenticated", oauth2User != null);
            if (oauth2User != null) {
                model.addAttribute("userName", oauth2User.getAttribute("login"));
                model.addAttribute("avatarUrl", oauth2User.getAttribute("avatar_url"));
            } else {
                model.addAttribute("userName", "Guest");
                model.addAttribute("avatarUrl", null);
            }
            return "tasks/index";
        } catch (Exception e) {
            // Infrastructure failure must not look like an empty workspace:
            // keep the real auth state and show an explicit error state.
            log.error("Failed to load tasks", e);
            model.addAttribute("tasks", List.of());
            model.addAttribute("loadError", true);
            model.addAttribute("error", "Tasks could not be loaded. Please try again.");
            model.addAttribute("isAuthenticated", oauth2User != null);
            if (oauth2User != null) {
                model.addAttribute("userName", oauth2User.getAttribute("login"));
                model.addAttribute("avatarUrl", oauth2User.getAttribute("avatar_url"));
            } else {
                model.addAttribute("userName", "Guest");
                model.addAttribute("avatarUrl", null);
            }
            return "tasks/index";
        }
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        model.addAttribute("task", new com.example.springdemo.dto.TaskDto());
        return "tasks/form";
    }

    @PostMapping
    public String createFromForm(@Valid @ModelAttribute("task") com.example.springdemo.dto.TaskDto dto, BindingResult bindingResult, 
                                 @AuthenticationPrincipal OAuth2User principal,
                                 RedirectAttributes redirectAttributes, Model model) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("error", bindingResult.getFieldError() != null
                    ? bindingResult.getFieldError().getDefaultMessage() : "Please check the form.");
            return "tasks/form";
        }
        try {
            Task created = taskService.create(dto, ownerOf(principal));
            redirectAttributes.addFlashAttribute("message", 
                "Task created successfully! CID: " + created.getCid());
            return "redirect:/tasks";
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", 
                "Failed to create task. Please try again.");
            return "redirect:/tasks/new";
        }
    }

    @GetMapping("/edit/{id}")
    public String editForm(@PathVariable String id, @AuthenticationPrincipal OAuth2User principal,
                           Model model, RedirectAttributes redirectAttributes) {
        return taskService.findByIdForOwner(id, ownerOf(principal))
                .map(task -> {
                    TaskDto dto = new TaskDto();
                    dto.setTitle(task.getTitle());
                    dto.setDescription(task.getDescription());
                    model.addAttribute("task", dto);
                    model.addAttribute("taskId", id);
                    model.addAttribute("cid", task.getCid());
                    return "tasks/form";
                })
                .orElseGet(() -> {
                    redirectAttributes.addFlashAttribute("error", "Task not found");
                    return "redirect:/tasks";
                });
    }

    @PostMapping("/{id}/update")
    public String updateFromForm(@PathVariable String id,
                                 @Valid @ModelAttribute("task") TaskDto dto, BindingResult bindingResult,
                                 @AuthenticationPrincipal OAuth2User principal,
                                 RedirectAttributes redirectAttributes, Model model) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("taskId", id);
            model.addAttribute("error", bindingResult.getFieldError() != null
                    ? bindingResult.getFieldError().getDefaultMessage() : "Please check the form.");
            return "tasks/form";
        }
        try {
            return taskService.updateForOwner(id, dto, ownerOf(principal))
                    .map(updated -> {
                        redirectAttributes.addFlashAttribute("message", 
                            "Task updated successfully! New CID: " + updated.getCid());
                        return "redirect:/tasks";
                    })
                    .orElseGet(() -> {
                        redirectAttributes.addFlashAttribute("error", "Task not found");
                        return "redirect:/tasks";
                    });
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", 
                "Failed to update task. Please try again.");
            return "redirect:/tasks/edit/" + id;
        }
    }

    @PostMapping("/{id}/delete")
    public String deleteFromForm(@PathVariable String id, @AuthenticationPrincipal OAuth2User principal,
                                 RedirectAttributes redirectAttributes) {
        try {
            boolean deleted = taskService.deleteForOwner(id, ownerOf(principal));
            redirectAttributes.addFlashAttribute(deleted ? "message" : "error",
                deleted ? "Task deleted successfully." : "Task not found");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", 
                "Failed to delete task. Please try again.");
        }
        return "redirect:/tasks";
    }

    @GetMapping("/api")
    @ResponseBody
    public ResponseEntity<?> listApi(@AuthenticationPrincipal OAuth2User principal) {
        try {
            return ResponseEntity.ok(taskService.listForOwner(ownerOf(principal)));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(new ErrorResponse("Failed to load tasks", "Please try again later."));
        }
    }

    @PostMapping("/api")
    @ResponseBody
    public ResponseEntity<?> createApi(@Valid @RequestBody TaskDto dto, @AuthenticationPrincipal OAuth2User principal) throws Exception {
        Task created = taskService.create(dto, ownerOf(principal));
        return ResponseEntity.ok(created);
    }

    @GetMapping("/api/ipfs/{cid}")
    @ResponseBody
    public ResponseEntity<?> getTaskByCid(@PathVariable String cid, @AuthenticationPrincipal OAuth2User principal) {
        try {
            return taskService.getTaskByCidForOwner(cid, ownerOf(principal))
                    .<ResponseEntity<?>>map(ResponseEntity::ok)
                    .orElseGet(() -> ResponseEntity.notFound().build());
        } catch (Exception e) {
            return ResponseEntity.status(500).body(new ErrorResponse("Failed to fetch task from IPFS", "Please try again later."));
        }
    }

    @PutMapping("/api/{id}")
    @ResponseBody
    public ResponseEntity<?> updateApi(@PathVariable String id, @Valid @RequestBody TaskDto dto,
                                       @AuthenticationPrincipal OAuth2User principal) {
        try {
            return taskService.updateForOwner(id, dto, ownerOf(principal))
                    .<ResponseEntity<?>>map(ResponseEntity::ok)
                    .orElseGet(() -> ResponseEntity.notFound().build());
        } catch (Exception e) {
            return ResponseEntity.status(500).body(new ErrorResponse("Failed to update task", "Please try again later."));
        }
    }

    @DeleteMapping("/api/{id}")
    @ResponseBody
    public ResponseEntity<?> deleteApi(@PathVariable String id, @AuthenticationPrincipal OAuth2User principal) {
        try {
            return taskService.deleteForOwner(id, ownerOf(principal))
                    ? ResponseEntity.noContent().build()
                    : ResponseEntity.notFound().build();
        } catch (Exception e) {
            return ResponseEntity.status(500).body(new ErrorResponse("Failed to delete task", "Please try again later."));
        }
    }

    // Exception handler: JSON errors for /tasks/api/** (never an HTML
    // redirect or a silent empty result), flash-message redirect for UI.
    @ExceptionHandler(Exception.class)
    public Object handleException(Exception e, HttpServletRequest request,
                                  RedirectAttributes redirectAttributes) {
        if (request.getRequestURI().startsWith("/tasks/api")) {
            if (e instanceof MethodArgumentNotValidException) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(new ErrorResponse("Validation failed", "Please check the submitted fields."));
            }
            log.error("Unhandled task API error", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new ErrorResponse("Internal server error", "Please try again later."));
        }
        log.error("Unhandled task UI error", e);
        redirectAttributes.addFlashAttribute("error",
            "An unexpected error occurred. Please try again.");
        return "redirect:/tasks";
    }

    // Error Response DTO for API
    static class ErrorResponse {
        private String error;
        private String message;

        public ErrorResponse(String error, String message) {
            this.error = error;
            this.message = message;
        }

        public String getError() { return error; }
        public void setError(String error) { this.error = error; }
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
    }
}
