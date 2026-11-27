package com.healthrecord.healthrecord.service.impl;

import com.healthrecord.healthrecord.dto.MedicationCourseDto;
import com.healthrecord.healthrecord.entity.*;
import com.healthrecord.healthrecord.repository.HealthProfileRepository;
import com.healthrecord.healthrecord.repository.MedicationCourseRepository;
import com.healthrecord.healthrecord.repository.MedicationReminderRepository;
import com.healthrecord.healthrecord.repository.MedicineRepository;
import com.healthrecord.healthrecord.service.MedicationService;
import com.healthrecord.healthrecord.service.ProfileAccessService;
import com.healthrecord.healthrecord.util.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class MedicationServiceImpl implements MedicationService {

    @Autowired private MedicationCourseRepository courseRepository;
    @Autowired private MedicationReminderRepository reminderRepository;
    @Autowired private HealthProfileRepository healthProfileRepository;
    @Autowired private MedicineRepository medicineRepository;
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

    private List<HealthProfile> getAccessibleProfiles(User currentUser) {
        if (currentUser == null) return Collections.emptyList();
        return healthProfileRepository.findAll().stream()
                .filter(p -> {
                    boolean isOwner = p.getUser().getId().equals(currentUser.getId());
                    boolean hasAccess = profileAccessService.getAccessListByProfileId(p.getId()).stream()
                            .anyMatch(access -> access.getUser().getId().equals(currentUser.getId()));
                    return isOwner || hasAccess;
                })
                .collect(Collectors.toList());
    }

    private void applyMedicineToCourse(MedicationCourse course, MedicationCourseDto courseDto) {
        if (courseDto.getMedicineId() != null) {
            Medicine medicine = medicineRepository.findById(courseDto.getMedicineId())
                    .orElseThrow(() -> new IllegalArgumentException("Thuốc không tồn tại"));
            course.setMedicine(medicine);
            course.setCustomMedicineName(null);
            return;
        }
        if (courseDto.getMedicineName() != null && !courseDto.getMedicineName().isBlank()) {
            String medName = courseDto.getMedicineName().trim();
            Medicine approvedMed = medicineRepository.findByNameIgnoreCase(medName)
                    .filter(Medicine::isApproved)
                    .orElse(null);
            if (approvedMed != null) {
                course.setMedicine(approvedMed);
                course.setCustomMedicineName(null);
            } else {
                course.setMedicine(null);
                course.setCustomMedicineName(medName);
            }
            return;
        }
        throw new IllegalArgumentException("Vui lòng chọn hoặc nhập tên thuốc.");
    }

    private List<LocalTime> resolveReminderTimes(String frequency, List<LocalTime> times) {
        if (times != null && !times.isEmpty()) {
            return times;
        }
        List<LocalTime> defaultTimes = new ArrayList<>();
        if ("1 lần/ngày".equalsIgnoreCase(frequency)) {
            defaultTimes.add(LocalTime.of(8, 0));
        } else if ("2 lần/ngày".equalsIgnoreCase(frequency)) {
            defaultTimes.add(LocalTime.of(8, 0));
            defaultTimes.add(LocalTime.of(20, 0));
        } else if ("3 lần/ngày".equalsIgnoreCase(frequency)) {
            defaultTimes.add(LocalTime.of(8, 0));
            defaultTimes.add(LocalTime.of(12, 0));
            defaultTimes.add(LocalTime.of(20, 0));
        } else if ("4 lần/ngày".equalsIgnoreCase(frequency)) {
            defaultTimes.add(LocalTime.of(8, 0));
            defaultTimes.add(LocalTime.of(12, 0));
            defaultTimes.add(LocalTime.of(16, 0));
            defaultTimes.add(LocalTime.of(20, 0));
        } else {
            defaultTimes.add(LocalTime.of(8, 0));
            defaultTimes.add(LocalTime.of(20, 0));
        }
        return defaultTimes;
    }

    @Override
    @Transactional
    public void saveMedicationCourse(MedicationCourseDto courseDto) {
        HealthProfile profile = validateProfileAccess(courseDto.getProfileId(), true);
        if (profile == null) {
            throw new IllegalArgumentException("Hồ sơ không tồn tại hoặc không có quyền truy cập");
        }

        MedicationCourse course = new MedicationCourse();
        course.setHealthProfile(profile);
        applyMedicineToCourse(course, courseDto);
        course.setDosage(courseDto.getDosage());
        course.setFrequency(courseDto.getFrequency());
        course.setTiming(courseDto.getTiming());
        course.setNotes(courseDto.getNotes());
        course.setStartDate(courseDto.getStartDate());

        int duration = Math.max(1, courseDto.getDurationInDays());
        LocalDate endDate = courseDto.getStartDate().plusDays(duration - 1);
        course.setEndDate(endDate);

        if (endDate.isBefore(LocalDate.now())) {
            course.setStatus(MedicationCourse.CourseStatus.COMPLETED);
        } else {
            course.setStatus(MedicationCourse.CourseStatus.ACTIVE);
        }

        MedicationCourse savedCourse = courseRepository.save(course);

        List<LocalTime> times = resolveReminderTimes(courseDto.getFrequency(), courseDto.getReminderTimes());
        List<MedicationReminder> reminders = generateRemindersForCourse(savedCourse, times);
        reminderRepository.saveAll(reminders);
    }

    @Override
    public List<MedicationCourse> findAllCoursesByProfileId(Long profileId) {
        HealthProfile profile = validateProfileAccess(profileId, false);
        if (profile != null) {
            return courseRepository.findByHealthProfileOrderByStartDateDesc(profile);
        }
        return Collections.emptyList();
    }

    @Override
    public List<MedicationReminder> findTodayRemindersByCurrentUser() {
        return findRemindersByProfileAndDate(null, LocalDate.now());
    }

    @Override
    public List<MedicationReminder> findRemindersByProfileAndDate(Long profileId, LocalDate date) {
        User currentUser = SecurityUtils.getCurrentUser();
        if (currentUser == null) return Collections.emptyList();

        LocalDate queryDate = (date != null) ? date : LocalDate.now();
        LocalDateTime startOfDay = queryDate.atStartOfDay();
        LocalDateTime endOfDay = queryDate.atTime(LocalTime.MAX);

        if (profileId != null) {
            HealthProfile profile = validateProfileAccess(profileId, false);
            if (profile != null) {
                return reminderRepository.findByProfileAndReminderTimeBetween(profile, startOfDay, endOfDay);
            }
            return Collections.emptyList();
        } else {
            List<HealthProfile> accessibleProfiles = getAccessibleProfiles(currentUser);
            if (accessibleProfiles.isEmpty()) return Collections.emptyList();
            return reminderRepository.findByProfilesAndReminderTimeBetween(accessibleProfiles, startOfDay, endOfDay);
        }
    }

    @Override
    public MedicationCourse findCourseById(Long id) {
        MedicationCourse course = courseRepository.findById(id).orElse(null);
        if (course == null) return null;

        HealthProfile profile = validateProfileAccess(course.getHealthProfile().getId(), false);
        return (profile != null) ? course : null;
    }

    @Override
    @Transactional
    public void updateMedicationCourse(Long id, MedicationCourseDto courseDto) {
        MedicationCourse course = courseRepository.findById(id).orElse(null);
        if (course == null) {
            throw new IllegalArgumentException("Liệu trình không tồn tại");
        }

        validateProfileAccess(course.getHealthProfile().getId(), true);

        applyMedicineToCourse(course, courseDto);

        course.setDosage(courseDto.getDosage());
        course.setFrequency(courseDto.getFrequency());
        course.setTiming(courseDto.getTiming());
        course.setNotes(courseDto.getNotes());
        course.setStartDate(courseDto.getStartDate());

        int duration = Math.max(1, courseDto.getDurationInDays());
        LocalDate newEndDate = courseDto.getStartDate().plusDays(duration - 1);
        course.setEndDate(newEndDate);

        if (newEndDate.isBefore(LocalDate.now())) {
            course.setStatus(MedicationCourse.CourseStatus.COMPLETED);
        } else {
            course.setStatus(MedicationCourse.CourseStatus.ACTIVE);
        }

        LocalDateTime now = LocalDateTime.now();

        // 1. Giữ nguyên toàn bộ lịch sử trong quá khứ hoặc những cữ đã uống (TAKEN) / đã bỏ qua (SKIPPED).
        // 2. Chỉ loại bỏ các cữ trong tương lai chưa uống (PENDING) để cập nhật lại khung giờ mới.
        course.getReminders().removeIf(r ->
                r.getReminderTime().isAfter(now) && r.getStatus() == MedicationReminder.ReminderStatus.PENDING
        );

        // 3. Tạo các cữ mới cho các ngày từ hôm nay đến newEndDate theo khung giờ mới
        List<LocalTime> times = resolveReminderTimes(courseDto.getFrequency(), courseDto.getReminderTimes());
        LocalDate genStart = courseDto.getStartDate().isBefore(now.toLocalDate()) ? now.toLocalDate() : courseDto.getStartDate();

        LocalDate cur = genStart;
        List<MedicationReminder> futureReminders = new ArrayList<>();
        while (!cur.isAfter(newEndDate)) {
            for (LocalTime t : times) {
                LocalDateTime dt = LocalDateTime.of(cur, t);
                if (dt.isAfter(now)) {
                    MedicationReminder reminder = new MedicationReminder();
                    reminder.setMedicationCourse(course);
                    reminder.setReminderTime(dt);
                    reminder.setStatus(MedicationReminder.ReminderStatus.PENDING);
                    futureReminders.add(reminder);
                }
            }
            cur = cur.plusDays(1);
        }

        course.getReminders().addAll(futureReminders);
        courseRepository.save(course);
    }

    @Override
    public void deleteCourseById(Long id) {
        MedicationCourse course = courseRepository.findById(id).orElse(null);
        if (course != null) {
            validateProfileAccess(course.getHealthProfile().getId(), true);
            courseRepository.deleteById(id);
        }
    }

    @Override
    @Transactional
    public void updateReminderStatus(Long reminderId, MedicationReminder.ReminderStatus status) {
        MedicationReminder reminder = reminderRepository.findById(reminderId).orElse(null);
        if (reminder != null) {
            validateProfileAccess(reminder.getMedicationCourse().getHealthProfile().getId(), true);
            reminder.setStatus(status);
            reminderRepository.save(reminder);
        }
    }

    @Override
    @Transactional
    public void updateBatchReminderStatus(List<Long> reminderIds, MedicationReminder.ReminderStatus status) {
        if (reminderIds == null || reminderIds.isEmpty()) return;
        List<MedicationReminder> reminders = reminderRepository.findAllById(reminderIds);
        for (MedicationReminder r : reminders) {
            validateProfileAccess(r.getMedicationCourse().getHealthProfile().getId(), true);
            r.setStatus(status);
        }
        reminderRepository.saveAll(reminders);
    }

    @Override
    public long countCoursesByProfileId(Long profileId) {
        HealthProfile profile = validateProfileAccess(profileId, false);
        if (profile != null) {
            return courseRepository.countByHealthProfile(profile);
        }
        return 0;
    }

    private List<MedicationReminder> generateRemindersForCourse(MedicationCourse course, List<LocalTime> times) {
        List<MedicationReminder> reminders = new ArrayList<>();
        LocalDate currentDate = course.getStartDate();

        while (!currentDate.isAfter(course.getEndDate())) {
            for (LocalTime time : times) {
                MedicationReminder reminder = new MedicationReminder();
                reminder.setMedicationCourse(course);
                reminder.setReminderTime(LocalDateTime.of(currentDate, time));
                reminder.setStatus(MedicationReminder.ReminderStatus.PENDING);
                reminders.add(reminder);
            }
            currentDate = currentDate.plusDays(1);
        }
        return reminders;
    }
}
