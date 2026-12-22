package com.example.springdemo.repository;

import com.example.springdemo.domain.Task;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface TaskRepository extends MongoRepository<Task, String> {
    Optional<Task> findByCid(String cid);
    List<Task> findByOwner(String owner);
    Optional<Task> findByIdAndOwner(String id, String owner);
    Optional<Task> findByCidAndOwner(String cid, String owner);

    // Owner-identity lookups: match the stable github:<id> key and, during
    // migration, legacy rows keyed by the bare login.
    List<Task> findByOwnerIn(Collection<String> owners);
    Optional<Task> findByIdAndOwnerIn(String id, Collection<String> owners);
    Optional<Task> findByCidAndOwnerIn(String cid, Collection<String> owners);
}
