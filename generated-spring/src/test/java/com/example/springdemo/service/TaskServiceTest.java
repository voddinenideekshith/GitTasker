package com.example.springdemo.service;

import com.example.springdemo.domain.Task;
import com.example.springdemo.dto.TaskDto;
import com.example.springdemo.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Optional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TaskServiceTest {
    @Mock
    private TaskRepository repository;
    @Mock
    private IpfsService ipfsService;
    @InjectMocks
    private TaskService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @SuppressWarnings("null")
    @Test
    void testCreateTask() throws Exception {
        TaskDto dto = new TaskDto();
        dto.setTitle("Test");
        dto.setDescription("Desc");
        dto.setStatus("pending");
        String owner = "user";
        String cid = "cid123";
        when(ipfsService.add(anyString())).thenReturn(cid);
        Task saved = new Task("1", dto.getTitle(), dto.getDescription(), cid, dto.getStatus(), owner);
        when(repository.save(any(Task.class))).thenReturn(saved);
        Task result = service.create(dto, owner);
        assertEquals(cid, result.getCid());
        assertEquals("Test", result.getTitle());
    }

    @Test
    void testFindById() {
        Task task = new Task("1", "title", "desc", "cid123", "pending", "owner");
        when(repository.findById("1")).thenReturn(Optional.of(task));
        Optional<Task> result = service.findById("1");
        assertTrue(result.isPresent());
        assertEquals("title", result.get().getTitle());
    }

    @Test
    void testListAll() {
        Task t1 = new Task("1", "t1", "d1", "cid1", "pending", "owner");
        Task t2 = new Task("2", "t2", "d2", "cid2", "pending", "owner");
        when(repository.findAll()).thenReturn(List.of(t1, t2));
        List<Task> result = service.listAll();
        assertEquals(2, result.size());
    }

    @Test
    void testListForOwnerOnlyReturnsOwnersTasks() {
        Task mine = new Task("1", "t1", "d1", "cid1", "pending", "alice");
        when(repository.findByOwnerIn(List.of("alice"))).thenReturn(List.of(mine));
        List<Task> result = service.listForOwner("alice");
        assertEquals(1, result.size());
        assertEquals("alice", result.get(0).getOwner());
        verify(repository, never()).findAll();
    }

    @Test
    void testDeleteForOwnerRejectsOtherUsersTask() {
        when(repository.findByIdAndOwnerIn("1", List.of("bob"))).thenReturn(Optional.empty());
        assertFalse(service.deleteForOwner("1", "bob"));
        verify(repository, never()).deleteById(anyString());
    }

    @Test
    void testUpdateForOwnerRejectsOtherUsersTask() throws Exception {
        TaskDto dto = new TaskDto();
        dto.setTitle("x");
        when(repository.findByIdAndOwnerIn("1", List.of("bob"))).thenReturn(Optional.empty());
        assertTrue(service.updateForOwner("1", dto, "bob").isEmpty());
        verify(repository, never()).save(any(Task.class));
    }

    @Test
    void testListForOwnerIdentityMatchesStableAndLegacyKeys() {
        var owner = new com.example.springdemo.security.OwnerIdentity("github:42", "alice");
        Task legacy = new Task("1", "t1", "d1", "cid1", "pending", "alice");
        Task stable = new Task("2", "t2", "d2", "cid2", "pending", "github:42");
        when(repository.findByOwnerIn(List.of("github:42", "alice")))
                .thenReturn(List.of(legacy, stable));
        assertEquals(2, service.listForOwner(owner).size());
    }

    @Test
    void testUpdateForOwnerMigratesLegacyOwnerKey() throws Exception {
        var owner = new com.example.springdemo.security.OwnerIdentity("github:42", "alice");
        Task legacy = new Task("1", "t1", "d1", "cid1", "pending", "alice");
        when(repository.findByIdAndOwnerIn("1", List.of("github:42", "alice")))
                .thenReturn(Optional.of(legacy));
        when(ipfsService.add(anyString())).thenReturn("cid2");
        when(repository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));
        TaskDto dto = new TaskDto();
        dto.setTitle("renamed");
        var result = service.updateForOwner("1", dto, owner);
        assertTrue(result.isPresent());
        assertEquals("github:42", result.get().getOwner());
        assertEquals("alice", result.get().getOwnerLogin());
    }
}
