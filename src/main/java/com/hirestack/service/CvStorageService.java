package com.hirestack.service;

import com.hirestack.entity.Cv;
import com.hirestack.repository.CvRepository;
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

@Service
public class CvStorageService {
    final CvRepository repo;
    final Path root;
    final long max;

    public CvStorageService(CvRepository r, @Value("${hirestack.cv.storage-dir:/tmp/hirestack-cvs}") String dir,
            @Value("${hirestack.cv.max-size-bytes:5242880}") long max) {
        repo = r;
        root = Paths.get(dir).toAbsolutePath().normalize();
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
        Files.write(target, data, StandardOpenOption.CREATE_NEW);
        String text = "";
        try (PDDocument doc = Loader.loadPDF(data)) {
            text = new PDFTextStripper().getText(doc);
        }
        int version = repo.findTopByEmployeeIdOrderByVersionDesc(uid).map(x -> x.getVersion() + 1).orElse(1);
        Cv cv = new Cv();
        cv.setEmployeeId(uid);
        cv.setVersion(version);
        cv.setOriginalFilename(name);
        cv.setStoredFilename(stored);
        cv.setContentType("application/pdf");
        cv.setSizeBytes((long) data.length);
        cv.setSha256(sha256(data));
        cv.setExtractedText(text);
        cv.setUploadedAt(LocalDateTime.now());
        return repo.save(cv);
    }

    public byte[] read(Long uid, Long id) throws IOException {
        Cv c = repo.findByIdAndEmployeeId(id, uid).orElseThrow(() -> new NoSuchElementException("CV not found"));
        return readStored(id);
    }

    public byte[] readStored(Long id) throws IOException {
        Cv c = repo.findById(id).orElseThrow(() -> new NoSuchElementException("CV not found"));
        Path file = root.resolve(c.getStoredFilename()).normalize();
        if (!file.startsWith(root))
            throw new IllegalArgumentException("Invalid CV path");
        return Files.readAllBytes(file);
    }

    private String sha256(byte[] b) throws Exception {
        MessageDigest d = MessageDigest.getInstance("SHA-256");
        StringBuilder s = new StringBuilder();
        for (byte x : d.digest(b))
            s.append(String.format("%02x", x));
        return s.toString();
    }
}
