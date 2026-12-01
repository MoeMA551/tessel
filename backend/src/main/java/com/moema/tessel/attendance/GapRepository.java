package com.moema.tessel.attendance;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GapRepository extends JpaRepository<Gap, Long> {

    List<Gap> findByUserIdAndCreatedAtAfterOrderByCreatedAtDesc(Long userId, Instant after);

    boolean existsByShiftIdAndType(Long shiftId, GapType type);

    /** Explanations waiting for this team's manager, oldest first. */
    @Query("""
            select g from Gap g, User u
            where u.id = g.userId
              and u.teamId = :teamId
              and g.status = com.moema.tessel.attendance.GapStatus.JUSTIFIED
            order by g.justifiedAt asc
            """)
    List<Gap> findJustifiedForTeam(@Param("teamId") Long teamId);
}
