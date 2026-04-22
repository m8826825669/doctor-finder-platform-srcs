package com.doctorfinder.auth.repository;

import com.doctorfinder.auth.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * UserRepository — data access layer for User entity.
 * SOLID (SRP): Only persistence operations, no business logic.
 */
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByPhone(String phone);

    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);

    @Modifying
    @Query("UPDATE User u SET u.passwordHash = :passwordHash WHERE u.id = :id")
    int updatePassword(@Param("id") Long id, @Param("passwordHash") String passwordHash);

    @Modifying
    @Query("UPDATE User u SET u.emailVerified = true WHERE u.email = :email")
    int markEmailVerified(@Param("email") String email);

    @Modifying
    @Query("UPDATE User u SET u.status = :status WHERE u.id = :id")
    int updateStatus(@Param("id") Long id, @Param("status") User.AccountStatus status);
}
