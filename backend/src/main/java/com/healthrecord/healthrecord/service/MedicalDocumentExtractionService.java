package com.healthrecord.healthrecord.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthrecord.healthrecord.entity.Document;
import com.healthrecord.healthrecord.entity.HealthProfile;
import com.healthrecord.healthrecord.entity.User;
import com.healthrecord.healthrecord.repository.DocumentRepository;
import com.healthrecord.healthrecord.util.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

@Service
public class MedicalDocumentExtractionService {

    @Value("${gemini.api.key:}")
    private String apiKey;

    @Value("${gemini.api.url}")
    private String apiUrl;

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private BodyMetricService bodyMetricService;

    @Autowired
    private MedicationService medicationService;

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private VaccinationService vaccinationService;

    @Autowired
    private InsuranceCardService insuranceCardService;

    @Autowired
    private ProfileAccessService profileAccessService;

    @Autowired
    private com.healthrecord.healthrecord.repository.MedicineRepository medicineRepository;

    @Autowired
    private com.healthrecord.healthrecord.repository.HealthProfileRepository healthProfileRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    public static final String UPLOAD_DIRECTORY = "uploads";
    private static final long MAX_OCR_FILE_SIZE_BYTES = 20L * 1024 * 1024; // 20MB

    /**
     * Kiểm tra quyền truy cập của người dùng hiện tại đối với hồ sơ sức khỏe
     */
    private HealthProfile validateProfileAccess(Long profileId, boolean requireEditorRole) {
        User currentUser = SecurityUtils.getCurrentUser();
        if (currentUser == null || profileId == null) {
            throw new SecurityException("Vui lòng đăng nhập để thực hiện thao tác này.");
        }

        HealthProfile profile = healthProfileRepository.findById(profileId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hồ sơ sức khỏe với ID: " + profileId));

        boolean isOwner = profile.getUser() != null && profile.getUser().getId().equals(currentUser.getId());
        if (isOwner) {
            return profile;
        }

        if (requireEditorRole) {
            boolean isEditor = profileAccessService.hasEditorAccess(currentUser.getId(), profileId);
            if (!isEditor) {
                throw new SecurityException("Bạn không có quyền chỉnh sửa trên hồ sơ này.");
            }
        } else {
            boolean hasAccess = profileAccessService.getAccessListByProfileId(profileId).stream()
                    .anyMatch(access -> access.getUser() != null && access.getUser().getId().equals(currentUser.getId()));
            if (!hasAccess) {
                throw new SecurityException("Bạn không có quyền truy cập hồ sơ này.");
            }
        }

        return profile;
    }

    /**
     * Kiểm tra quyền trên tài liệu gốc và hồ sơ đích (nếu có chuyển hồ sơ)
     */
    private Document validateDocumentAndTargetProfile(Long documentId, Long targetProfileId, boolean requireEditorRole) {
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài liệu với ID: " + documentId));

        Long docProfileId = document.getHealthProfile() != null ? document.getHealthProfile().getId() : null;
        validateProfileAccess(docProfileId, requireEditorRole);

        if (targetProfileId != null && !targetProfileId.equals(docProfileId)) {
            validateProfileAccess(targetProfileId, true);
        }

        return document;
    }

    /**
     * Kích hoạt trích xuất thông tin OCR & Phân tích y tế từ tài liệu
     */
    public Document extractDocument(Long documentId) throws Exception {
        Document document = validateDocumentAndTargetProfile(documentId, null, true);

        if (apiKey == null || apiKey.trim().isEmpty()) {
            document.setExtractionStatus(Document.ExtractionStatus.FAILED);
            document.setErrorMessage("Chưa cấu hình GEMINI_API_KEY.");
            return documentRepository.saveAndFlush(document);
        }

        Path filePath = Paths.get(UPLOAD_DIRECTORY, document.getFilePath());
        if (!Files.exists(filePath)) {
            document.setExtractionStatus(Document.ExtractionStatus.FAILED);
            document.setErrorMessage("Tệp tin tài liệu không tồn tại trên hệ thống lưu trữ.");
            return documentRepository.saveAndFlush(document);
        }

        long fileSize = Files.size(filePath);
        if (fileSize > MAX_OCR_FILE_SIZE_BYTES) {
            document.setExtractionStatus(Document.ExtractionStatus.FAILED);
            document.setErrorMessage("Tệp tin vượt quá dung lượng hỗ trợ quét AI trực tiếp (tối đa 20MB).");
            return documentRepository.saveAndFlush(document);
        }

        String mimeType = determineMimeType(document.getFilePath());
        if (mimeType == null) {
            document.setExtractionStatus(Document.ExtractionStatus.FAILED);
            document.setErrorMessage("Định dạng tệp không được hỗ trợ để nhận diện OCR (chỉ hỗ trợ PNG, JPG, JPEG, WEBP, PDF).");
            return documentRepository.saveAndFlush(document);
        }

        document.setExtractionStatus(Document.ExtractionStatus.PROCESSING);
        document.setErrorMessage(null);
        document = documentRepository.saveAndFlush(document);

        try {
            byte[] fileBytes = Files.readAllBytes(filePath);
            String base64Data = Base64.getEncoder().encodeToString(fileBytes);

            String prompt = buildMedicalExtractionPrompt();
            String rawResponse = callGeminiVision(prompt, base64Data, mimeType);

            String cleanedJson = cleanupModelText(rawResponse);
            JsonNode rootNode = objectMapper.readTree(cleanedJson);

            // Phân loại tài liệu
            String docTypeStr = rootNode.path("documentType").asText("OTHER");
            Document.DocumentType docType;
            try {
                docType = Document.DocumentType.valueOf(docTypeStr.toUpperCase(Locale.ROOT));
            } catch (Exception e) {
                docType = Document.DocumentType.OTHER;
            }

            String summary = rootNode.path("summary").asText(null);
            String ocrRawText = rootNode.path("ocrRawText").asText(null);

            document.setDocumentType(docType);
            document.setSummary(summary);
            document.setOcrRawText(ocrRawText);
            document.setExtractedJson(cleanedJson);
            document.setExtractionStatus(Document.ExtractionStatus.COMPLETED);
            document.setErrorMessage(null);

            return documentRepository.saveAndFlush(document);

        } catch (Exception ex) {
            ex.printStackTrace();
            document.setExtractionStatus(Document.ExtractionStatus.FAILED);
            document.setErrorMessage("Lỗi trong quá trình AI phân tích tài liệu: " + ex.getMessage());
            return documentRepository.saveAndFlush(document);
        }
    }

    private String determineMimeType(String fileName) {
        if (fileName == null) return null;
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".pdf")) return "application/pdf";
        return null;
    }

    private String callGeminiVision(String prompt, String base64Data, String mimeType) throws Exception {
        Map<String, Object> textPart = new HashMap<>();
        textPart.put("text", prompt);

        Map<String, Object> inlineData = new HashMap<>();
        inlineData.put("mime_type", mimeType);
        inlineData.put("data", base64Data);

        Map<String, Object> filePart = new HashMap<>();
        filePart.put("inline_data", inlineData);

        Map<String, Object> content = new HashMap<>();
        content.put("parts", List.of(textPart, filePart));

        Map<String, Object> generationConfig = new HashMap<>();
        generationConfig.put("responseMimeType", "application/json");
        generationConfig.put("temperature", 0.1);

        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("contents", Collections.singletonList(content));
        requestBody.put("generationConfig", generationConfig);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<Map<String, Object>> requestEntity = new HttpEntity<>(requestBody, headers);

        List<String> candidateUrls = getCandidateUrls();
        Exception lastException = null;

        for (String targetUrl : candidateUrls) {
            String fullUrl = targetUrl.endsWith("key=") ? (targetUrl + apiKey) : (targetUrl + "?key=" + apiKey);
            int maxRetries = 2;

            for (int attempt = 0; attempt <= maxRetries; attempt++) {
                try {
                    ResponseEntity<String> response = restTemplate.postForEntity(fullUrl, requestEntity, String.class);

                    JsonNode root = objectMapper.readTree(response.getBody());
                    JsonNode candidates = root.path("candidates");
                    if (!candidates.isArray() || candidates.isEmpty()) {
                        throw new IllegalStateException("Gemini không trả về kết quả phân tích hợp lệ.");
                    }

                    JsonNode textNode = candidates.get(0).path("content").path("parts").get(0).path("text");
                    if (textNode.isMissingNode() || textNode.asText().trim().isEmpty()) {
                        throw new IllegalStateException("Gemini trả về nội dung rỗng.");
                    }

                    return textNode.asText();

                } catch (Exception e) {
                    lastException = e;
                    String errMsg = e.getMessage() != null ? e.getMessage().toLowerCase(Locale.ROOT) : "";

                    // Nếu gặp 503 / 429 (quá tải), retry rồi chuyển model dự phòng
                    if (errMsg.contains("503") || errMsg.contains("429") || errMsg.contains("unavailable")
                            || errMsg.contains("high demand") || errMsg.contains("resource_exhausted")) {
                        System.err.println("Gemini model tại [" + targetUrl + "] đang quá tải. Đang xử lý fallback...");
                        if (attempt < maxRetries) {
                            try {
                                Thread.sleep(1500L * (attempt + 1));
                            } catch (InterruptedException ie) {
                                Thread.currentThread().interrupt();
                            }
                            continue;
                        }
                        break;
                    }

                    // Nếu gặp 404 (Model không tồn tại / deprecated) hoặc 400 -> chuyển sang model dự phòng tiếp theo
                    if (errMsg.contains("404") || errMsg.contains("not found") || errMsg.contains("not supported")) {
                        System.err.println("Gemini model tại [" + targetUrl + "] không khả dụng (404). Chuyển sang model dự phòng...");
                        break;
                    }

                    // Nếu lỗi xác thực 401/403 thì dừng ngay
                    throw e;
                }
            }
        }

        throw lastException != null ? lastException : new Exception("Không thể kết nối đến dịch vụ AI sau khi thử các model dự phòng.");
    }

    private List<String> getCandidateUrls() {
        List<String> urls = new ArrayList<>();
        if (apiUrl != null && !apiUrl.isBlank()) {
            urls.add(apiUrl.trim());
        }

        String baseUrl = "https://generativelanguage.googleapis.com/v1beta/models/";
        String suffix = ":generateContent?key=";
        List<String> fallbackModels = List.of("gemini-2.5-flash", "gemini-2.0-flash", "gemini-1.5-flash");

        for (String m : fallbackModels) {
            String candidate = baseUrl + m + suffix;
            if (!urls.contains(candidate)) {
                urls.add(candidate);
            }
        }
        return urls;
    }

    private String buildMedicalExtractionPrompt() {
        return "Bạn là trợ lý AI y tế chuyên nghiệp có khả năng đọc OCR và trích xuất thông tin có cấu trúc từ tài liệu y tế (phiếu xét nghiệm, đơn thuốc, phiếu khám, giấy ra viện, sổ tiêm chủng, thẻ bảo hiểm y tế).\n"
                + "Hãy phân tích hình ảnh/tài liệu được cung cấp và trích xuất dữ liệu chính xác sang định dạng JSON.\n"
                + "YÊU CẦU QUAN TRỌNG:\n"
                + "1. Chỉ trả về DUY NHẤT một chuỗi JSON hợp lệ. Không viết lời mở đầu, không viết lời kết, không bọc trong ```json ```.\n"
                + "2. 'documentType' PHẢI là một trong các giá trị: 'LAB_TEST' (nếu là kết quả xét nghiệm máu/nước tiểu/sinh hóa), 'PRESCRIPTION' (nếu là toa thuốc/đơn thuốc), 'MEDICAL_EXAM' (nếu là phiếu khám bệnh, giấy ra viện, tóm tắt bệnh án), 'VACCINATION' (nếu là giấy tiêm chủng), 'INSURANCE' (nếu là thẻ BHYT), hoặc 'OTHER'.\n"
                + "3. Đối với các chỉ số sinh hóa tim mạch / xét nghiệm:\n"
                + "   - glucose: mức phân loại (1: bình thường [< 6.1 mmol/L hoặc < 110 mg/dL], 2: trên bình thường [6.1 - 6.9 mmol/L], 3: cao [>= 7.0 mmol/L]). Nếu không có xét nghiệm đường huyết, để null.\n"
                + "   - cholesterol: mức phân loại (1: bình thường [< 5.2 mmol/L hoặc < 200 mg/dL], 2: trên bình thường [5.2 - 6.2 mmol/L], 3: cao [>= 6.2 mmol/L]). Nếu không có xét nghiệm mỡ máu, để null.\n"
                + "4. Nếu trường nào không có thông tin trong tài liệu, hãy để giá trị null.\n"
                + "\nSCHEMA JSON BẮT BUỘC:\n"
                + "{\n"
                + "  \"documentType\": \"LAB_TEST | PRESCRIPTION | MEDICAL_EXAM | VACCINATION | INSURANCE | OTHER\",\n"
                + "  \"documentDate\": \"YYYY-MM-DD hoặc null\",\n"
                + "  \"facilityName\": \"Tên bệnh viện hoặc phòng khám hoặc null\",\n"
                + "  \"doctorName\": \"Tên bác sĩ hoặc null\",\n"
                + "  \"patientName\": \"Tên bệnh nhân trên tài liệu hoặc null\",\n"
                + "  \"summary\": \"Tóm tắt 1-2 câu ngắn gọn về tài liệu này bằng tiếng Việt\",\n"
                + "  \"ocrRawText\": \"Toàn bộ nội dung văn bản đọc được từ tài liệu\",\n"
                + "  \"metrics\": {\n"
                + "    \"heightInCm\": null,\n"
                + "    \"weightInKg\": null,\n"
                + "    \"systolicBp\": null,\n"
                + "    \"diastolicBp\": null,\n"
                + "    \"glucose\": null,\n"
                + "    \"glucoseValue\": null,\n"
                + "    \"cholesterol\": null,\n"
                + "    \"cholesterolValue\": null,\n"
                + "    \"smoking\": null,\n"
                + "    \"alcohol\": null,\n"
                + "    \"physicalActivity\": null,\n"
                + "    \"otherLabResults\": [\n"
                + "      { \"name\": \"Tên xét nghiệm\", \"value\": \"Giá trị đo\", \"unit\": \"Đơn vị\", \"normalRange\": \"Khoảng tham chiếu\", \"status\": \"Bình thường | Cao | Thấp\" }\n"
                + "    ]\n"
                + "  },\n"
                + "  \"medications\": [\n"
                + "    {\n"
                + "      \"medicineName\": \"Tên thuốc\",\n"
                + "      \"dosage\": \"Hàm lượng (ví dụ 500mg, 10ml)\",\n"
                + "      \"quantity\": 30,\n"
                + "      \"unit\": \"viên / gói / chai\",\n"
                + "      \"durationInDays\": 10,\n"
                + "      \"morningDose\": \"1\",\n"
                + "      \"noonDose\": \"0\",\n"
                + "      \"afternoonDose\": \"0\",\n"
                + "      \"eveningDose\": \"1\",\n"
                + "      \"timing\": \"Uống sau ăn\",\n"
                + "      \"instructions\": \"Cách dùng cụ thể\"\n"
                + "    }\n"
                + "  ],\n"
                + "  \"appointment\": {\n"
                + "    \"appointmentDate\": \"YYYY-MM-DD\",\n"
                + "    \"doctorName\": \"Tên bác sĩ\",\n"
                + "    \"location\": \"Nơi khám\",\n"
                + "    \"reason\": \"Lý do khám\",\n"
                + "    \"diagnosis\": \"Chẩn đoán bệnh\",\n"
                + "    \"doctorNote\": \"Lời dặn hoặc chỉ định điều trị\"\n"
                + "  },\n"
                + "  \"vaccination\": {\n"
                + "    \"vaccineName\": \"Tên vaccine\",\n"
                + "    \"doseNumber\": 1,\n"
                + "    \"vaccinationDate\": \"YYYY-MM-DD\",\n"
                + "    \"location\": \"Nơi tiêm\"\n"
                + "  },\n"
                + "  \"insuranceCard\": {\n"
                + "    \"cardNumber\": \"Mã thẻ BHYT\",\n"
                + "    \"fullName\": \"Họ tên chủ thẻ\",\n"
                + "    \"facilityCode\": \"Mã nơi KCB ban đầu\",\n"
                + "    \"facilityName\": \"Tên nơi KCB ban đầu\",\n"
                + "    \"issueDate\": \"YYYY-MM-DD hoặc null\",\n"
                + "    \"expiryDate\": \"YYYY-MM-DD hoặc null\"\n"
                + "  }\n"
                + "}";
    }

    public static String cleanupModelText(String text) {
        if (text == null) return "{}";
        String cleaned = text.trim()
                .replaceAll("^```json\\s*", "")
                .replaceAll("^```\\s*", "")
                .replaceAll("\\s*```$", "")
                .trim();
        int firstBrace = cleaned.indexOf('{');
        int lastBrace = cleaned.lastIndexOf('}');
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            return cleaned.substring(firstBrace, lastBrace + 1);
        }
        return cleaned;
    }

    /**
     * Chuyển tài liệu sang hồ sơ sức khỏe khác (có kiểm tra quyền chỉnh sửa trên cả 2 hồ sơ)
     */
    @Transactional
    public Document changeDocumentProfile(Long documentId, Long newProfileId) {
        Document document = validateDocumentAndTargetProfile(documentId, newProfileId, true);
        HealthProfile newProfile = healthProfileRepository.findById(newProfileId)
                .orElseThrow(() -> new IllegalArgumentException("Hồ sơ sức khỏe mới không tồn tại với ID: " + newProfileId));

        document.setHealthProfile(newProfile);
        return documentRepository.save(document);
    }

    /**
     * Tự động áp dụng dữ liệu trích xuất vào module Chỉ số cơ thể (BodyMetrics)
     */
    @Transactional
    public Map<String, Object> applyToBodyMetrics(Long documentId, Long targetProfileId) throws Exception {
        return applyToBodyMetrics(documentId, targetProfileId, null);
    }

    @Transactional
    public Map<String, Object> applyToBodyMetrics(Long documentId, Long targetProfileId, Map<String, Object> customMetrics) throws Exception {
        Document document = validateDocumentAndTargetProfile(documentId, targetProfileId, true);

        if (document.getExtractedJson() == null || document.getExtractedJson().isBlank()) {
            throw new IllegalStateException("Tài liệu chưa có dữ liệu trích xuất để áp dụng.");
        }

        JsonNode root = objectMapper.readTree(document.getExtractedJson());
        JsonNode metricsNode = root.path("metrics");

        if (customMetrics == null || customMetrics.isEmpty()) {
            boolean hasAnyMetric = metricsNode.hasNonNull("heightInCm")
                    || metricsNode.hasNonNull("weightInKg")
                    || metricsNode.hasNonNull("systolicBp")
                    || metricsNode.hasNonNull("diastolicBp")
                    || metricsNode.hasNonNull("glucose")
                    || metricsNode.hasNonNull("cholesterol")
                    || metricsNode.hasNonNull("glucoseValue")
                    || metricsNode.hasNonNull("cholesterolValue");
            if (!hasAnyMetric) {
                throw new IllegalStateException("Không tìm thấy chỉ số cơ thể hoặc xét nghiệm sinh hóa trong tài liệu này.");
            }
        }

        Long profileId = targetProfileId != null ? targetProfileId : document.getHealthProfile().getId();
        if (targetProfileId != null && !targetProfileId.equals(document.getHealthProfile().getId())) {
            changeDocumentProfile(documentId, targetProfileId);
        }

        // Lấy chỉ số gần nhất của hồ sơ để giữ nguyên chiều cao/cân nặng cũ nếu phiếu xét nghiệm chỉ có chỉ số máu
        Optional<com.healthrecord.healthrecord.entity.BodyMetric> latestOpt = bodyMetricService.findLatestBodyMetricByProfileId(profileId);

        Double height = null;
        Double weight = null;
        Integer systolic = null;
        Integer diastolic = null;
        Integer glucose = null;
        Integer cholesterol = null;
        Boolean smoking = null;
        Boolean alcohol = null;
        Boolean physicalActivity = null;

        boolean hasCustomInput = customMetrics != null && !customMetrics.isEmpty();

        if (hasCustomInput) {
            height = parseDouble(customMetrics.get("heightInCm"));
            weight = parseDouble(customMetrics.get("weightInKg"));
            systolic = parseInteger(customMetrics.get("systolicBp"));
            diastolic = parseInteger(customMetrics.get("diastolicBp"));
            glucose = parseInteger(customMetrics.get("glucose"));
            cholesterol = parseInteger(customMetrics.get("cholesterol"));
            smoking = parseBoolean(customMetrics.get("smoking"));
            alcohol = parseBoolean(customMetrics.get("alcohol"));
            physicalActivity = parseBoolean(customMetrics.get("physicalActivity"));
        } else {
            if (metricsNode.hasNonNull("heightInCm")) {
                height = metricsNode.get("heightInCm").asDouble();
            }
            if (metricsNode.hasNonNull("weightInKg")) {
                weight = metricsNode.get("weightInKg").asDouble();
            }
            if (metricsNode.hasNonNull("systolicBp")) {
                systolic = metricsNode.get("systolicBp").asInt();
            }
            if (metricsNode.hasNonNull("diastolicBp")) {
                diastolic = metricsNode.get("diastolicBp").asInt();
            }
            if (metricsNode.hasNonNull("glucose")) {
                int g = metricsNode.get("glucose").asInt();
                glucose = (g >= 1 && g <= 3) ? g : 1;
            }
            if (metricsNode.hasNonNull("cholesterol")) {
                int c = metricsNode.get("cholesterol").asInt();
                cholesterol = (c >= 1 && c <= 3) ? c : 1;
            }
            if (metricsNode.hasNonNull("smoking")) {
                smoking = metricsNode.get("smoking").asBoolean();
            }
            if (metricsNode.hasNonNull("alcohol")) {
                alcohol = metricsNode.get("alcohol").asBoolean();
            }
            if (metricsNode.hasNonNull("physicalActivity")) {
                physicalActivity = metricsNode.get("physicalActivity").asBoolean();
            }
        }

        // Kế thừa chiều cao/cân nặng từ lần đo trước nếu có
        if (height == null && latestOpt.isPresent()) {
            height = latestOpt.get().getHeightInCm();
        }
        if (weight == null && latestOpt.isPresent()) {
            weight = latestOpt.get().getWeightInKg();
        }

        // Đảm bảo tính hợp lệ của huyết áp
        if (systolic != null && diastolic != null && systolic <= diastolic) {
            throw new IllegalArgumentException("Huyết áp tâm thu phải lớn hơn huyết áp tâm trương.");
        }
        if ((systolic != null && diastolic == null) || (systolic == null && diastolic != null)) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ cả huyết áp tâm thu và tâm trương (hoặc để trống cả hai).");
        }

        com.healthrecord.healthrecord.dto.BodyMetricDto dto = new com.healthrecord.healthrecord.dto.BodyMetricDto();
        dto.setProfileId(profileId);
        dto.setHeightInCm(height);
        dto.setWeightInKg(weight);
        dto.setSystolicBp(systolic);
        dto.setDiastolicBp(diastolic);
        dto.setGlucose(glucose != null ? glucose : 1);
        dto.setCholesterol(cholesterol != null ? cholesterol : 1);
        dto.setSmoking(smoking != null ? smoking : latestOpt.map(com.healthrecord.healthrecord.entity.BodyMetric::getSmoking).orElse(false));
        dto.setAlcohol(alcohol != null ? alcohol : latestOpt.map(com.healthrecord.healthrecord.entity.BodyMetric::getAlcohol).orElse(false));
        dto.setPhysicalActivity(physicalActivity != null ? physicalActivity : latestOpt.map(com.healthrecord.healthrecord.entity.BodyMetric::getPhysicalActivity).orElse(true));

        // Ngày đo
        String docDate = (hasCustomInput && customMetrics.get("logDate") != null)
                ? customMetrics.get("logDate").toString()
                : root.path("documentDate").asText(null);
        if (docDate != null && !docDate.isBlank()) {
            try {
                java.time.LocalDate date = java.time.LocalDate.parse(docDate.trim().substring(0, Math.min(docDate.trim().length(), 10)));
                dto.setLogDate(date.atTime(java.time.LocalTime.now()));
            } catch (Exception e) {
                dto.setLogDate(java.time.LocalDateTime.now());
            }
        } else {
            dto.setLogDate(java.time.LocalDateTime.now());
        }

        bodyMetricService.saveOrUpdateBodyMetric(dto);

        // Đồng bộ dữ liệu người dùng đã hiệu chỉnh vào document.extractedJson
        if (hasCustomInput && root.isObject()) {
            try {
                com.fasterxml.jackson.databind.node.ObjectNode rootObj = (com.fasterxml.jackson.databind.node.ObjectNode) root;
                com.fasterxml.jackson.databind.node.ObjectNode metricsObj = rootObj.has("metrics") && rootObj.get("metrics").isObject()
                        ? (com.fasterxml.jackson.databind.node.ObjectNode) rootObj.get("metrics")
                        : rootObj.putObject("metrics");

                if (dto.getHeightInCm() != null) metricsObj.put("heightInCm", dto.getHeightInCm()); else metricsObj.putNull("heightInCm");
                if (dto.getWeightInKg() != null) metricsObj.put("weightInKg", dto.getWeightInKg()); else metricsObj.putNull("weightInKg");
                if (dto.getSystolicBp() != null) metricsObj.put("systolicBp", dto.getSystolicBp()); else metricsObj.putNull("systolicBp");
                if (dto.getDiastolicBp() != null) metricsObj.put("diastolicBp", dto.getDiastolicBp()); else metricsObj.putNull("diastolicBp");
                if (dto.getGlucose() != null) metricsObj.put("glucose", dto.getGlucose());
                if (dto.getCholesterol() != null) metricsObj.put("cholesterol", dto.getCholesterol());
                if (customMetrics.containsKey("glucoseValue")) {
                    Object gv = customMetrics.get("glucoseValue");
                    if (gv != null && !gv.toString().isBlank()) metricsObj.put("glucoseValue", gv.toString().trim());
                    else metricsObj.putNull("glucoseValue");
                }
                if (customMetrics.containsKey("cholesterolValue")) {
                    Object cv = customMetrics.get("cholesterolValue");
                    if (cv != null && !cv.toString().isBlank()) metricsObj.put("cholesterolValue", cv.toString().trim());
                    else metricsObj.putNull("cholesterolValue");
                }
                document.setExtractedJson(objectMapper.writeValueAsString(rootObj));
            } catch (Exception ignored) {}
        }

        document.setIsApplied(true);
        documentRepository.save(document);

        return Map.of(
                "success", true,
                "message", "Đã lưu chỉ số cơ thể thành công từ tài liệu!",
                "appliedData", dto
        );
    }

    /**
     * Tự động tạo Đơn thuốc & Liệu trình từ tài liệu trích xuất (hoặc từ danh sách thuốc đã chỉnh sửa)
     */
    @Transactional
    public Map<String, Object> applyToMedications(Long documentId, Long targetProfileId) throws Exception {
        return applyToMedications(documentId, targetProfileId, null);
    }

    @Transactional
    public Map<String, Object> applyToMedications(Long documentId, Long targetProfileId, List<Map<String, Object>> customMedications) throws Exception {
        Document document = validateDocumentAndTargetProfile(documentId, targetProfileId, true);

        if (document.getExtractedJson() == null || document.getExtractedJson().isBlank()) {
            throw new IllegalStateException("Tài liệu chưa có dữ liệu trích xuất để áp dụng.");
        }

        JsonNode root = objectMapper.readTree(document.getExtractedJson());

        Long profileId = targetProfileId != null ? targetProfileId : document.getHealthProfile().getId();
        if (targetProfileId != null && !targetProfileId.equals(document.getHealthProfile().getId())) {
            changeDocumentProfile(documentId, targetProfileId);
        }

        java.time.LocalDate defaultStartDate = java.time.LocalDate.now();
        String docDate = root.path("documentDate").asText(null);
        if (docDate != null && !docDate.isBlank()) {
            try {
                java.time.LocalDate parsedDocDate = java.time.LocalDate.parse(docDate.trim().substring(0, Math.min(docDate.trim().length(), 10)));
                // Nếu đơn thuốc mới trong vòng 7 ngày gần đây thì dùng ngày trên đơn, nếu đơn cũ hơn thì mặc định bắt đầu từ hôm nay
                if (!parsedDocDate.isBefore(java.time.LocalDate.now().minusDays(7))) {
                    defaultStartDate = parsedDocDate;
                }
            } catch (Exception ignored) {}
        }

        int addedCount = 0;

        if (customMedications != null && !customMedications.isEmpty()) {
            for (Map<String, Object> med : customMedications) {
                Object nameObj = med.get("medicineName");
                if (nameObj == null || nameObj.toString().isBlank()) continue;
                String medName = nameObj.toString().trim();

                String unit = med.get("unit") != null && !med.get("unit").toString().isBlank() ? med.get("unit").toString().trim() : "viên";
                String dosage = med.get("dosage") != null && !med.get("dosage").toString().isBlank() ? med.get("dosage").toString().trim() : "Theo đơn";
                Integer parsedDuration = med.get("durationInDays") != null ? parseInteger(med.get("durationInDays")) : 7;
                int duration = (parsedDuration != null && parsedDuration > 0) ? parsedDuration : 7;

                java.time.LocalDate medStartDate = defaultStartDate;
                if (med.get("startDate") != null && !med.get("startDate").toString().isBlank()) {
                    try {
                        String sd = med.get("startDate").toString().trim();
                        medStartDate = java.time.LocalDate.parse(sd.substring(0, Math.min(sd.length(), 10)));
                    } catch (Exception ignored) {}
                }

                // Kiểm tra nếu thuốc đã có sẵn trong danh mục chuẩn đã duyệt thì liên kết, không thì lưu theo tên riêng
                com.healthrecord.healthrecord.entity.Medicine medicine = medicineRepository.findByNameIgnoreCase(medName)
                        .filter(com.healthrecord.healthrecord.entity.Medicine::isApproved)
                        .orElse(null);

                String morning = med.get("morningDose") != null ? med.get("morningDose").toString().trim() : "0";
                String noon = med.get("noonDose") != null ? med.get("noonDose").toString().trim() : "0";
                String afternoon = med.get("afternoonDose") != null ? med.get("afternoonDose").toString().trim() : "0";
                String evening = med.get("eveningDose") != null ? med.get("eveningDose").toString().trim() : "0";

                List<java.time.LocalTime> reminderTimes = new ArrayList<>();
                List<String> doses = new ArrayList<>();
                if (!"0".equals(morning) && !morning.isBlank()) {
                    reminderTimes.add(java.time.LocalTime.of(8, 0));
                    doses.add("Sáng " + morning);
                }
                if (!"0".equals(noon) && !noon.isBlank()) {
                    reminderTimes.add(java.time.LocalTime.of(12, 0));
                    doses.add("Trưa " + noon);
                }
                if (!"0".equals(afternoon) && !afternoon.isBlank()) {
                    reminderTimes.add(java.time.LocalTime.of(16, 0));
                    doses.add("Chiều " + afternoon);
                }
                if (!"0".equals(evening) && !evening.isBlank()) {
                    reminderTimes.add(java.time.LocalTime.of(20, 0));
                    doses.add("Tối " + evening);
                }

                if (reminderTimes.isEmpty()) {
                    reminderTimes.add(java.time.LocalTime.of(8, 0));
                }

                com.healthrecord.healthrecord.dto.MedicationCourseDto courseDto = new com.healthrecord.healthrecord.dto.MedicationCourseDto();
                courseDto.setProfileId(profileId);
                courseDto.setMedicineId(medicine != null ? medicine.getId() : null);
                courseDto.setMedicineName(medName);
                courseDto.setUnit(unit);
                courseDto.setDosage(dosage + (doses.isEmpty() ? "" : " (" + String.join(", ", doses) + ")"));
                courseDto.setFrequency(reminderTimes.size() + " lần/ngày");
                courseDto.setTiming(med.get("timing") != null ? med.get("timing").toString() : "Uống sau ăn");
                courseDto.setNotes(med.get("instructions") != null ? med.get("instructions").toString() : null);
                courseDto.setStartDate(medStartDate);
                courseDto.setDurationInDays(duration);
                courseDto.setReminderTimes(reminderTimes);

                medicationService.saveMedicationCourse(courseDto);
                addedCount++;
            }

            if (addedCount == 0) {
                throw new IllegalArgumentException("Vui lòng nhập tên thuốc hợp lệ trước khi lưu.");
            }

            // Đồng bộ lại vào extractedJson
            try {
                if (root.isObject()) {
                    com.fasterxml.jackson.databind.node.ObjectNode rootObj = (com.fasterxml.jackson.databind.node.ObjectNode) root;
                    rootObj.set("medications", objectMapper.valueToTree(customMedications));
                    document.setExtractedJson(objectMapper.writeValueAsString(rootObj));
                }
            } catch (Exception ignored) {}

        } else {
            JsonNode medsNode = root.path("medications");
            if (!medsNode.isArray() || medsNode.isEmpty()) {
                throw new IllegalStateException("Không tìm thấy danh sách thuốc trong tài liệu.");
            }

            for (JsonNode med : medsNode) {
                String medName = med.path("medicineName").asText(null);
                if (medName == null || medName.isBlank()) continue;
                medName = medName.trim();

                String unit = med.path("unit").asText("viên");
                String dosage = med.path("dosage").asText("Theo đơn");
                int duration = med.path("durationInDays").asInt(7);
                if (duration <= 0) duration = 7;

                com.healthrecord.healthrecord.entity.Medicine medicine = medicineRepository.findByNameIgnoreCase(medName)
                        .filter(com.healthrecord.healthrecord.entity.Medicine::isApproved)
                        .orElse(null);

                String morning = med.path("morningDose").asText("0");
                String noon = med.path("noonDose").asText("0");
                String afternoon = med.path("afternoonDose").asText("0");
                String evening = med.path("eveningDose").asText("0");

                List<java.time.LocalTime> reminderTimes = new ArrayList<>();
                List<String> doses = new ArrayList<>();
                if (!"0".equals(morning) && !morning.isBlank() && !"null".equalsIgnoreCase(morning)) {
                    reminderTimes.add(java.time.LocalTime.of(8, 0));
                    doses.add("Sáng " + morning);
                }
                if (!"0".equals(noon) && !noon.isBlank() && !"null".equalsIgnoreCase(noon)) {
                    reminderTimes.add(java.time.LocalTime.of(12, 0));
                    doses.add("Trưa " + noon);
                }
                if (!"0".equals(afternoon) && !afternoon.isBlank() && !"null".equalsIgnoreCase(afternoon)) {
                    reminderTimes.add(java.time.LocalTime.of(16, 0));
                    doses.add("Chiều " + afternoon);
                }
                if (!"0".equals(evening) && !evening.isBlank() && !"null".equalsIgnoreCase(evening)) {
                    reminderTimes.add(java.time.LocalTime.of(20, 0));
                    doses.add("Tối " + evening);
                }

                if (reminderTimes.isEmpty()) {
                    reminderTimes.add(java.time.LocalTime.of(8, 0));
                }

                com.healthrecord.healthrecord.dto.MedicationCourseDto courseDto = new com.healthrecord.healthrecord.dto.MedicationCourseDto();
                courseDto.setProfileId(profileId);
                courseDto.setMedicineId(medicine != null ? medicine.getId() : null);
                courseDto.setMedicineName(medName);
                courseDto.setUnit(unit);
                courseDto.setDosage(dosage + (doses.isEmpty() ? "" : " (" + String.join(", ", doses) + ")"));
                courseDto.setFrequency(reminderTimes.size() + " lần/ngày");
                courseDto.setTiming(med.path("timing").asText("Uống sau ăn"));
                courseDto.setNotes(med.path("instructions").asText(null));
                courseDto.setStartDate(defaultStartDate);
                courseDto.setDurationInDays(duration);
                courseDto.setReminderTimes(reminderTimes);

                medicationService.saveMedicationCourse(courseDto);
                addedCount++;
            }
        }

        document.setIsApplied(true);
        documentRepository.save(document);

        return Map.of(
                "success", true,
                "message", "Đã tạo thành công " + addedCount + " liệu trình thuốc từ đơn thuốc!",
                "coursesCount", addedCount
        );
    }

    /**
     * Tự động tạo Lịch khám từ tài liệu trích xuất (hoặc từ form người dùng đã chỉnh sửa)
     */
    @Transactional
    public Map<String, Object> applyToAppointment(Long documentId, Long targetProfileId) throws Exception {
        return applyToAppointment(documentId, targetProfileId, null);
    }

    @Transactional
    public Map<String, Object> applyToAppointment(Long documentId, Long targetProfileId, Map<String, Object> customAppointment) throws Exception {
        Document document = validateDocumentAndTargetProfile(documentId, targetProfileId, true);

        if (document.getExtractedJson() == null || document.getExtractedJson().isBlank()) {
            throw new IllegalStateException("Tài liệu chưa có dữ liệu trích xuất để áp dụng.");
        }

        JsonNode root = objectMapper.readTree(document.getExtractedJson());
        JsonNode appNode = root.path("appointment");

        if (customAppointment == null || customAppointment.isEmpty()) {
            boolean hasAppInfo = appNode.hasNonNull("appointmentDate")
                    || appNode.hasNonNull("doctorName")
                    || appNode.hasNonNull("location")
                    || appNode.hasNonNull("diagnosis")
                    || root.hasNonNull("facilityName")
                    || root.hasNonNull("doctorName");
            if (!hasAppInfo) {
                throw new IllegalStateException("Không tìm thấy thông tin khám bệnh trong tài liệu này.");
            }
        }

        Long profileId = targetProfileId != null ? targetProfileId : document.getHealthProfile().getId();
        if (targetProfileId != null && !targetProfileId.equals(document.getHealthProfile().getId())) {
            changeDocumentProfile(documentId, targetProfileId);
        }

        java.time.LocalDateTime appDate = java.time.LocalDateTime.now();
        String dateStr = (customAppointment != null && customAppointment.get("appointmentDate") != null)
                ? customAppointment.get("appointmentDate").toString()
                : appNode.path("appointmentDate").asText(root.path("documentDate").asText(null));

        if (dateStr != null && !dateStr.isBlank()) {
            try {
                String cleanDate = dateStr.trim();
                if (cleanDate.contains("T")) {
                    appDate = java.time.LocalDateTime.parse(cleanDate.substring(0, Math.min(cleanDate.length(), 19)));
                } else if (cleanDate.contains(" ")) {
                    appDate = java.time.LocalDateTime.parse(cleanDate.substring(0, Math.min(cleanDate.length(), 19)).replace(" ", "T"));
                } else {
                    appDate = java.time.LocalDate.parse(cleanDate.substring(0, Math.min(cleanDate.length(), 10))).atTime(8, 0);
                }
            } catch (Exception ignored) {}
        }

        String doctorName = (customAppointment != null && customAppointment.get("doctorName") != null && !customAppointment.get("doctorName").toString().isBlank())
                ? customAppointment.get("doctorName").toString().trim()
                : appNode.path("doctorName").asText(root.path("doctorName").asText("Bác sĩ điều trị"));

        String location = (customAppointment != null && customAppointment.get("location") != null && !customAppointment.get("location").toString().isBlank())
                ? customAppointment.get("location").toString().trim()
                : appNode.path("location").asText(root.path("facilityName").asText("Cơ sở y tế"));

        String reason = (customAppointment != null && customAppointment.get("reason") != null && !customAppointment.get("reason").toString().isBlank())
                ? customAppointment.get("reason").toString().trim()
                : appNode.path("reason").asText("Khám theo tài liệu: " + document.getDocumentName());

        String pureDiagnosis = (customAppointment != null && customAppointment.get("diagnosis") != null)
                ? customAppointment.get("diagnosis").toString().trim()
                : appNode.path("diagnosis").asText("");

        String doctorNote = (customAppointment != null && customAppointment.get("doctorNote") != null)
                ? customAppointment.get("doctorNote").toString().trim()
                : appNode.path("doctorNote").asText("");

        String combinedDiagnosis = pureDiagnosis;
        if (doctorNote != null && !doctorNote.isBlank()) {
            if (combinedDiagnosis == null || combinedDiagnosis.isBlank()) {
                combinedDiagnosis = "Lời dặn: " + doctorNote;
            } else if (!combinedDiagnosis.contains(doctorNote)) {
                combinedDiagnosis = combinedDiagnosis + " | Lời dặn: " + doctorNote;
            }
        }

        com.healthrecord.healthrecord.dto.AppointmentDto dto = new com.healthrecord.healthrecord.dto.AppointmentDto();
        dto.setProfileId(profileId);
        dto.setAppointmentDate(appDate);
        dto.setDoctorName(doctorName);
        dto.setLocation(location);
        dto.setReason(reason);
        dto.setDiagnosis(combinedDiagnosis != null && !combinedDiagnosis.isBlank() ? combinedDiagnosis : null);

        appointmentService.saveAppointment(dto);

        // Đồng bộ vào extractedJson
        if (customAppointment != null && !customAppointment.isEmpty() && root.isObject()) {
            try {
                com.fasterxml.jackson.databind.node.ObjectNode rootObj = (com.fasterxml.jackson.databind.node.ObjectNode) root;
                com.fasterxml.jackson.databind.node.ObjectNode apNode = rootObj.has("appointment") && rootObj.get("appointment").isObject()
                        ? (com.fasterxml.jackson.databind.node.ObjectNode) rootObj.get("appointment")
                        : rootObj.putObject("appointment");
                apNode.put("appointmentDate", appDate.toString());
                apNode.put("doctorName", doctorName);
                apNode.put("location", location);
                apNode.put("reason", reason);
                apNode.put("diagnosis", pureDiagnosis);
                apNode.put("doctorNote", doctorNote);
                document.setExtractedJson(objectMapper.writeValueAsString(rootObj));
            } catch (Exception ignored) {}
        }

        // Nếu có chẩn đoán bệnh (pureDiagnosis), cập nhật vào HealthProfile nếu chưa có
        if (pureDiagnosis != null && !pureDiagnosis.isBlank()) {
            com.healthrecord.healthrecord.entity.HealthProfile profile = healthProfileRepository.findById(profileId).orElse(null);
            if (profile != null) {
                String currentChronic = profile.getChronicConditions();
                if (currentChronic == null || currentChronic.isBlank()) {
                    profile.setChronicConditions(pureDiagnosis);
                    healthProfileRepository.save(profile);
                } else if (!currentChronic.toLowerCase(Locale.ROOT).contains(pureDiagnosis.toLowerCase(Locale.ROOT))) {
                    profile.setChronicConditions(currentChronic + "; " + pureDiagnosis);
                    healthProfileRepository.save(profile);
                }
            }
        }

        document.setIsApplied(true);
        documentRepository.save(document);

        return Map.of(
                "success", true,
                "message", "Đã lưu thông tin vào Lịch khám bệnh thành công!",
                "appointment", dto
        );
    }

    /**
     * Tự động lưu thông tin Tiêm chủng (Vaccination) từ tài liệu trích xuất
     */
    @Transactional
    public Map<String, Object> applyToVaccination(Long documentId, Long targetProfileId) throws Exception {
        return applyToVaccination(documentId, targetProfileId, null);
    }

    @Transactional
    public Map<String, Object> applyToVaccination(Long documentId, Long targetProfileId, Map<String, Object> customVaccination) throws Exception {
        Document document = validateDocumentAndTargetProfile(documentId, targetProfileId, true);

        if (document.getExtractedJson() == null || document.getExtractedJson().isBlank()) {
            throw new IllegalStateException("Tài liệu chưa có dữ liệu trích xuất để áp dụng.");
        }

        JsonNode root = objectMapper.readTree(document.getExtractedJson());
        JsonNode vacNode = root.path("vaccination");

        Long profileId = targetProfileId != null ? targetProfileId : document.getHealthProfile().getId();
        if (targetProfileId != null && !targetProfileId.equals(document.getHealthProfile().getId())) {
            changeDocumentProfile(documentId, targetProfileId);
        }

        String vaccineName = (customVaccination != null && customVaccination.get("vaccineName") != null)
                ? customVaccination.get("vaccineName").toString().trim()
                : vacNode.path("vaccineName").asText(null);

        if (vaccineName == null || vaccineName.isBlank()) {
            throw new IllegalArgumentException("Tên vắc-xin không được để trống.");
        }

        Integer doseNumber = (customVaccination != null && customVaccination.get("doseNumber") != null)
                ? parseInteger(customVaccination.get("doseNumber"))
                : (vacNode.hasNonNull("doseNumber") ? vacNode.get("doseNumber").asInt(1) : 1);
        if (doseNumber == null || doseNumber <= 0) doseNumber = 1;

        java.time.LocalDate vacDate = java.time.LocalDate.now();
        String dateStr = (customVaccination != null && customVaccination.get("vaccinationDate") != null)
                ? customVaccination.get("vaccinationDate").toString()
                : vacNode.path("vaccinationDate").asText(root.path("documentDate").asText(null));
        if (dateStr != null && !dateStr.isBlank()) {
            try {
                vacDate = java.time.LocalDate.parse(dateStr.trim().substring(0, Math.min(dateStr.trim().length(), 10)));
            } catch (Exception ignored) {}
        }

        String location = (customVaccination != null && customVaccination.get("location") != null && !customVaccination.get("location").toString().isBlank())
                ? customVaccination.get("location").toString().trim()
                : vacNode.path("location").asText(root.path("facilityName").asText("Cơ sở tiêm chủng"));

        String nextDoseDateStr = (customVaccination != null && customVaccination.get("nextDoseDate") != null)
                ? customVaccination.get("nextDoseDate").toString()
                : vacNode.path("nextDoseDate").asText(null);
        java.time.LocalDate nextDoseDate = null;
        if (nextDoseDateStr != null && !nextDoseDateStr.isBlank()) {
            try {
                nextDoseDate = java.time.LocalDate.parse(nextDoseDateStr.trim().substring(0, Math.min(nextDoseDateStr.trim().length(), 10)));
            } catch (Exception ignored) {}
        }

        String lotNumber = (customVaccination != null && customVaccination.get("lotNumber") != null)
                ? customVaccination.get("lotNumber").toString().trim()
                : vacNode.path("lotNumber").asText(null);

        String manufacturer = (customVaccination != null && customVaccination.get("manufacturer") != null)
                ? customVaccination.get("manufacturer").toString().trim()
                : vacNode.path("manufacturer").asText(null);

        String diseasePrevented = (customVaccination != null && customVaccination.get("diseasePrevented") != null)
                ? customVaccination.get("diseasePrevented").toString().trim()
                : vacNode.path("diseasePrevented").asText(null);

        String reactionNotes = (customVaccination != null && customVaccination.get("reactionNotes") != null)
                ? customVaccination.get("reactionNotes").toString().trim()
                : vacNode.path("reactionNotes").asText(null);

        com.healthrecord.healthrecord.dto.VaccinationDto dto = new com.healthrecord.healthrecord.dto.VaccinationDto();
        dto.setProfileId(profileId);
        dto.setVaccineName(vaccineName);
        dto.setDoseNumber(doseNumber);
        dto.setVaccinationDate(vacDate);
        dto.setNextDoseDate(nextDoseDate);
        dto.setStatus("COMPLETED");
        dto.setLotNumber(lotNumber);
        dto.setManufacturer(manufacturer);
        dto.setDiseasePrevented(diseasePrevented);
        dto.setReactionNotes(reactionNotes);
        dto.setLocation(location);

        vaccinationService.saveVaccination(dto);

        if (customVaccination != null && !customVaccination.isEmpty() && root.isObject()) {
            try {
                com.fasterxml.jackson.databind.node.ObjectNode rootObj = (com.fasterxml.jackson.databind.node.ObjectNode) root;
                com.fasterxml.jackson.databind.node.ObjectNode vNode = rootObj.has("vaccination") && rootObj.get("vaccination").isObject()
                        ? (com.fasterxml.jackson.databind.node.ObjectNode) rootObj.get("vaccination")
                        : rootObj.putObject("vaccination");
                vNode.put("vaccineName", vaccineName);
                vNode.put("doseNumber", doseNumber);
                vNode.put("vaccinationDate", vacDate.toString());
                vNode.put("location", location);
                document.setExtractedJson(objectMapper.writeValueAsString(rootObj));
            } catch (Exception ignored) {}
        }

        document.setIsApplied(true);
        documentRepository.save(document);

        return Map.of(
                "success", true,
                "message", "Đã lưu thông tin vào Sổ tiêm chủng thành công!",
                "vaccination", dto
        );
    }

    /**
     * Tự động lưu thông tin Thẻ BHYT (InsuranceCard) từ tài liệu trích xuất
     */
    @Transactional
    public Map<String, Object> applyToInsuranceCard(Long documentId, Long targetProfileId) throws Exception {
        return applyToInsuranceCard(documentId, targetProfileId, null);
    }

    @Transactional
    public Map<String, Object> applyToInsuranceCard(Long documentId, Long targetProfileId, Map<String, Object> customInsurance) throws Exception {
        Document document = validateDocumentAndTargetProfile(documentId, targetProfileId, true);

        if (document.getExtractedJson() == null || document.getExtractedJson().isBlank()) {
            throw new IllegalStateException("Tài liệu chưa có dữ liệu trích xuất để áp dụng.");
        }

        JsonNode root = objectMapper.readTree(document.getExtractedJson());
        JsonNode insNode = root.path("insuranceCard");

        Long profileId = targetProfileId != null ? targetProfileId : document.getHealthProfile().getId();
        if (targetProfileId != null && !targetProfileId.equals(document.getHealthProfile().getId())) {
            changeDocumentProfile(documentId, targetProfileId);
        }

        String cardNumber = (customInsurance != null && customInsurance.get("cardNumber") != null)
                ? customInsurance.get("cardNumber").toString().trim()
                : insNode.path("cardNumber").asText(null);

        if (cardNumber == null || cardNumber.isBlank()) {
            throw new IllegalArgumentException("Mã số thẻ BHYT không được để trống.");
        }

        String facilityName = insNode.path("facilityName").asText(root.path("facilityName").asText(""));
        String facilityCode = insNode.path("facilityCode").asText("");
        String defaultPlace = !facilityName.isBlank()
                ? (facilityCode != null && !facilityCode.isBlank() ? facilityName + " (" + facilityCode + ")" : facilityName)
                : "Theo thẻ BHYT";

        String registrationPlace = (customInsurance != null && customInsurance.get("registrationPlace") != null && !customInsurance.get("registrationPlace").toString().isBlank())
                ? customInsurance.get("registrationPlace").toString().trim()
                : defaultPlace;

        java.time.LocalDate issueDate = java.time.LocalDate.now();
        String issueStr = (customInsurance != null && customInsurance.get("issueDate") != null)
                ? customInsurance.get("issueDate").toString()
                : insNode.path("issueDate").asText(root.path("documentDate").asText(null));
        if (issueStr != null && !issueStr.isBlank()) {
            try {
                issueDate = java.time.LocalDate.parse(issueStr.trim().substring(0, Math.min(issueStr.trim().length(), 10)));
            } catch (Exception ignored) {}
        }

        java.time.LocalDate expiryDate = issueDate.plusYears(1);
        String expiryStr = (customInsurance != null && customInsurance.get("expiryDate") != null)
                ? customInsurance.get("expiryDate").toString()
                : insNode.path("expiryDate").asText(null);
        if (expiryStr != null && !expiryStr.isBlank()) {
            try {
                expiryDate = java.time.LocalDate.parse(expiryStr.trim().substring(0, Math.min(expiryStr.trim().length(), 10)));
            } catch (Exception ignored) {}
        }

        com.healthrecord.healthrecord.dto.InsuranceCardDto dto = new com.healthrecord.healthrecord.dto.InsuranceCardDto();
        dto.setProfileId(profileId);
        dto.setCardNumber(cardNumber);
        dto.setRegistrationPlace(registrationPlace);
        dto.setIssueDate(issueDate);
        dto.setExpiryDate(expiryDate);

        insuranceCardService.saveCard(dto);

        if (customInsurance != null && !customInsurance.isEmpty() && root.isObject()) {
            try {
                com.fasterxml.jackson.databind.node.ObjectNode rootObj = (com.fasterxml.jackson.databind.node.ObjectNode) root;
                com.fasterxml.jackson.databind.node.ObjectNode iNode = rootObj.has("insuranceCard") && rootObj.get("insuranceCard").isObject()
                        ? (com.fasterxml.jackson.databind.node.ObjectNode) rootObj.get("insuranceCard")
                        : rootObj.putObject("insuranceCard");
                iNode.put("cardNumber", cardNumber);
                iNode.put("facilityName", registrationPlace);
                iNode.put("issueDate", issueDate.toString());
                iNode.put("expiryDate", expiryDate.toString());
                if (customInsurance.get("fullName") != null) {
                    iNode.put("fullName", customInsurance.get("fullName").toString());
                }
                document.setExtractedJson(objectMapper.writeValueAsString(rootObj));
            } catch (Exception ignored) {}
        }

        document.setIsApplied(true);
        documentRepository.save(document);

        return Map.of(
                "success", true,
                "message", "Đã lưu thông tin Thẻ BHYT thành công!",
                "insuranceCard", dto
        );
    }

    private Double parseDouble(Object val) {
        if (val == null || val.toString().isBlank()) return null;
        try {
            return Double.parseDouble(val.toString().trim());
        } catch (Exception e) {
            return null;
        }
    }

    private Integer parseInteger(Object val) {
        if (val == null || val.toString().isBlank()) return null;
        try {
            return Integer.parseInt(val.toString().trim());
        } catch (Exception e) {
            return null;
        }
    }

    private Boolean parseBoolean(Object val) {
        if (val == null || val.toString().isBlank()) return null;
        try {
            return Boolean.parseBoolean(val.toString().trim());
        } catch (Exception e) {
            return null;
        }
    }
}
