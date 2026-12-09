package com.rootchronicles.security.repository;

import com.rootchronicles.security.entity.AdminUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface AdminUserRepository extends JpaRepository<AdminUser, Long> {
    @Query("select user from AdminUser user where user.active = true and lower(user.username) = lower(:username)")
    Optional<AdminUser> findActiveByUsernameIgnoringCase(String username);

    boolean existsByUsernameAndActiveTrue(String username);
}
