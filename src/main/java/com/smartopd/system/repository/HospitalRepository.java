
package com.smartopd.system.repository;

import com.smartopd.system.model.Hospital;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HospitalRepository extends JpaRepository<Hospital, Long> {

    Optional<Hospital> findByEmail(String email);

    boolean existsByEmail(String email);

    // Check whether another hospital already uses this email
    boolean existsByEmailAndIdNot(String email, Long id);

    boolean existsByNameAndCity(String name, String city);

    // Search approved hospitals by name or city
    @Query("""
        SELECT h FROM Hospital h
        WHERE h.status = 'APPROVED'
        AND (
            LOWER(h.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
            OR LOWER(h.city) LIKE LOWER(CONCAT('%', :keyword, '%'))
        )
    """)
    List<Hospital> searchApprovedHospitals(
            @Param("keyword") String keyword
    );
}
