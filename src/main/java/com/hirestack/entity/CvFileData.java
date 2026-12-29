package com.hirestack.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

@Entity
@Table(name = "cv_file_data")
public class CvFileData {
    @Id
    @Column(name = "cv_id")
    private Long cvId;

    @Lob
    @Column(name = "file_data", nullable = false, columnDefinition = "MEDIUMBLOB")
    private byte[] fileData;

    public CvFileData() {}
    public CvFileData(Long cvId, byte[] fileData) {
        this.cvId = cvId;
        this.fileData = fileData;
    }
    public Long getCvId() { return cvId; }
    public byte[] getFileData() { return fileData; }
    public void setFileData(byte[] value) { fileData = value; }
}
