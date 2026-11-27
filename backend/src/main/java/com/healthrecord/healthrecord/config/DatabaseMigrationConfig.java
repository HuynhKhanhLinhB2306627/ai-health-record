package com.healthrecord.healthrecord.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class DatabaseMigrationConfig {
    private static final Logger log = LoggerFactory.getLogger(DatabaseMigrationConfig.class);

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @PostConstruct
    public void runMigrations() {
        try {
            log.info("Running database migration: making medication_courses.medicine_id nullable and adding custom_medicine_name...");
            jdbcTemplate.execute("ALTER TABLE medication_courses ADD COLUMN IF NOT EXISTS custom_medicine_name VARCHAR(255)");
            jdbcTemplate.execute("ALTER TABLE medication_courses ALTER COLUMN medicine_id DROP NOT NULL");
            jdbcTemplate.execute("ALTER TABLE medication_courses ALTER COLUMN prescription_item_id DROP NOT NULL");

            log.info("Running database migration: expanding vaccinations table (next_dose_date, status, lot_number, manufacturer, disease_prevented, reaction_notes, last_reminded_date)...");
            jdbcTemplate.execute("ALTER TABLE vaccinations ADD COLUMN IF NOT EXISTS next_dose_date DATE");
            jdbcTemplate.execute("ALTER TABLE vaccinations ADD COLUMN IF NOT EXISTS status VARCHAR(20) DEFAULT 'COMPLETED'");
            jdbcTemplate.execute("ALTER TABLE vaccinations ADD COLUMN IF NOT EXISTS lot_number VARCHAR(100)");
            jdbcTemplate.execute("ALTER TABLE vaccinations ADD COLUMN IF NOT EXISTS manufacturer VARCHAR(255)");
            jdbcTemplate.execute("ALTER TABLE vaccinations ADD COLUMN IF NOT EXISTS disease_prevented VARCHAR(255)");
            jdbcTemplate.execute("ALTER TABLE vaccinations ADD COLUMN IF NOT EXISTS reaction_notes TEXT");
            jdbcTemplate.execute("ALTER TABLE vaccinations ADD COLUMN IF NOT EXISTS last_reminded_date DATE");

            log.info("Running database migration: adding is_anonymous to posts table...");
            jdbcTemplate.execute("ALTER TABLE posts ADD COLUMN IF NOT EXISTS is_anonymous BOOLEAN DEFAULT FALSE");
            log.info("Database migration completed successfully.");
        } catch (Exception e) {
            log.warn("Database migration notice: {}", e.getMessage());
        }
    }
}
