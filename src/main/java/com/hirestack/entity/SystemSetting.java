package com.hirestack.entity;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "system_settings")
public class SystemSetting {
    @Id
    @Column(name = "setting_key")
    String settingKey;
    @Column(name = "setting_value", columnDefinition = "TEXT")
    String settingValue;
    LocalDateTime updatedAt;
    @Column(name = "updated_by")
    Long updatedBy;

    @PrePersist
    @PreUpdate
    void p() {
        updatedAt = LocalDateTime.now();
    }

    public String getSettingKey() {
        return settingKey;
    }

    public void setSettingKey(String v) {
        settingKey = v;
    }

    public String getSettingValue() {
        return settingValue;
    }

    public void setSettingValue(String v) {
        settingValue = v;
    }
}
