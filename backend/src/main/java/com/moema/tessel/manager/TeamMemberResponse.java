package com.moema.tessel.manager;

import com.moema.tessel.user.User;

public record TeamMemberResponse(Long id, String fullName, String email) {

    public static TeamMemberResponse from(User user) {
        return new TeamMemberResponse(user.getId(), user.getFullName(), user.getEmail());
    }
}
