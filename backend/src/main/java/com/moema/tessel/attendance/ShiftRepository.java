package com.moema.tessel.attendance;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShiftRepository extends JpaRepository<Shift, Long> {

    /**
     * Shifts that have started by {@code latestStart} and haven't ended at {@code now}, earliest first.
     * With latestStart = now + 2h this finds the shift a clock-in belongs to (you may clock in early).
     * With latestStart = now it finds the shift happening right now.
     */
    @Query("""
            select s from Shift s
            where s.userId = :userId
              and s.startAt <= :latestStart
              and s.endAt > :now
            order by s.startAt asc
            """)
    List<Shift> findOpen(@Param("userId") Long userId,
                         @Param("latestStart") Instant latestStart,
                         @Param("now") Instant now);

    Optional<Shift> findFirstByUserIdAndStartAtAfterOrderByStartAtAsc(Long userId, Instant after);

    boolean existsByUserIdAndStartAtBetween(Long userId, Instant from, Instant to);

    /** Shifts that ended (in the last few days) with no clock-in and no "missed" gap yet. */
    @Query("""
            select s from Shift s
            where s.endAt < :now
              and s.endAt > :since
              and not exists (
                  select p from Punch p
                  where p.shiftId = s.id and p.type = com.moema.tessel.attendance.PunchType.IN)
              and not exists (
                  select g from Gap g
                  where g.shiftId = s.id and g.type = com.moema.tessel.attendance.GapType.MISSED)
            """)
    List<Shift> findMissed(@Param("now") Instant now, @Param("since") Instant since);
}
