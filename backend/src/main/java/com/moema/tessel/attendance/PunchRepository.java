package com.moema.tessel.attendance;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PunchRepository extends JpaRepository<Punch, Long> {

    /** The latest punch tells us if someone is clocked in right now. */
    Optional<Punch> findFirstByUserIdOrderByPunchedAtDesc(Long userId);

    List<Punch> findByUserIdAndPunchedAtAfterOrderByPunchedAtDesc(Long userId, Instant after);
}
