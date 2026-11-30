package com.csit321g3.tres.repository;

import com.csit321g3.tres.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository
        extends JpaRepository<User, Integer> {
    java.util.List<User> findByEmailIgnoreCase(String email);

    @org.springframework.data.jpa.repository.Query("""
        select count(u) from User u where lower(trim(u.email)) = lower(trim(:email))
        and (:userId is null or u.userId <> :userId)
        """)
    long countOtherUsersWithEmail(String email, Integer userId);
}
