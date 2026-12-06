package com.mohith.jspiledger.repos;

import com.mohith.jspiledger.model.Idempotency;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IdempotencyRepository extends JpaRepository<Idempotency, String> {

    @Modifying
    @Query("INSERT INTO Idempotency (key,hash,status,time) VALUES (:#{#i.key},:#{#i.hash},:#{#i.status},:#{#i.time}) ON CONFLICT DO NOTHING")
    int insertIfAbsent(@Param("i") Idempotency i);
}
