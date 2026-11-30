package com.moema.tessel.security;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.moema.tessel.user.Team;
import com.moema.tessel.user.TeamRepository;
import com.moema.tessel.user.User;
import com.moema.tessel.user.UserRepository;

/** Loads a user by email when someone logs in. Spring Security checks the password. */
@Service
public class TesselUserDetailsService implements UserDetailsService {

    private final UserRepository users;
    private final TeamRepository teams;

    public TesselUserDetailsService(UserRepository users, TeamRepository teams) {
        this.users = users;
        this.teams = teams;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = users.findByEmailIgnoreCase(email == null ? "" : email.trim())
                .orElseThrow(() -> new UsernameNotFoundException("No user with that email"));
        String teamName = teams.findById(user.getTeamId()).map(Team::getName).orElse("");
        return new TesselUserDetails(
                user.getId(),
                user.getEmail(),
                user.getPasswordHash(),
                user.getFullName(),
                user.getRole(),
                user.getTeamId(),
                teamName,
                user.isActive());
    }
}
