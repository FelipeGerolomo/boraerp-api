package com.boraerp.auth.mapper;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.boraerp.auth.dto.CompanySummaryResponse;
import com.boraerp.auth.dto.UserSummaryResponse;
import com.boraerp.company.domain.Company;
import com.boraerp.user.domain.User;

@Component
public class AuthMapper {

	public UserSummaryResponse toUserSummary(User user) {
		return new UserSummaryResponse(user.getId(), user.getFirstName(), user.getLastName(), user.getEmail());
	}

	public CompanySummaryResponse toCompanySummary(Company company) {
		String name = StringUtils.hasText(company.getTradeName()) ? company.getTradeName() : company.getLegalName();
		return new CompanySummaryResponse(company.getId(), name);
	}
}
