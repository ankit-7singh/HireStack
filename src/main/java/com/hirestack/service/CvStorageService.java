package com.hirestack.service;

import com.hirestack.entity.Cv;
import com.hirestack.entity.CvFileData;
import com.hirestack.dto.CvDownload;
import com.hirestack.repository.CvRepository;
import com.hirestack.repository.ApplicationRepository;
import com.hirestack.repository.CvFileDataRepository;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.time.*;
import java.util.*;
import java.util.stream.Stream;

@Service
public class CvStorageService {
    final CvRepository repo;
    final ApplicationRepository applications;
    final CvFileDataRepository fileData;
    final Path root;
    final Path legacyRoot;
    final long max;

    public CvStorageService(CvRepository r, ApplicationRepository applications, CvFileDataRepository fileData,
            @Value("${hirestack.cv.storage-dir:uploads/cvs}") String dir,
            @Value("${hirestack.cv.max-size-bytes:5242880}") long max) {
        repo = r;
        this.applications = applications;
        this.fileData = fileData;
        Path configuredRoot = Paths.get(dir).toAbsolutePath().normalize();
        legacyRoot = configuredRoot;
        String configuredPath = configuredRoot.toString().replace('\\', '/');
        Path durableRoot = Paths.get("uploads", "cvs").toAbsolutePath().normalize();
        // Keep the legacy /tmp location readable as a fallback, but store new CVs durably.
        root = configuredPath.endsWith("/tmp/hirestack-cvs") ? durableRoot : configuredRoot;
        this.max = max;
    }

    public List<Cv> mine(Long uid) {
        return repo.findByEmployeeIdOrderByVersionDesc(uid);
    }

    @Transactional
    public Cv upload(Long uid, MultipartFile f) throws Exception {
        if (f == null || f.isEmpty())
            throw new IllegalArgumentException("CV file is required");
        if (f.getSize() > max)
            throw new IllegalArgumentException("CV exceeds 5 MB");
        String name = Optional.ofNullable(f.getOriginalFilename()).orElse("cv.pdf");
        if (!name.toLowerCase(Locale.ROOT).endsWith(".pdf"))
            throw new IllegalArgumentException("Only PDF CVs are supported");
        byte[] data = f.getBytes();
        if (data.length < 5 || data[0] != '%' || data[1] != 'P' || data[2] != 'D' || data[3] != 'F' || data[4] != '-')
            throw new IllegalArgumentException("Invalid PDF file");
        String stored = UUID.randomUUID() + ".pdf";
        String text = "";
        try (PDDocument doc = Loader.loadPDF(data)) {
            text = new PDFTextStripper().getText(doc);
        }
        String digest = sha256(data);
        Optional<Cv> matchingCv = repo.findByEmployeeIdOrderByVersionDesc(uid).stream()
                .filter(existing -> digest.equalsIgnoreCase(existing.getSha256()))
                .findFirst();
        if (matchingCv.isPresent()) {
            Cv existing = matchingCv.get();
            fileData.save(new CvFileData(existing.getId(), data));
            return existing;
        }
        int version = repo.findTopByEmployeeIdOrderByVersionDesc(uid).map(x -> x.getVersion() + 1).orElse(1);
        Cv cv = new Cv();
        cv.setEmployeeId(uid);
        cv.setVersion(version);
        cv.setOriginalFilename(name);
        cv.setStoredFilename(stored);
        cv.setContentType("application/pdf");
        cv.setSizeBytes((long) data.length);
        cv.setSha256(digest);
        cv.setExtractedText(text);
        cv.setUploadedAt(LocalDateTime.now());
        Cv saved = repo.save(cv);
        fileData.save(new CvFileData(saved.getId(), data));
        return saved;
    }

    public byte[] read(Long uid, Long id) throws IOException {
        Cv c = repo.findByIdAndEmployeeId(id, uid).orElseThrow(() -> new NoSuchElementException("CV not found"));
        return readStored(id);
    }

    public CvDownload readForApplication(Long employeeId, Long cvId) throws IOException {
        Cv requested = cvId == null ? null : repo.findByIdAndEmployeeId(cvId, employeeId).orElse(null);
        if (requested != null) {
            try {
                return new CvDownload(requested.getOriginalFilename(), readStored(requested.getId()));
            } catch (NoSuchElementException unavailable) {
                // An older application may point to a file that was lost with an ephemeral deploy.
            }
        }
        for (Cv candidate : repo.findByEmployeeIdOrderByVersionDesc(employeeId)) {
            if (requested != null && candidate.getId().equals(requested.getId())) continue;
            try {
                return new CvDownload(candidate.getOriginalFilename(), readStored(candidate.getId()));
            } catch (NoSuchElementException unavailable) {
                // Check the next CV version owned by this same employee.
            }
        }
        throw new NoSuchElementException("No available CV file was found for this candidate. Ask them to upload the PDF again.");
    }

    @Transactional
    public void delete(Long uid, Long id) throws IOException {
        Cv cv = repo.findByIdAndEmployeeId(id, uid)
                .orElseThrow(() -> new NoSuchElementException("CV not found"));
        List<com.hirestack.entity.Application> linkedApplications = applications.findByCvId(id);
        if (linkedApplications.stream().anyMatch(app ->
                !Set.of("REJECTED", "WITHDRAWN").contains(app.getStatus()))) {
            throw new IllegalArgumentException("This CV is used by an active application and cannot be deleted.");
        }
        for (com.hirestack.entity.Application application : linkedApplications) {
            application.setCvFilenameSnapshot(cv.getOriginalFilename());
            application.setCvId(null);
        }
        applications.saveAll(linkedApplications);
        repo.delete(cv);
        repo.flush();
        Optional<Path> storedFile = findStoredFile(cv.getStoredFilename());
        if (storedFile.isPresent()) Files.deleteIfExists(storedFile.get());
    }

    public byte[] readStored(Long id) throws IOException {
        if (id == null) throw new NoSuchElementException("This application no longer has an attached CV.");
        Cv c = repo.findById(id).orElseThrow(() -> new NoSuchElementException("CV not found"));
        return readCv(c);
    }

    private byte[] readCv(Cv c) throws IOException {
        Long id = c.getId();
        Optional<CvFileData> databaseFile = fileData.findById(id);
        if (databaseFile.isPresent()) return databaseFile.get().getFileData();
        Path file = findStoredFile(c.getStoredFilename()).orElseThrow(() ->
                new NoSuchElementException("The CV file is unavailable. Please upload this CV again."));
        return Files.readAllBytes(file);
    }

    private Optional<Path> findStoredFile(String storedFilename) {
        Path configured = legacyRoot.resolve(storedFilename).normalize();
        if (!configured.startsWith(legacyRoot)) throw new IllegalArgumentException("Invalid CV path");
        Path durable = root.resolve(storedFilename).normalize();
        if (!durable.startsWith(root)) throw new IllegalArgumentException("Invalid CV path");
        Path stable = Paths.get("uploads", "cvs").toAbsolutePath().normalize().resolve(storedFilename).normalize();
        if (!stable.startsWith(Paths.get("uploads", "cvs").toAbsolutePath().normalize())) {
            throw new IllegalArgumentException("Invalid CV path");
        }
        return Stream.of(configured, durable, stable).distinct().filter(Files::isRegularFile).findFirst();
    }

    private String sha256(byte[] b) throws Exception {
        MessageDigest d = MessageDigest.getInstance("SHA-256");
        StringBuilder s = new StringBuilder();
        for (byte x : d.digest(b))
            s.append(String.format("%02x", x));
        return s.toString();
    }
}
