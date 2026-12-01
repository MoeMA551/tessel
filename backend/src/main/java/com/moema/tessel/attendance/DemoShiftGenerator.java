package com.moema.tessel.attendance;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.moema.tessel.user.Role;
import com.moema.tessel.user.Team;
import com.moema.tessel.user.TeamRepository;
import com.moema.tessel.user.User;
import com.moema.tessel.user.UserRepository;

/**
 * Demo only: keeps a two-week rota for every team, so the live demo always has shifts.
 * Pattern per person and day: early (07:00-15:00), late (15:00-23:00), early, day off.
 * It is based on the calendar date, so running it again never changes existing days.
 * Turn it off with tessel.demo.generate-shifts=false. Sprint 5 replaces it with rotas built by managers.
 */
@Component
@ConditionalOnProperty(name = "tessel.demo.generate-shifts", havingValue = "true", matchIfMissing = true)
public class DemoShiftGenerator {

    private static final Logger log = LoggerFactory.getLogger(DemoShiftGenerator.class);
    private static final int DAYS_AHEAD = 14;
    private static final LocalTime EARLY_START = LocalTime.of(7, 0);
    private static final LocalTime LATE_START = LocalTime.of(15, 0);
    private static final long SHIFT_HOURS = 8;

    private final TeamRepository teams;
    private final UserRepository users;
    private final SiteRepository sites;
    private final ShiftRepository shifts;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public DemoShiftGenerator(TeamRepository teams, UserRepository users, SiteRepository sites,
                              ShiftRepository shifts, TransactionTemplate transaction, Clock clock) {
        this.teams = teams;
        this.users = users;
        this.sites = sites;
        this.shifts = shifts;
        this.transaction = transaction;
        this.clock = clock;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        generate();
    }

    /** Every hour, so the two weeks keep rolling forward. */
    @Scheduled(cron = "0 5 * * * *")
    public void hourly() {
        generate();
    }

    public void generate() {
        Integer created = transaction.execute(status -> {
            int count = 0;
            for (Team team : teams.findAll()) {
                Site site = sites.findById(team.getSiteId()).orElse(null);
                if (site == null) {
                    continue;
                }
                count += generateForTeam(team, site);
            }
            return count;
        });
        if (created != null && created > 0) {
            log.info("Demo rota: created {} shifts", created);
        }
    }

    private int generateForTeam(Team team, Site site) {
        ZoneId zone = site.zone();
        LocalDate today = LocalDate.now(clock.withZone(zone));
        List<User> people = users.findByTeamIdAndRoleOrderByFullNameAsc(team.getId(), Role.EMPLOYEE);
        int created = 0;
        for (int i = 0; i < people.size(); i++) {
            User person = people.get(i);
            if (!person.isActive()) {
                continue;
            }
            for (int d = 0; d < DAYS_AHEAD; d++) {
                LocalDate day = today.plusDays(d);
                LocalTime start = startFor(i, day);
                if (start == null) {
                    continue; // day off
                }
                Instant dayStart = day.atStartOfDay(zone).toInstant();
                Instant dayEnd = day.plusDays(1).atStartOfDay(zone).toInstant();
                if (shifts.existsByUserIdAndStartAtBetween(person.getId(), dayStart, dayEnd)) {
                    continue;
                }
                Instant startAt = day.atTime(start).atZone(zone).toInstant();
                shifts.save(new Shift(person.getId(), site.getId(), startAt, startAt.plusSeconds(SHIFT_HOURS * 3600)));
                created++;
            }
        }
        return created;
    }

    /** early, late, early, off - shifted per person so the team covers every day. */
    private static LocalTime startFor(int personIndex, LocalDate day) {
        long slot = Math.floorMod(day.toEpochDay() + personIndex, 4);
        if (slot == 3) {
            return null;
        }
        return slot == 1 ? LATE_START : EARLY_START;
    }
}
