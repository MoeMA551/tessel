package com.moema.tessel.leave;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {

    List<LeaveRequest> findByUserIdOrderByStartDateDesc(Long userId);

    /** One person's requests of one type and status, starting inside a date range (e.g. one year). */
    List<LeaveRequest> findByUserIdAndTypeAndStatusInAndStartDateBetween(
            Long userId, LeaveType type, Collection<LeaveStatus> statuses, LocalDate from, LocalDate to);

    /** How many of a person's requests overlap the given dates. */
    @Query("""
            select count(r) from LeaveRequest r
            where r.userId = :userId
              and r.status in :statuses
              and r.startDate <= :end
              and r.endDate >= :start
            """)
    long countOverlapping(@Param("userId") Long userId,
                          @Param("statuses") Collection<LeaveStatus> statuses,
                          @Param("start") LocalDate start,
                          @Param("end") LocalDate end);

    /** Waiting requests for a team, soonest first. */
    @Query("""
            select r from LeaveRequest r, User u
            where u.id = r.userId
              and u.teamId = :teamId
              and r.status = com.moema.tessel.leave.LeaveStatus.PENDING
            order by r.startDate asc
            """)
    List<LeaveRequest> findPendingForTeam(@Param("teamId") Long teamId);

    /** Decided requests for a team, most recent decision first. */
    @Query("""
            select r from LeaveRequest r, User u
            where u.id = r.userId
              and u.teamId = :teamId
              and r.status in (com.moema.tessel.leave.LeaveStatus.APPROVED, com.moema.tessel.leave.LeaveStatus.DENIED)
            order by r.decidedAt desc
            """)
    List<LeaveRequest> findDecidedForTeam(@Param("teamId") Long teamId);
}
