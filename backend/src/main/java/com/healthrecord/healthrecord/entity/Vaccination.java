package com.healthrecord.healthrecord.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "vaccinations")
public class Vaccination {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String vaccineName;
    private Integer doseNumber;
    private LocalDate vaccinationDate;
    private LocalDate nextDoseDate;
    private String status = "COMPLETED"; // COMPLETED, SCHEDULED
    private String lotNumber;
    private String manufacturer;
    private String diseasePrevented;

    @Column(columnDefinition = "TEXT")
    private String reactionNotes;

    private LocalDate lastRemindedDate;
    private String location;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "profile_id", nullable = false)
    private HealthProfile healthProfile;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getVaccineName() { return vaccineName; }
    public void setVaccineName(String vaccineName) { this.vaccineName = vaccineName; }

    public Integer getDoseNumber() { return doseNumber; }
    public void setDoseNumber(Integer doseNumber) { this.doseNumber = doseNumber; }

    public LocalDate getVaccinationDate() { return vaccinationDate; }
    public void setVaccinationDate(LocalDate vaccinationDate) { this.vaccinationDate = vaccinationDate; }

    public LocalDate getNextDoseDate() { return nextDoseDate; }
    public void setNextDoseDate(LocalDate nextDoseDate) { this.nextDoseDate = nextDoseDate; }

    public String getStatus() { return (status != null && !status.isBlank()) ? status : "COMPLETED"; }
    public void setStatus(String status) { this.status = status; }

    public String getLotNumber() { return lotNumber; }
    public void setLotNumber(String lotNumber) { this.lotNumber = lotNumber; }

    public String getManufacturer() { return manufacturer; }
    public void setManufacturer(String manufacturer) { this.manufacturer = manufacturer; }

    public String getDiseasePrevented() { return diseasePrevented; }
    public void setDiseasePrevented(String diseasePrevented) { this.diseasePrevented = diseasePrevented; }

    public String getReactionNotes() { return reactionNotes; }
    public void setReactionNotes(String reactionNotes) { this.reactionNotes = reactionNotes; }

    public LocalDate getLastRemindedDate() { return lastRemindedDate; }
    public void setLastRemindedDate(LocalDate lastRemindedDate) { this.lastRemindedDate = lastRemindedDate; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public HealthProfile getHealthProfile() { return healthProfile; }
    public void setHealthProfile(HealthProfile healthProfile) { this.healthProfile = healthProfile; }
}