package com.csit321g3.tres.repository;

import com.csit321g3.tres.entity.Certificate;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CertificateRepository extends JpaRepository<Certificate, Integer> {
    java.util.List<Certificate> findByUserUserIdAndAwardModuleIdIsNotNullOrderByCertificateIdDesc(Integer userId);
    java.util.Optional<Certificate> findByUserUserIdAndAwardModuleId(Integer userId, Long moduleId);
    java.util.Optional<Certificate> findByCertificateIdAndUserUserId(Integer certificateId, Integer userId);

    boolean existsByVerificationCode(String verificationCode);
    boolean existsByUser_UserId(Integer userId);

    boolean existsByVerificationCodeAndCertificateIdNot(String verificationCode, Integer certificateId);
}
