package com.boraerp.user.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.boraerp.user.domain.UserStatus;

public interface UserStatusRepository extends JpaRepository<UserStatus, Short> {

	Optional<UserStatus> findByCode(String code);
}
