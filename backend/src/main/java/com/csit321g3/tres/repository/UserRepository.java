package com.csit321g3.tres.repository;

import com.csit321g3.tres.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository
        extends JpaRepository<User, Integer> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from User u where u.userId = :id")
    java.util.Optional<User> lockForProgressUpdate(Integer id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from User u where u.userId = :id")
    java.util.Optional<User> lockForCertificateIssuance(Integer id);
    java.util.List<User> findByEmailIgnoreCase(String email);

    @org.springframework.data.jpa.repository.Query("""
        select u from User u where u.school.schoolId = :schoolId and exists
        (select r from UserRole r where r.user = u and r.role.roleName = 'Teacher')
        order by u.email, u.userId
        """)
    java.util.List<User> findTeachersInSchool(Integer schoolId);

    @org.springframework.data.jpa.repository.Query("""
        select count(u) from User u where lower(trim(u.email)) = lower(trim(:email))
        and (:userId is null or u.userId <> :userId)
        """)
    long countOtherUsersWithEmail(String email, Integer userId);
}
