package com.healthrecord.healthrecord.controller.api;

import com.healthrecord.healthrecord.dto.MedicationCourseDto;
import com.healthrecord.healthrecord.entity.*;
import com.healthrecord.healthrecord.repository.MedicineRepository;
import com.healthrecord.healthrecord.service.HealthProfileService;
import com.healthrecord.healthrecord.service.MedicationService;
import com.healthrecord.healthrecord.service.ProfileAccessService;
import com.healthrecord.healthrecord.util.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/medications")
public class MedicationRestController {

    @Autowired private MedicationService medicationService;
    @Autowired private HealthProfileService healthProfileService;
    @Autowired private ProfileAccessService profileAccessService;
    @Autowired private MedicineRepository medicineRepository;

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<?> getMedicationData(@RequestParam(required = false) Long profileId) {
        User currentUser = SecurityUtils.getCurrentUser();
        if (currentUser == null) return ResponseEntity.status(401).build();

        List<HealthProfile> profiles = healthProfileService.getAllAccessibleProfiles();
        
        Long currentProfileId = profileId;
        if (currentProfileId == null && !profiles.isEmpty()) {
            currentProfileId = profiles.get(0).getId();
        }

        List<MedicationCourse> courses = Collections.emptyList();
        boolean canEdit = false;

        if (currentProfileId != null) {
            courses = medicationService.findAllCoursesByProfileId(currentProfileId);
            HealthProfile profile = healthProfileService.findProfileById(currentProfileId);
            if (profile != null) {
                boolean isOwner = profile.getUser().getId().equals(currentUser.getId());
                boolean isEditor = profileAccessService.hasEditorAccess(currentUser.getId(), currentProfileId);
                canEdit = isOwner || isEditor;
            }
        }

        List<Map<String, Object>> profileList = profiles.stream().map(p -> {
            Map<String, Object> map = new HashMap<>();
            map.put("id", p.getId());
            map.put("profileName", p.getProfileName());
            map.put("fullName", p.getFullName());
            return map;
        }).collect(Collectors.toList());

        Map<String, Object> response = new HashMap<>();
        response.put("courses", courses.stream().map(this::convertCourseToMap).collect(Collectors.toList()));
        response.put("canEdit", canEdit);
        response.put("profiles", profileList);
        response.put("currentProfileId", currentProfileId);
        
        response.put("medicines", medicineRepository.findByIsApprovedTrue().stream().map(m -> {
            Map<String, Object> map = new HashMap<>();
            map.put("id", m.getId());
            map.put("name", m.getName());
            map.put("unit", m.getUnit() != null ? m.getUnit() : "viên");
            return map;
        }).collect(Collectors.toList()));

        return ResponseEntity.ok(response);
    }

