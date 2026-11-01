package com.healthrecord.healthrecord.service;

import com.healthrecord.healthrecord.entity.MedicationReminder;
import com.healthrecord.healthrecord.repository.MedicationReminderRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class ReminderSchedulerService {

    @Autowired
    private MedicationReminderRepository reminderRepository;

    @Autowired
    private EmailService emailService;

    @Autowired
    private TelegramNotificationService telegramService;

    @Scheduled(fixedRate = 30000) 
    @Transactional
    public void checkAndSendReminders() {
        LocalDateTime now = LocalDateTime.now();
        
        // Quét các cữ thuốc trong vòng 30 phút tới (kèm dung sai 10 phút trước đó nếu vừa tạo hoặc đến giờ uống)
        LocalDateTime windowStart = now.minusMinutes(10);
        LocalDateTime windowEnd = now.plusMinutes(30);
        
        List<MedicationReminder> dueReminders = reminderRepository.findByReminderTimeBetween(windowStart, windowEnd);
        
        for (MedicationReminder reminder : dueReminders) {
            if (reminder.getStatus() == MedicationReminder.ReminderStatus.PENDING && !Boolean.TRUE.equals(reminder.isNotified())) {
                try {
                    String profileName = reminder.getMedicationCourse().getHealthProfile().getFullName();
                    String medicineName = reminder.getMedicationCourse().getMedicine().getName();
                    String dosage = reminder.getMedicationCourse().getDosage();
                    String timing = reminder.getMedicationCourse().getTiming();
                    String timeStr = reminder.getReminderTime().format(DateTimeFormatter.ofPattern("HH:mm"));

                    com.healthrecord.healthrecord.entity.User user = reminder.getMedicationCourse().getHealthProfile().getUser();

                    // 1. Gửi thông báo Telegram (Độc lập, ưu tiên cao nhất)
                    if (user != null && user.getTelegramChatId() != null && !user.getTelegramChatId().isBlank()) {
                        try {
                            System.out.println("[Scheduler] Đang gửi nhắc nhở Telegram cho chat_id: " + user.getTelegramChatId() + " (Thuốc: " + medicineName + " lúc " + timeStr + ")");
                            boolean sent = telegramService.sendMedicationReminder(user.getTelegramChatId(), profileName, medicineName, dosage, timing, timeStr);
                            System.out.println("[Scheduler] Kết quả gửi Telegram: " + (sent ? "THÀNH CÔNG" : "THẤT BÀI"));
                        } catch (Exception te) {
                            System.err.println("[Scheduler] Lỗi gửi Telegram: " + te.getMessage());
                        }
                    } else {
                        System.out.println("[Scheduler] Người dùng chưa liên kết TelegramChatId cho hồ sơ: " + profileName);
                    }

                    // 2. Gửi Email thông báo (Độc lập trong try-catch riêng để lỗi mail không làm chặn Telegram)
                    try {
                        String email = user != null ? user.getEmail() : null;
                        if (email != null && !email.isBlank()) {
                            System.out.println("[Scheduler] Đang gửi email nhắc nhở đến: " + email);
                            emailService.sendMedicationReminder(email, profileName, medicineName, dosage, timing, timeStr);
                        }
                    } catch (Exception ee) {
                        System.err.println("[Scheduler] Bỏ qua lỗi gửi Email: " + ee.getMessage());
                    }

                    // 3. Đánh dấu cữ thuốc này đã gửi thông báo
                    reminder.setNotified(true);
                    reminderRepository.save(reminder);
                } catch (Exception e) {
                    System.err.println("[Scheduler] Lỗi khi xử lý cữ thuốc ID " + reminder.getId() + ": " + e.getMessage());
                }
            }
        }
    }
}
