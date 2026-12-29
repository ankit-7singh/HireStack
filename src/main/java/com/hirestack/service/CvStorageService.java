package com.hirestack.service;

import com.hirestack.entity.Cv;
import com.hirestack.repository.CvRepository;
import com.hirestack.repository.ApplicationRepository;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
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
    final Path root;
    final Path legacyRoot;
    final long max;

    public CvStorageService(CvRepository r, ApplicationRepository applications,
            @Value("${hirestack.cv.storage-dir:uploads/cvs}") String dir,
            @Value("${hirestack.cv.max-size-bytes:5242880}") long max) {
        repo = r;
        this.applications = applications;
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
        Files.createDirectories(root);
        String stored = UUID.randomUUID() + ".pdf";
        Path target = root.resolve(stored).normalize();
        if (!target.startsWith(root))
            throw new IllegalArgumentException("Invalid file path");
        String text = "";
        try (PDDocument doc = Loader.loadPDF(data)) {
            text = new PDFTextStripper().getText(doc);
        }
        String digest = sha256(data);
        Optional<Cv> missingExactCopy = repo.findByEmployeeIdOrderByVersionDesc(uid).stream()
                .filter(existing -> digest.equalsIgnoreCase(existing.getSha256()))
                .filter(existing -> findStoredFile(existing.getStoredFilename()).isEmpty())
                .findFirst();
        if (missingExactCopy.isPresent()) {
            Cv existing = missingExactCopy.get();
            Path restoredFile = root.resolve(existing.getStoredFilename()).normalize();
            if (!restoredFile.startsWith(root)) throw new IllegalArgumentException("Invalid CV path");
            Files.write(restoredFile, data, StandardOpenOption.CREATE_NEW);
            return existing;
        }
        Files.write(target, data, StandardOpenOption.CREATE_NEW);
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
        return repo.save(cv);
    }

    public byte[] read(Long uid, Long id) throws IOException {
        Cv c = repo.findByIdAndEmployeeId(id, uid).orElseThrow(() -> new NoSuchElementException("CV not found"));
        return readStored(id);
    }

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
