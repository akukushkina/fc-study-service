package com.platform.study.service.repository;

import com.platform.study.service.entity.SessionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.time.Instant;

public interface SessionRepository extends MongoRepository<SessionEntity, String> {

    /** Sessions with the given status that completed in [from, to). */
    @Query("{ 'status': ?0, 'completedAt': { '$gte': ?1, '$lt': ?2 } }")
    Page<SessionEntity> findByStatusCompletedBetween(String status, Instant from, Instant to, Pageable pageable);

    long deleteByUserId(String userId);
}
