package com.iacademy.cstimer.repository;

import com.iacademy.cstimer.entity.SolveSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SolveSessionRepository extends JpaRepository<SolveSession, Long> {
    List<SolveSession> findByUserIdOrderByIdAsc(long userId);
    Optional<SolveSession> findByIdAndUserId(long id, long userId);
    boolean existsByUserIdAndName(long userId, String name);
    long countByUserId(long userId);
}
