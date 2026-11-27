package com.healthrecord.healthrecord.repository;

import com.healthrecord.healthrecord.entity.HealthProfile;
import com.healthrecord.healthrecord.entity.Vaccination;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface VaccinationRepository extends JpaRepository<Vaccination, Long> {

    List<Vaccination> findByHealthProfileOrderByVaccinationDateDesc(HealthProfile healthProfile);

    long countByHealthProfile(HealthProfile healthProfile);

    // Nhắc lịch: (1) lịch hẹn SCHEDULED theo ngày hẹn; (2) ngày hẹn mũi kế của mũi đã tiêm,
    // chỉ khi mũi kế tiếp CHƯA được tạo (nếu đã tạo thì đã được nhắc theo (1), tránh nhắc trùng)
    @Query("SELECT v FROM Vaccination v JOIN FETCH v.healthProfile hp JOIN FETCH hp.user u " +
           "WHERE ((v.status = 'SCHEDULED' AND v.vaccinationDate BETWEEN :startDate AND :endDate) " +
           "   OR ((v.status IS NULL OR v.status = 'COMPLETED') AND v.nextDoseDate BETWEEN :startDate AND :endDate " +
           "       AND NOT EXISTS (SELECT 1 FROM Vaccination n WHERE n.healthProfile = v.healthProfile " +
           "                       AND LOWER(TRIM(n.vaccineName)) = LOWER(TRIM(v.vaccineName)) " +
           "                       AND COALESCE(n.doseNumber, 1) > COALESCE(v.doseNumber, 1)))) " +
           "AND (v.lastRemindedDate IS NULL OR v.lastRemindedDate < :today)")
    List<Vaccination> findUpcomingVaccinationsForNotification(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("today") LocalDate today
    );

    List<Vaccination> findByHealthProfile(HealthProfile healthProfile);
}