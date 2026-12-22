package com.example.springdemo.domain;

/**
 * Raised when a task does not exist or does not belong to the caller.
 * Both cases intentionally produce the same 404 so task existence is not
 * leaked across owners.
 */
public class TaskNotFoundException extends RuntimeException {
    public TaskNotFoundException(String taskId) {
        super("Task not found: " + taskId);
    }
}
