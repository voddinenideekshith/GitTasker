package com.example.springdemo.comments;

import com.example.springdemo.domain.TaskNotFoundException;
import com.example.springdemo.repository.TaskRepository;
import com.example.springdemo.security.OwnerIdentity;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Comments are owner-scoped through their task: a caller may only list or
 * add comments on a task that exists and belongs to them. Missing and
 * other-owned tasks both raise {@link TaskNotFoundException} (404) so task
 * existence is not leaked across owners.
 */
@Service
public class CommentService {
    private final CommentRepository repository;
    private final TaskRepository taskRepository;

    public CommentService(CommentRepository repository, TaskRepository taskRepository) {
        this.repository = repository;
        this.taskRepository = taskRepository;
    }

    public Comment addComment(CommentDTO dto, OwnerIdentity owner) {
        requireOwnedTask(dto.getTaskId(), owner);
        Comment c = new Comment(dto.getTaskId(), owner.login(), dto.getContent());
        return repository.save(c);
    }

    public List<Comment> listByTask(String taskId, OwnerIdentity owner) {
        requireOwnedTask(taskId, owner);
        return repository.findByTaskId(taskId);
    }

    private void requireOwnedTask(String taskId, OwnerIdentity owner) {
        if (taskId == null || taskRepository.findByIdAndOwnerIn(taskId, owner.keys()).isEmpty()) {
            throw new TaskNotFoundException(taskId);
        }
    }
}
