package com.example.springdemo.service;

import com.example.springdemo.domain.Task;
import com.example.springdemo.dto.TaskDto;
import com.example.springdemo.repository.TaskRepository;
import com.example.springdemo.security.OwnerIdentity;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class TaskService {

    private final TaskRepository repository;
    private final IpfsService ipfsService;
    private final ObjectMapper mapper = new ObjectMapper();

    public TaskService(TaskRepository repository, IpfsService ipfsService) {
        this.repository = repository;
        this.ipfsService = ipfsService;
    }

    @Cacheable(value = "tasks", key = "'list'")
    public List<Task> listAll() {
        try {
            return repository.findAll();
        } catch (Exception e) {
            // Log error and fallback
            System.err.println("Redis cache error (listAll): " + e.getMessage());
            return repository.findAll();
        }
    }

    @Cacheable(value = "tasks", key = "#id")
    public Optional<Task> findById(String id) {
        try {
            return repository.findById(id);
        } catch (Exception e) {
            System.err.println("Redis cache error (findById): " + e.getMessage());
            return repository.findById(id);
        }
    }

    @CacheEvict(value = "tasks", allEntries = true)
    public Task create(TaskDto dto, String owner) throws Exception {
        return create(dto, new OwnerIdentity(owner, owner));
    }

    @CacheEvict(value = "tasks", allEntries = true)
    public Task create(TaskDto dto, OwnerIdentity owner) throws Exception {
        try {
            String json = mapper.writeValueAsString(dto);
            String cid = ipfsService.add(json);
            Task t = new Task();
            t.setTitle(dto.getTitle());
            t.setDescription(dto.getDescription());
            t.setCid(cid);
            t.setStatus(dto.getStatus());
            t.setOwner(owner.stableKey());
            t.setOwnerLogin(owner.login());
            return repository.save(t);
        } catch (Exception e) {
            System.err.println("Redis cache error (create): " + e.getMessage());
            throw e;
        }
    }

    @CacheEvict(value = "tasks", allEntries = true)
    public Optional<Task> update(String id, TaskDto dto) throws Exception {
        try {
            return repository.findById(id).map(existing -> {
                try {
                    String json = mapper.writeValueAsString(dto);
                    String cid = ipfsService.add(json);
                    existing.setCid(cid);
                    existing.setTitle(dto.getTitle());
                    existing.setDescription(dto.getDescription());
                    existing.setStatus(dto.getStatus());
                    return repository.save(existing);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
        } catch (Exception e) {
            System.err.println("Redis cache error (update): " + e.getMessage());
            throw e;
        }
    }

    @CacheEvict(value = "tasks", allEntries = true)
    public void delete(String id) {
        try {
            repository.deleteById(id);
        } catch (Exception e) {
            System.err.println("Redis cache error (delete): " + e.getMessage());
            throw e;
        }
    }

    // ---- Owner-scoped operations (used by the web/API controllers) ----
    // Lookups match every key in OwnerIdentity.keys() so legacy rows keyed
    // by the mutable login keep working; writes store the stable key and
    // updating a legacy row migrates it.

    public List<Task> listForOwner(String owner) {
        return listForOwner(new OwnerIdentity(owner, owner));
    }

    public List<Task> listForOwner(OwnerIdentity owner) {
        return repository.findByOwnerIn(owner.keys());
    }

    public Optional<Task> findByIdForOwner(String id, String owner) {
        return findByIdForOwner(id, new OwnerIdentity(owner, owner));
    }

    public Optional<Task> findByIdForOwner(String id, OwnerIdentity owner) {
        return repository.findByIdAndOwnerIn(id, owner.keys());
    }

    @CacheEvict(value = "tasks", allEntries = true)
    public Optional<Task> updateForOwner(String id, TaskDto dto, String owner) throws Exception {
        return updateForOwner(id, dto, new OwnerIdentity(owner, owner));
    }

    @CacheEvict(value = "tasks", allEntries = true)
    public Optional<Task> updateForOwner(String id, TaskDto dto, OwnerIdentity owner) throws Exception {
        Optional<Task> existing = repository.findByIdAndOwnerIn(id, owner.keys());
        if (existing.isEmpty()) {
            return Optional.empty();
        }
        Task task = existing.get();
        String json = mapper.writeValueAsString(dto);
        task.setCid(ipfsService.add(json));
        task.setTitle(dto.getTitle());
        task.setDescription(dto.getDescription());
        task.setStatus(dto.getStatus());
        // Opportunistic migration of legacy login-keyed rows.
        task.setOwner(owner.stableKey());
        task.setOwnerLogin(owner.login());
        return Optional.of(repository.save(task));
    }

    @CacheEvict(value = "tasks", allEntries = true)
    public boolean deleteForOwner(String id, String owner) {
        return deleteForOwner(id, new OwnerIdentity(owner, owner));
    }

    @CacheEvict(value = "tasks", allEntries = true)
    public boolean deleteForOwner(String id, OwnerIdentity owner) {
        Optional<Task> existing = repository.findByIdAndOwnerIn(id, owner.keys());
        if (existing.isEmpty()) {
            return false;
        }
        repository.deleteById(id);
        return true;
    }

    public Optional<Task> getTaskByCidForOwner(String cid, String owner) {
        return getTaskByCidForOwner(cid, new OwnerIdentity(owner, owner));
    }

    public Optional<Task> getTaskByCidForOwner(String cid, OwnerIdentity owner) {
        return repository.findByCidAndOwnerIn(cid, owner.keys());
    }

    @Cacheable(value = "ipfs-tasks", key = "#cid")
    public Task getTask(String cid) throws Exception {
        try {
            String json = ipfsService.get(cid);
            return mapper.readValue(json, Task.class);
        } catch (Exception e) {
            System.err.println("Redis cache error (getTask): " + e.getMessage());
            throw e;
        }
    }
}
