package com.moema.tessel.auth;

import com.moema.tessel.security.TesselUserDetails;

public record MeResponse(Long id, String fullName, String email, String role, String teamName) {

    public static MeResponse from(TesselUserDetails user) {
        return new MeResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole().name(),
                user.getTeamName());
    }
}
