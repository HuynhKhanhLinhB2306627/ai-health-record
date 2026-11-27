package com.healthrecord.healthrecord.service.impl;

import com.healthrecord.healthrecord.dto.VaccinationDto;
import com.healthrecord.healthrecord.entity.HealthProfile;
import com.healthrecord.healthrecord.entity.User;
import com.healthrecord.healthrecord.entity.Vaccination;
import com.healthrecord.healthrecord.repository.HealthProfileRepository;
import com.healthrecord.healthrecord.repository.VaccinationRepository;
import com.healthrecord.healthrecord.service.ProfileAccessService;
import com.healthrecord.healthrecord.service.VaccinationService;
import com.healthrecord.healthrecord.util.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

@Service
@Transactional
public class VaccinationServiceImpl implements VaccinationService {

    @Autowired private VaccinationRepository vaccinationRepository;
    @Autowired private HealthProfileRepository healthProfileRepository;
    @Autowired private ProfileAccessService profileAccessService;

    
    private HealthProfile validateProfileAccess(Long profileId, boolean requireEditorRole) {
        User currentUser = SecurityUtils.getCurrentUser();
        if (currentUser == null || profileId == null) return null;

        HealthProfile profile = healthProfileRepository.findById(profileId).orElse(null);
        if (profile == null) return null;

        boolean isOwner = profile.getUser().getId().equals(currentUser.getId());

        
        if (isOwner) return profile;

        
        if (requireEditorRole) {
            
            boolean isEditor = profileAccessService.hasEditorAccess(currentUser.getId(), profileId);
            if (!isEditor) {
                throw new SecurityException("Bạn không có quyền chỉnh sửa hồ sơ này.");
            }
        } else {
            
            
            boolean hasAccess = profileAccessService.getAccessListByProfileId(profileId).stream()
                    .anyMatch(access -> access.getUser().getId().equals(currentUser.getId()));

            if (!hasAccess) return null; 
        }

        return profile;
    }

    @Override
    public List<Vaccination> findVaccinationsByProfileId(Long profileId) {
        
        HealthProfile profile = validateProfileAccess(profileId, false);
        if (profile != null) {
            return vaccinationRepository.findByHealthProfileOrderByVaccinationDateDesc(profile);
        }
        return Collections.emptyList();
    }

    @Override
    public void saveVaccination(VaccinationDto dto) {
        Vaccination vaccination;
        HealthProfile profile;

        if (dto.getId() != null) {
            vaccination = vaccinationRepository.findById(dto.getId())
                    .orElseThrow(() -> new IllegalArgumentException("Dữ liệu tiêm chủng không tồn tại"));

            Long profileId = dto.getProfileId() != null 
                    ? dto.getProfileId() 
                    : (vaccination.getHealthProfile() != null ? vaccination.getHealthProfile().getId() : null);

            profile = validateProfileAccess(profileId, true);
            if (profile == null) {
                throw new IllegalArgumentException("Hồ sơ không tồn tại hoặc không có quyền truy cập.");
            }

            if (!vaccination.getHealthProfile().getId().equals(profile.getId())) {
                throw new SecurityException("Dữ liệu không khớp với hồ sơ.");
            }
        } else {
            profile = validateProfileAccess(dto.getProfileId(), true);
            if (profile == null) {
                throw new IllegalArgumentException("Hồ sơ không tồn tại hoặc không có quyền truy cập.");
            }
            vaccination = new Vaccination();
            vaccination.setHealthProfile(profile);
        }

        String status = dto.getStatus() != null && !dto.getStatus().isBlank() ? dto.getStatus() : "COMPLETED";
        int dose = dto.getDoseNumber() != null && dto.getDoseNumber() > 0 ? dto.getDoseNumber() : 1;
        java.time.LocalDate date = dto.getVaccinationDate();
        java.time.LocalDate nextDate = "SCHEDULED".equals(status) ? null : dto.getNextDoseDate();
        validateBusinessRules(profile, dto.getId(), dto.getVaccineName(), dose, status, date, nextDate,
                dto.getId() != null ? vaccination.getVaccinationDate() : null);

        vaccination.setVaccineName(dto.getVaccineName().trim());
        vaccination.setDoseNumber(dose);
        vaccination.setVaccinationDate(date);
        vaccination.setNextDoseDate(nextDate);
        vaccination.setStatus(status);
        vaccination.setLotNumber(dto.getLotNumber());
        vaccination.setManufacturer(dto.getManufacturer());
        vaccination.setDiseasePrevented(dto.getDiseasePrevented());
        vaccination.setReactionNotes(dto.getReactionNotes());
        vaccination.setLocation(dto.getLocation());

        vaccinationRepository.save(vaccination);
    }

