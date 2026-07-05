package com.ravikiran.apidocgen.kafka;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JobResultStore {

    // In-memory cache — fast reads, dies on app restart
    private final ConcurrentHashMap<String, String> cache = new ConcurrentHashMap<>();

    // Same output dir your app already uses for .md files
    @Value("${apidocs.output-dir}")
    private String outputDir;

    public void store(String jobId, String result) {
        // Step 1 — write to disk FIRST
        // If app crashes after this line, result survives
        // If app crashes before this line, broker redelivers — idempotency handles it
        try {
            Path resultFile = Paths.get(outputDir, jobId + ".result");
            Files.writeString(resultFile, result);
        } catch (IOException e) {
            System.err.println("Failed to persist result to disk for jobId: " + jobId);
            // Not rethrowing — disk write failure is logged but does not block
            // result still goes to cache below
        }

        // Step 2 — then cache in memory for fast subsequent reads
        cache.put(jobId, result);
    }

    public String get(String jobId) {
        // Check memory first — fastest path
        if (cache.containsKey(jobId)) {
            return cache.get(jobId);
        }

        // Cache miss — check disk
        // This handles the crash scenario:
        // result was written to disk, app restarted, cache is empty
        try {
            Path resultFile = Paths.get(outputDir, jobId + ".result");
            if (Files.exists(resultFile)) {
                String result = Files.readString(resultFile);
                // Warm the cache so next read is fast
                cache.put(jobId, result);
                return result;
            }
        } catch (IOException e) {
            System.err.println("Failed to read result from disk for jobId: " + jobId);
        }

        // Not in memory, not on disk — job not done yet
        return null;
    }
}