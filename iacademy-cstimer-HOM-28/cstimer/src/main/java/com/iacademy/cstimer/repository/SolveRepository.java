package com.iacademy.cstimer.repository;

import com.iacademy.cstimer.entity.Solve;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.List;
import java.util.Optional;

@Repository
public interface SolveRepository extends JpaRepository<Solve, Long> {
    List<Solve> findBySessionIdOrderBySolvedAtAscIdAsc(long sessionId);
    Optional<Solve> findByIdAndSessionUserId(long id, long userId);
    Optional<Solve> findByIdAndSessionId(long id, long sessionId);
    long countBySessionId(long sessionId);

    /** One page of a session's solves, newest first (solved_at, then id for solves with the same time). */
    @Query("select s from Solve s where s.session.id = :sessionId order by s.solvedAt desc, s.id desc")
    List<Solve> findNewestFirst(@Param("sessionId") long sessionId, Pageable page);

    /** The page that follows a given solve in the newest-first order: strictly older, ties broken by id. */
    @Query("select s from Solve s where s.session.id = :sessionId "
            + "and (s.solvedAt < :solvedAt or (s.solvedAt = :solvedAt and s.id < :id)) "
            + "order by s.solvedAt desc, s.id desc")
    List<Solve> findNewestFirstAfter(@Param("sessionId") long sessionId, @Param("solvedAt") Date solvedAt,
                                     @Param("id") long id, Pageable page);

    /** Removes every solve of a session in one statement. Returns how many rows were deleted. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Solve s where s.session.id = :sessionId")
    int deleteAllBySessionId(@Param("sessionId") long sessionId);
}