    /**
     * Ràng buộc nghiệp vụ sổ tiêm chủng:
     * - COMPLETED: ngày tiêm là ngày thực tế, không được ở tương lai; ngày hẹn mũi kế (nếu có) phải sau ngày tiêm.
     * - SCHEDULED: ngày hẹn không được ở quá khứ (trừ khi giữ nguyên ngày hẹn cũ khi sửa thông tin khác).
     * - Không trùng số mũi của cùng một vắc-xin trong cùng hồ sơ.
     * - Thứ tự thời gian các mũi phải tăng dần theo số mũi.
     */
    private void validateBusinessRules(HealthProfile profile, Long id, String vaccineName, int dose, String status,
                                       java.time.LocalDate date, java.time.LocalDate nextDate,
                                       java.time.LocalDate oldDate) {
        java.time.LocalDate today = java.time.LocalDate.now();
        if (date == null) throw new IllegalArgumentException("Ngày tiêm / ngày hẹn không được để trống.");

        if ("COMPLETED".equals(status)) {
            if (date.isAfter(today)) {
                throw new IllegalArgumentException("Ngày tiêm thực tế không thể ở tương lai. Nếu chưa tiêm, hãy lưu dạng lịch hẹn.");
            }
            if (nextDate != null && !nextDate.isAfter(date)) {
                throw new IllegalArgumentException("Ngày hẹn mũi tiếp theo phải sau ngày tiêm.");
            }
        } else if ("SCHEDULED".equals(status)) {
            boolean unchanged = oldDate != null && oldDate.equals(date);
            if (date.isBefore(today) && !unchanged) {
                throw new IllegalArgumentException("Ngày hẹn tiêm phải từ hôm nay trở đi.");
            }
        } else {
            throw new IllegalArgumentException("Trạng thái mũi tiêm không hợp lệ.");
        }

        String name = vaccineName.trim().toLowerCase();
        for (Vaccination other : vaccinationRepository.findByHealthProfile(profile)) {
            if (id != null && id.equals(other.getId())) continue;
            if (other.getVaccineName() == null || !other.getVaccineName().trim().toLowerCase().equals(name)) continue;
            int otherDose = other.getDoseNumber() != null ? other.getDoseNumber() : 1;
            java.time.LocalDate otherDate = other.getVaccinationDate();
            if (otherDose == dose) {
                throw new IllegalArgumentException("Mũi " + dose + " của vắc-xin này đã có trong sổ tiêm.");
            }
            if (otherDate == null) continue;
            if (otherDose < dose && !otherDate.isBefore(date)) {
                throw new IllegalArgumentException("Ngày của mũi " + dose + " phải sau ngày mũi " + otherDose + ".");
            }
            if (otherDose > dose && !otherDate.isAfter(date)) {
                throw new IllegalArgumentException("Ngày của mũi " + dose + " phải trước ngày mũi " + otherDose + ".");
            }
        }
    }

    @Override
    public Vaccination findVaccinationById(Long id) {
        Vaccination vac = vaccinationRepository.findById(id).orElse(null);
        if (vac == null) return null;

        
        HealthProfile profile = validateProfileAccess(vac.getHealthProfile().getId(), false);
        return (profile != null) ? vac : null;
    }

    @Override
    public void deleteVaccinationById(Long id) {
        Vaccination vac = vaccinationRepository.findById(id).orElse(null);
        if (vac != null) {
            
            validateProfileAccess(vac.getHealthProfile().getId(), true);
            vaccinationRepository.deleteById(id);
        }
    }

    @Override
    public long countVaccinationsByProfileId(Long profileId) {
        HealthProfile profile = validateProfileAccess(profileId, false);
        return (profile != null) ? vaccinationRepository.countByHealthProfile(profile) : 0;
    }
}