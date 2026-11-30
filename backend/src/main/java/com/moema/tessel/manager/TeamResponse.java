package com.moema.tessel.manager;

import java.util.List;

public record TeamResponse(String teamName, List<TeamMemberResponse> members) {
}