    @PostMapping
    public ResponseEntity<?> saveCourse(@RequestBody MedicationCourseDto dto) {
        try {
            if (dto.getId() != null) {
                medicationService.updateMedicationCourse(dto.getId(), dto);
                return ResponseEntity.ok(Map.of("success", true, "message", "Cập nhật liệu trình thành công"));
            } else {
                medicationService.saveMedicationCourse(dto);
                return ResponseEntity.ok(Map.of("success", true, "message", "Thêm liệu trình thành công"));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteCourse(@PathVariable Long id) {
        try {
            medicationService.deleteCourseById(id);
            return ResponseEntity.ok(Map.of("success", true, "message", "Xóa thành công"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/today-reminders")
    public ResponseEntity<?> getTodayReminders(
            @RequestParam(required = false) Long profileId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate queryDate = (date != null) ? date : LocalDate.now();
        List<MedicationReminder> reminders = medicationService.findRemindersByProfileAndDate(profileId, queryDate);
        return ResponseEntity.ok(reminders.stream().map(this::convertReminderToMap).collect(Collectors.toList()));
    }

    @PostMapping("/reminders/{id}/status")
    public ResponseEntity<?> updateReminderStatus(@PathVariable Long id, @RequestBody Map<String, String> payload) {
        try {
            MedicationReminder.ReminderStatus status = MedicationReminder.ReminderStatus.valueOf(payload.get("status"));
            medicationService.updateReminderStatus(id, status);
            return ResponseEntity.ok(Map.of("success", true));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/reminders/batch-status")
    public ResponseEntity<?> updateBatchReminderStatus(@RequestBody Map<String, Object> payload) {
        try {
            List<?> rawIds = (List<?>) payload.get("ids");
            if (rawIds == null || rawIds.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Danh sách cữ thuốc không được để trống"));
            }
            List<Long> ids = rawIds.stream().map(i -> Long.valueOf(i.toString())).collect(Collectors.toList());
            String statusStr = (String) payload.get("status");
            MedicationReminder.ReminderStatus status = MedicationReminder.ReminderStatus.valueOf(statusStr);
            medicationService.updateBatchReminderStatus(ids, status);
            return ResponseEntity.ok(Map.of("success", true, "message", "Cập nhật thành công"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    private Map<String, Object> convertCourseToMap(MedicationCourse c) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", c.getId());
        map.put("medicineName", c.getMedicineName());
        map.put("medicineId", c.getMedicine() != null ? c.getMedicine().getId() : null);
        map.put("unit", c.getUnit());
        map.put("dosage", c.getDosage());
        map.put("frequency", c.getFrequency());
        map.put("timing", c.getTiming());
        map.put("notes", c.getNotes());
        map.put("startDate", c.getStartDate());
        map.put("endDate", c.getEndDate());
        
        LocalDate today = LocalDate.now();
        String currentStatus;
        if (c.getStatus() == MedicationCourse.CourseStatus.STOPPED) {
            currentStatus = "STOPPED";
        } else if (c.getStartDate() != null && c.getStartDate().isAfter(today)) {
            currentStatus = "UPCOMING";
        } else if (c.getEndDate() != null && c.getEndDate().isBefore(today)) {
            currentStatus = "COMPLETED";
        } else {
            currentStatus = "ACTIVE";
        }
        map.put("status", currentStatus);
        
        long duration = java.time.temporal.ChronoUnit.DAYS.between(c.getStartDate(), c.getEndDate()) + 1;
        map.put("duration", duration);

        // Các mốc giờ đã cấu hình
        List<String> reminderTimes = c.getReminders().stream()
                .map(r -> r.getReminderTime().format(DateTimeFormatter.ofPattern("HH:mm")))
                .distinct()
                .sorted()
                .collect(Collectors.toList());
        map.put("reminderTimes", reminderTimes);

        // Thống kê tuân thủ điều trị (Adherence Rate)
        LocalDateTime now = LocalDateTime.now();
        long totalDoses = c.getReminders().size();
        long dueDoses = c.getReminders().stream().filter(r -> r.getReminderTime().isBefore(now)).count();
        long takenDoses = c.getReminders().stream().filter(r -> r.getStatus() == MedicationReminder.ReminderStatus.TAKEN).count();
        int adherenceRate = (dueDoses > 0) ? (int) Math.round((double) takenDoses * 100.0 / dueDoses) : 100;

        map.put("totalDoses", totalDoses);
        map.put("dueDoses", dueDoses);
        map.put("takenDoses", takenDoses);
        map.put("adherenceRate", adherenceRate);

        return map;
    }

    private Map<String, Object> convertReminderToMap(MedicationReminder r) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", r.getId());
        map.put("time", r.getReminderTime().format(DateTimeFormatter.ofPattern("HH:mm")));
        map.put("dateTime", r.getReminderTime().toString());
        map.put("status", r.getStatus());
        map.put("medicineName", r.getMedicationCourse().getMedicineName());
        map.put("unit", r.getMedicationCourse().getUnit());
        map.put("dosage", r.getMedicationCourse().getDosage());
        map.put("timing", r.getMedicationCourse().getTiming());
        map.put("profileName", r.getMedicationCourse().getHealthProfile().getProfileName());
        
        // Cảnh báo quá giờ nếu cữ đã đến trước thời điểm hiện tại mà vẫn PENDING
        boolean isOverdue = r.getStatus() == MedicationReminder.ReminderStatus.PENDING && r.getReminderTime().isBefore(LocalDateTime.now());
        map.put("isOverdue", isOverdue);

        return map;
    }
}
