package com.example.springdemo.comments;

import com.example.springdemo.domain.Task;
import com.example.springdemo.domain.TaskNotFoundException;
import com.example.springdemo.repository.TaskRepository;
import com.example.springdemo.security.OwnerIdentity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CommentServiceTest {
    private CommentRepository repository;
    private TaskRepository taskRepository;
    private CommentService service;
    private final OwnerIdentity alice = new OwnerIdentity("github:42", "alice");

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(CommentRepository.class);
        taskRepository = Mockito.mock(TaskRepository.class);
        service = new CommentService(repository, taskRepository);
    }

    private CommentDTO dto(String taskId) {
        CommentDTO dto = new CommentDTO();
        dto.setTaskId(taskId);
        dto.setAuthor("spoofed");
        dto.setContent("hello");
        return dto;
    }

    @Test
    void addComment_onOwnTask_savesWithLoginAuthor() {
        when(taskRepository.findByIdAndOwnerIn("t1", alice.keys()))
                .thenReturn(Optional.of(new Task("t1", "x", "y", "cid", "pending", "github:42")));
        when(repository.save(any(Comment.class))).thenAnswer(inv -> {
            Comment c = inv.getArgument(0);
            c.setId("c1");
            return c;
        });

        Comment result = service.addComment(dto("t1"), alice);

        assertThat(result.getId()).isEqualTo("c1");
        assertThat(result.getAuthor()).isEqualTo("alice");
    }

    @Test
    void addComment_onOtherOwnersTask_rejected404() {
        // Task exists but belongs to someone else: owner-scoped lookup is empty.
        when(taskRepository.findByIdAndOwnerIn("t9", alice.keys())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.addComment(dto("t9"), alice))
                .isInstanceOf(TaskNotFoundException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void listByTask_onOwnTask_returnsComments() {
        when(taskRepository.findByIdAndOwnerIn("t1", alice.keys()))
                .thenReturn(Optional.of(new Task("t1", "x", "y", "cid", "pending", "alice")));
        when(repository.findByTaskId("t1")).thenReturn(List.of(new Comment("t1", "alice", "note")));

        var list = service.listByTask("t1", alice);
        assertThat(list).hasSize(1);
        assertThat(list.get(0).getAuthor()).isEqualTo("alice");
    }

    @Test
    void listByTask_onMissingOrOtherOwnersTask_rejected404() {
        when(taskRepository.findByIdAndOwnerIn("nope", alice.keys())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.listByTask("nope", alice))
                .isInstanceOf(TaskNotFoundException.class);
        verify(repository, never()).findByTaskId(any());
    }
}
