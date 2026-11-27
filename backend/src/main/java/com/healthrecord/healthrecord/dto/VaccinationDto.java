package com.healthrecord.healthrecord.dto;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;

import java.io.IOException;
import java.time.LocalDate;

public class VaccinationDto {

    private Long id;
    private Long profileId;

    @NotBlank(message = "Tên vắc-xin không được để trống")
    private String vaccineName;

    private Integer doseNumber;

    @NotNull(message = "Ngày tiêm không được để trống")
    @JsonDeserialize(using = FlexibleLocalDateDeserializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate vaccinationDate;

    @JsonDeserialize(using = FlexibleLocalDateDeserializer.class)
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate nextDoseDate;

    private String status; // COMPLETED, SCHEDULED
    private String lotNumber;
    private String manufacturer;
    private String diseasePrevented;
    private String reactionNotes;

    private String location;

    public static class FlexibleLocalDateDeserializer extends JsonDeserializer<LocalDate> {
        @Override
        public LocalDate deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
            String text = p.getText();
            if (text == null || text.isBlank()) return null;
            text = text.trim();
            try {
                if (text.contains("T")) {
                    return LocalDate.parse(text.substring(0, 10));
                }
                if (text.length() >= 10) {
                    return LocalDate.parse(text.substring(0, 10));
                }
                return LocalDate.parse(text);
            } catch (Exception e) {
                throw new IllegalArgumentException("Định dạng ngày không hợp lệ: " + text);
            }
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getProfileId() { return profileId; }
    public void setProfileId(Long profileId) { this.profileId = profileId; }

    public String getVaccineName() { return vaccineName; }
    public void setVaccineName(String vaccineName) { this.vaccineName = vaccineName; }

    public Integer getDoseNumber() { return doseNumber; }
    public void setDoseNumber(Integer doseNumber) { this.doseNumber = doseNumber; }

    public LocalDate getVaccinationDate() { return vaccinationDate; }
    public void setVaccinationDate(LocalDate vaccinationDate) { this.vaccinationDate = vaccinationDate; }

    public LocalDate getNextDoseDate() { return nextDoseDate; }
    public void setNextDoseDate(LocalDate nextDoseDate) { this.nextDoseDate = nextDoseDate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getLotNumber() { return lotNumber; }
    public void setLotNumber(String lotNumber) { this.lotNumber = lotNumber; }

    public String getManufacturer() { return manufacturer; }
    public void setManufacturer(String manufacturer) { this.manufacturer = manufacturer; }

    public String getDiseasePrevented() { return diseasePrevented; }
    public void setDiseasePrevented(String diseasePrevented) { this.diseasePrevented = diseasePrevented; }

    public String getReactionNotes() { return reactionNotes; }
    public void setReactionNotes(String reactionNotes) { this.reactionNotes = reactionNotes; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
}