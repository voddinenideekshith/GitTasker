package com.example.springdemo.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TaskDtoValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void blankTitleIsRejected() {
        assertFalse(validator.validate(new TaskDto("  ", "d", "pending")).isEmpty());
    }

    @Test
    void unknownStatusIsRejected() {
        assertFalse(validator.validate(new TaskDto("t", "d", "doing")).isEmpty());
    }

    @Test
    void validTaskPasses() {
        assertTrue(validator.validate(new TaskDto("t", "d", "in-progress")).isEmpty());
    }
}
