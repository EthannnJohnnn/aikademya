package com.csit321g3.tres.repository;

import com.csit321g3.tres.entity.ModuleProgress;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ModuleProgressRepository
        extends JpaRepository<ModuleProgress, Integer> {

    boolean existsByModuleId(Long moduleId);

    java.util.List<ModuleProgress> findByUserUserId(Integer userId);

    java.util.List<ModuleProgress> findByUserUserIdAndModuleIdOrderByProgressIdAsc(Integer userId, Long moduleId);

    @org.springframework.data.jpa.repository.Query("""
        select p from ModuleProgress p join fetch p.user join fetch p.module
        where p.user.school.schoolId = :schoolId and exists
        (select r from UserRole r where r.user = p.user and r.role.roleName = 'Teacher')
        """)
    java.util.List<ModuleProgress> findSchoolTeacherProgress(Integer schoolId);
}
