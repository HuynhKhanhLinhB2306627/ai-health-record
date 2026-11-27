package com.healthrecord.healthrecord.service;

import com.healthrecord.healthrecord.entity.Appointment;
import com.healthrecord.healthrecord.entity.HealthProfile;
import com.healthrecord.healthrecord.entity.MedicationReminder;
import com.healthrecord.healthrecord.entity.User;
import com.healthrecord.healthrecord.repository.AppointmentRepository;
import com.healthrecord.healthrecord.repository.MedicationReminderRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class ReminderSchedulerService {

    @Autowired
    private MedicationReminderRepository reminderRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private com.healthrecord.healthrecord.repository.VaccinationRepository vaccinationRepository;

    @Autowired
    private EmailService emailService;

    @Autowired
    private TelegramNotificationService telegramService;

    @Autowired
    private NotificationService notificationService;

    @Scheduled(fixedRate = 30000) 
    @Transactional
    public void checkAndSendReminders() {
        LocalDateTime now = LocalDateTime.now();
        
        LocalDateTime windowStart = now.minusMinutes(10);
        LocalDateTime windowEnd = now.plusMinutes(30);
        
        List<MedicationReminder> dueReminders = reminderRepository.findByReminderTimeBetween(windowStart, windowEnd);
        
        for (MedicationReminder reminder : dueReminders) {
            if (reminder.getStatus() == MedicationReminder.ReminderStatus.PENDING && !Boolean.TRUE.equals(reminder.isNotified())) {
                try {
                    String profileName = reminder.getMedicationCourse().getHealthProfile().getFullName();
                    String medicineName = reminder.getMedicationCourse().getMedicineName();
                    String dosage = reminder.getMedicationCourse().getDosage();
                    String timing = reminder.getMedicationCourse().getTiming();
                    String timeStr = reminder.getReminderTime().format(DateTimeFormatter.ofPattern("HH:mm"));

                    User user = reminder.getMedicationCourse().getHealthProfile().getUser();

                    if (user != null && user.getTelegramChatId() != null && !user.getTelegramChatId().isBlank()) {
                        try {
                            telegramService.sendMedicationReminder(user.getTelegramChatId(), profileName, medicineName, dosage, timing, timeStr);
                        } catch (Exception te) {
                            System.err.println("[Scheduler] Lỗi gửi Telegram cữ thuốc: " + te.getMessage());
                        }
                    }

                    try {
                        String email = user != null ? user.getEmail() : null;
                        if (email != null && !email.isBlank()) {
                            emailService.sendMedicationReminder(email, profileName, medicineName, dosage, timing, timeStr);
                        }
                    } catch (Exception ee) {
                        System.err.println("[Scheduler] Bỏ qua lỗi gửi Email: " + ee.getMessage());
                    }

                    try {
                        if (user != null) {
                            notificationService.createAndSendNotification(
                                    user,
                                    "🔔 Nhắc uống thuốc: " + medicineName + " (" + dosage + " - " + timing + ") lúc " + timeStr,
                                    "/medications"
                            );
                        }
                    } catch (Exception ne) {
                        System.err.println("[Scheduler] Bỏ qua lỗi gửi Web Notification thuốc: " + ne.getMessage());
                    }

                    reminder.setNotified(true);
                    reminderRepository.save(reminder);
                } catch (Exception e) {
                    System.err.println("[Scheduler] Lỗi khi xử lý cữ thuốc ID " + reminder.getId() + ": " + e.getMessage());
                }
            }
        }

        LocalDateTime apptStart = now.minusMinutes(10);
        LocalDateTime apptEnd = now.plusHours(2);

        List<Appointment> upcomingAppointments = appointmentRepository.findUpcomingAppointmentsForNotification(apptStart, apptEnd);

        for (Appointment appt : upcomingAppointments) {
            try {
                HealthProfile profile = appt.getHealthProfile();
                if (profile == null) continue;
                User user = profile.getUser();
                if (user == null) continue;

                String profileName = profile.getFullName();
                String reason = appt.getReason();
                String doctorName = appt.getDoctorName();
                String location = appt.getLocation();
                String apptTimeStr = appt.getAppointmentDate().format(DateTimeFormatter.ofPattern("HH:mm - dd/MM/yyyy"));

                if (user.getTelegramChatId() != null && !user.getTelegramChatId().isBlank()) {
                    try {
                        telegramService.sendAppointmentNotification(
                                user.getTelegramChatId(),
                                profileName,
                                reason,
                                doctorName,
                                location,
                                apptTimeStr,
                                true
                        );
                    } catch (Exception te) {
                        System.err.println("[Scheduler] Lỗi gửi Telegram nhắc lịch khám: " + te.getMessage());
                    }
                }

                try {
                    notificationService.createAndSendNotification(
                            user,
                            "Nhắc hẹn khám bệnh sắp tới: " + (reason != null ? reason : "Lịch khám") + " (" + apptTimeStr + ")",
                            "/appointments"
                    );
                } catch (Exception ne) {
                    System.err.println("[Scheduler] Lỗi gửi Web notification nhắc lịch khám: " + ne.getMessage());
                }

                appt.setIsNotified(true);
                appointmentRepository.save(appt);
            } catch (Exception e) {
                System.err.println("[Scheduler] Lỗi khi xử lý nhắc lịch hẹn ID " + appt.getId() + ": " + e.getMessage());
            }
        }

        LocalDate today = now.toLocalDate();
        LocalDate threeDaysLater = today.plusDays(3);

        List<com.healthrecord.healthrecord.entity.Vaccination> upcomingVaccinations =
                vaccinationRepository.findUpcomingVaccinationsForNotification(today, threeDaysLater, today);

        for (com.healthrecord.healthrecord.entity.Vaccination vac : upcomingVaccinations) {
            try {
                HealthProfile profile = vac.getHealthProfile();
                if (profile == null) continue;
                User user = profile.getUser();
                if (user == null) continue;

                String profileName = profile.getFullName();
                String vaccineName = vac.getVaccineName();

                boolean isScheduledDose = "SCHEDULED".equalsIgnoreCase(vac.getStatus());
                LocalDate targetDate = isScheduledDose ? vac.getVaccinationDate() : vac.getNextDoseDate();
                if (targetDate == null) continue;

                Integer doseNum = isScheduledDose
                        ? (vac.getDoseNumber() != null ? vac.getDoseNumber() : 1)
                        : (vac.getDoseNumber() != null ? vac.getDoseNumber() + 1 : 2);

                String dueDateStr = targetDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
                long days = java.time.temporal.ChronoUnit.DAYS.between(today, targetDate);
                String remainingDaysStr;
                if (days == 0) {
                    remainingDaysStr = "Hôm nay";
                } else if (days == 1) {
                    remainingDaysStr = "Ngày mai";
                } else {
                    remainingDaysStr = "Còn " + days + " ngày nữa";
                }

                if (user.getTelegramChatId() != null && !user.getTelegramChatId().isBlank()) {
                    try {
                        telegramService.sendVaccinationReminder(
                                user.getTelegramChatId(),
                                profileName,
                                vaccineName,
                                doseNum,
                                dueDateStr,
                                remainingDaysStr,
                                vac.getLocation()
                        );
                    } catch (Exception te) {
                        System.err.println("[Scheduler] Lỗi gửi Telegram nhắc lịch tiêm: " + te.getMessage());
                    }
                }

                try {
                    notificationService.createAndSendNotification(
                            user,
                            "💉 Nhắc lịch hẹn tiêm chủng: " + vaccineName + " (Mũi " + doseNum + " - " + remainingDaysStr + ")",
                            "/vaccinations"
                    );
                } catch (Exception ne) {
                    System.err.println("[Scheduler] Lỗi gửi Web notification tiêm chủng: " + ne.getMessage());
                }

                vac.setLastRemindedDate(today);
                vaccinationRepository.save(vac);
            } catch (Exception e) {
                System.err.println("[Scheduler] Lỗi khi xử lý nhắc lịch tiêm ID " + vac.getId() + ": " + e.getMessage());
            }
        }
    }
}
