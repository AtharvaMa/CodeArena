//package com.example.codearena.services;
//
//import com.example.codearena.entity.Problem;
//import com.example.codearena.entity.Submission;
//import com.example.codearena.entity.TestCase;
//import com.example.codearena.entity.Verdict;
//import com.example.codearena.repository.SubmissionRepo;
//import com.example.codearena.repository.TestCaseRepo;
//import lombok.RequiredArgsConstructor;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.http.HttpEntity;
//import org.springframework.http.HttpHeaders;
//import org.springframework.http.HttpMethod;
//import org.springframework.http.ResponseEntity;
//import org.springframework.scheduling.annotation.Async;
//import org.springframework.stereotype.Service;
//import org.springframework.web.client.RestTemplate;
//
//import java.util.HashMap;
//import java.util.List;
//import java.util.Map;
//
//@Service
//@RequiredArgsConstructor
//public class ExecutionService {
//
//    private final SubmissionRepo submissionRepo;
//    private final RestTemplate restTemplate;
//    private final TestCaseRepo testCaseRepo;
//
//    @Value("${JDOODLE_ENDPOINT}")
//    private String JDOODLE_URL;
//
//    //your JDoodle credentials here
//    @Value("${CLIENT_ID}")
//    private String CLIENT_ID;
//    @Value("${CLIENT_SECRET}")
//    private String CLIENT_SECRET;
//
//    public Submission executeSubmission(Long submissionId) {
//        Submission submission = submissionRepo.findById(submissionId)
//                .orElseThrow(() -> new RuntimeException("Submission not found"));
//
//        Problem problem = submission.getProblem();
//        List<TestCase> testCases = testCaseRepo.findByProblemId(problem.getId());
//        String jdoodleLanguage = getJdoodleLanguage(submission.getLanguage());
//        String versionIndex = getLanguageVersion(submission.getLanguage());
//
//        boolean allPassed = true;
//        int testCaseIndex = 0;
//
//        String finalCode = submission.getCode() != null ? submission.getCode().replace("\u00A0", " ") : "";
//
//        for (TestCase testCase : testCases) {
//            System.out.println("--- Submitting to JDoodle for test case " + (testCaseIndex + 1) + " ---");
//
//            // 1. Prepare the JDoodle JSON Payload
//            Map<String, Object> requestBody = new HashMap<>();
//            requestBody.put("clientId", CLIENT_ID);
//            requestBody.put("clientSecret", CLIENT_SECRET);
//            requestBody.put("script", finalCode);
//            requestBody.put("language", jdoodleLanguage);
//            requestBody.put("versionIndex", versionIndex);
//            requestBody.put("stdin", testCase.getInputData());
//
//            HttpHeaders headers = new HttpHeaders();
//            headers.set("Content-Type", "application/json");
//
//            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);
//
//            try {
//                // 2. Send to JDoodle
//                ResponseEntity<Map> response = restTemplate.exchange(
//                        JDOODLE_URL, HttpMethod.POST, entity, Map.class
//                );
//
//                Map<String, Object> responseBody = response.getBody();
//
//                // 3. Extract output and memory/cpu stats
//                String output = (String) responseBody.get("output");
//                Integer statusCode = (Integer) responseBody.get("statusCode");
//
//                System.out.println("JDoodle Full Response: " + responseBody);
//
//                Object cpuObj = responseBody.get("cpuTime");
//                Object memObj = responseBody.get("memory");
//
//                try {
//                    if (cpuObj != null) {
//                        double cpuSec = Double.parseDouble(String.valueOf(cpuObj));
//                        submission.setExecutionTimeMs((int)(cpuSec * 1000.0));
//                    } else {
//                        submission.setExecutionTimeMs(0);
//                    }
//
//                    if (memObj != null) {
//                        double memoryKb = Double.parseDouble(String.valueOf(memObj));
//                        submission.setMemoryUsedMb((int)(memoryKb / 1024.0));
//                    }
//                } catch (Exception e) {
//                    System.out.println("Error parsing JDoodle stats: " + e.getMessage());
//                }
//
//                if (statusCode != 200) {
//                    System.out.println("JDoodle Compiler Error: " + output);
//                    submission.setVerdict(Verdict.CE);
//                    submission.setErrorMessage(output != null ? output.trim() : "Compilation Error");
//                    submission.setFailedTestCaseIndex(testCaseIndex + 1);
//                    allPassed = false;
//                    break;
//                }
//                System.out.println("JDoodle Actual Output: '" + output + "'");
//                System.out.println("Database Expected Output: '" + testCase.getExpectedOutput() + "'");
//
//                // 4. Check if output matches expected output
//                if (output != null && output.trim().equals(testCase.getExpectedOutput().trim())) {
//                    // Test case passed! Continue to the next one.
//                    testCaseIndex++;
//                    continue;
//                } else {
//                    submission.setVerdict(Verdict.FAILED);
//                    submission.setActualOutput(output != null ? output.trim() : "(no output)");
//                    submission.setExpectedOutput(testCase.getExpectedOutput().trim());
//                    submission.setFailedTestCaseIndex(testCaseIndex + 1);
//                    allPassed = false;
//                    break;
//                }
//
//            } catch (Exception e) {
//                System.out.println("Error calling JDoodle: " + e.getMessage());
//                submission.setVerdict(Verdict.FAILED);
//                submission.setErrorMessage("Execution error: " + e.getMessage());
//                submission.setFailedTestCaseIndex(testCaseIndex + 1);
//                allPassed = false;
//                break;
//            }
//        }
//
//        if (allPassed) {
//            submission.setVerdict(Verdict.PASSED);
//        }
//
//        return submissionRepo.save(submission);
//    }
//
//    @Async("judgeExecutor")
//    public void executeSubmissionAsync(Long submissionId) {
//        try {
//            executeSubmission(submissionId);
//        } catch (Exception e) {
//            // Safety net so a background crash never leaves a submission stuck in PENDING
//            submissionRepo.findById(submissionId).ifPresent(sub -> {
//                sub.setVerdict(Verdict.FAILED);
//                sub.setErrorMessage("Internal judge error: " + e.getMessage());
//                submissionRepo.save(sub);
//            });
//        }
//    }
//
//    private String getJdoodleLanguage(String language) {
//        return switch (language.toUpperCase()) {
//            case "JAVA" -> "java";
//            case "PYTHON" -> "python3";
//            case "CPP" -> "cpp";
//            default -> throw new RuntimeException("Unsupported Language");
//        };
//    }
//
//    private String getLanguageVersion(String language) {
//        return switch (language.toUpperCase()) {
//            case "JAVA", "CPP" -> "4";
//            case "PYTHON" -> "3";
//            default -> "0";
//        };
//    }
//}

// old logic when code is excuted on jdoodle API


package com.example.codearena.services;

import com.example.codearena.entity.Problem;
import com.example.codearena.entity.Submission;
import com.example.codearena.entity.TestCase;
import com.example.codearena.entity.Verdict;
import com.example.codearena.repository.SubmissionRepo;
import com.example.codearena.repository.TestCaseRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExecutionService {

    private static final int MAX_OUTPUT_BYTES = 256 * 1024; // 256 KB cap

    private final SubmissionRepo submissionRepo;
    private final TestCaseRepo testCaseRepo;

    @Value("${codearena.docker.java-image:eclipse-temurin:21-jdk-alpine}")
    private String javaImage;

    @Value("${codearena.docker.python-image:python:3.12-alpine}")
    private String pythonImage;

    @Value("${codearena.docker.cpp-image:gcc:13-bookworm}")
    private String cppImage;

    @Value("${codearena.docker.compile-timeout-ms:15000}")
    private long compileTimeoutMs;

    @Value("${codearena.docker.startup-buffer-ms:2000}")
    private long startupBufferMs;

    @Value("${codearena.docker.exec-buffer-ms:750}")
    private long execBufferMs;

    public Submission executeSubmission(Long submissionId) {
        Submission submission = submissionRepo.findById(submissionId)
                .orElseThrow(() -> new RuntimeException("Submission not found"));

        Problem problem = submission.getProblem();
        List<TestCase> testCases = testCaseRepo.findByProblemId(problem.getId());
        String lang = submission.getLanguage().toUpperCase();
        String finalCode = submission.getCode() != null
                ? submission.getCode().replace("\u00A0", " ")
                : "";

        int timeLimitMs = problem.getTimeLimitMs() != null ? problem.getTimeLimitMs() : 1000;
        int memoryLimitMb = problem.getMemoryLimitMb() != null ? problem.getMemoryLimitMb() : 256;

        Path workDir = null;
        String runContainerName = null;
        try {
            log.info("[Sub {}] Starting Docker execution | lang={} | testCases={}",
                    submissionId, lang, testCases.size());

            workDir = Files.createTempDirectory("codearena-sub-" + submissionId + "-");
            writeSourceFile(workDir, lang, finalCode);
            String hostPath = workDir.toAbsolutePath().toString().replace("\\", "/");

            // 1. Compile once for compiled languages (JAVA / CPP)
            if ("JAVA".equals(lang) || "CPP".equals(lang)) {
                log.info("[Sub {}] Compiling {} in Docker...", submissionId, lang);
                DockerResult compileResult = runCompileContainer(submissionId, lang, hostPath);
                if (compileResult.timedOut) {
                    log.warn("[Sub {}] Compilation timed out", submissionId);
                    submission.setVerdict(Verdict.CE);
                    submission.setErrorMessage("Compilation timed out");
                    return submissionRepo.save(submission);
                }
                if (compileResult.exitCode != 0) {
                    String err = !compileResult.stderr.isBlank() ? compileResult.stderr : compileResult.stdout;
                    String trimmedErr = err.isBlank() ? "Compilation Error" : err.trim();
                    log.warn("[Sub {}] Compilation error (exit={}): {}", submissionId, compileResult.exitCode, trimmedErr);
                    submission.setVerdict(Verdict.CE);
                    submission.setErrorMessage(trimmedErr);
                    return submissionRepo.save(submission);
                }
            }

            // 2. Start ONE persistent locked-down container for all test cases
            boolean allPassed = true;
            int maxTimeMs = 0;

            if (!testCases.isEmpty()) {
                runContainerName = startRunContainer(submissionId, lang, hostPath, memoryLimitMb);
                log.info("[Sub {}] Started persistent runner container {}", submissionId, runContainerName);
            }

            for (int i = 0; i < testCases.size(); i++) {
                TestCase testCase = testCases.get(i);
                DockerResult runResult = execTestCaseInContainer(
                        runContainerName, lang,
                        testCase.getInputData(), timeLimitMs, memoryLimitMb
                );

                maxTimeMs = Math.max(maxTimeMs, (int) runResult.elapsedMs);
                submission.setExecutionTimeMs(maxTimeMs);
                submission.setMemoryUsedMb(0); // Populated if GNU time / stats added later

                String actual = runResult.stdout != null ? runResult.stdout.trim() : "";
                String expected = testCase.getExpectedOutput() != null ? testCase.getExpectedOutput().trim() : "";

                log.info("[Sub {}] TC #{} | exit={} | time={}ms | timedOut={} | actual='{}' | expected='{}'",
                        submissionId, i + 1, runResult.exitCode, runResult.elapsedMs,
                        runResult.timedOut, actual, expected);

                if (runResult.timedOut) {
                    submission.setVerdict(Verdict.TLE);
                    submission.setErrorMessage("Time Limit Exceeded");
                    submission.setFailedTestCaseIndex(i + 1);
                    allPassed = false;
                    break;
                }

                if (runResult.exitCode == 137) {
                    submission.setVerdict(Verdict.MLE);
                    submission.setErrorMessage("Memory Limit Exceeded");
                    submission.setFailedTestCaseIndex(i + 1);
                    allPassed = false;
                    break;
                }

                if (runResult.exitCode != 0) {
                    String err = !runResult.stderr.isBlank()
                            ? runResult.stderr.trim()
                            : "Runtime Error (exit code " + runResult.exitCode + ")";
                    log.warn("[Sub {}] TC #{} runtime error: {}", submissionId, i + 1, err);
                    submission.setVerdict(Verdict.FAILED);
                    submission.setErrorMessage(err);
                    submission.setFailedTestCaseIndex(i + 1);
                    allPassed = false;
                    break;
                }

                if (!actual.equals(expected)) {
                    submission.setVerdict(Verdict.FAILED);
                    submission.setActualOutput(actual.isEmpty() ? "(no output)" : actual);
                    submission.setExpectedOutput(expected);
                    submission.setFailedTestCaseIndex(i + 1);
                    allPassed = false;
                    break;
                }
            }

            if (allPassed) {
                submission.setVerdict(Verdict.PASSED);
            }
            log.info("[Sub {}] Finished -> verdict={} | maxTime={}ms",
                    submissionId, submission.getVerdict(), submission.getExecutionTimeMs());
        } catch (Exception e) {
            log.error("[Sub {}] Execution error: {}", submissionId, e.getMessage(), e);
            submission.setVerdict(Verdict.FAILED);
            submission.setErrorMessage("Execution error: " + e.getMessage());
        } finally {
            forceRemoveContainer(runContainerName);
            deleteDirectory(workDir);
        }

        return submissionRepo.save(submission);
    }

    @Async("judgeExecutor")
    public void executeSubmissionAsync(Long submissionId) {
        try {
            executeSubmission(submissionId);
        } catch (Exception e) {
            log.error("[Sub {}] Async wrapper error: {}", submissionId, e.getMessage(), e);
            submissionRepo.findById(submissionId).ifPresent(sub -> {
                sub.setVerdict(Verdict.FAILED);
                sub.setErrorMessage("Internal judge error: " + e.getMessage());
                submissionRepo.save(sub);
            });
        }
    }

    private void writeSourceFile(Path workDir, String lang, String code) throws IOException {
        String filename = switch (lang) {
            case "JAVA" -> "Main.java";
            case "PYTHON" -> "main.py";
            case "CPP" -> "main.cpp";
            default -> throw new RuntimeException("Unsupported Language: " + lang);
        };
        Files.writeString(workDir.resolve(filename), code, StandardCharsets.UTF_8);
    }

    private DockerResult runCompileContainer(Long submissionId, String lang, String hostPath) throws Exception {
        String containerName = "codearena-compile-" + submissionId + "-" + UUID.randomUUID();
        List<String> cmd = new ArrayList<>(List.of(
                "docker", "run", "--rm",
                "--name", containerName,
                "--network", "none",
                "--memory", "512m",
                "--cpus", "1.0",
                "--pids-limit", "64",
                "--cap-drop=ALL",
                "--security-opt=no-new-privileges",
                "-v", hostPath + ":/workspace:rw",
                "-w", "/workspace"
        ));

        if ("JAVA".equals(lang)) {
            cmd.addAll(List.of(javaImage, "javac", "Main.java"));
        } else {
            cmd.addAll(List.of(cppImage, "g++", "-O2", "main.cpp", "-o", "main"));
        }

        return executeDockerCommand(cmd, containerName, null, compileTimeoutMs);
    }

    private String imageForLanguage(String lang) {
        return switch (lang) {
            case "JAVA" -> javaImage;
            case "PYTHON" -> pythonImage;
            case "CPP" -> cppImage;
            default -> throw new RuntimeException("Unsupported Language: " + lang);
        };
    }

    private String startRunContainer(
            Long submissionId,
            String lang,
            String hostPath,
            int memoryLimitMb
    ) throws Exception {
        String containerName = "codearena-run-" + submissionId + "-" + UUID.randomUUID();
        String memFlag = memoryLimitMb + "m";

        List<String> cmd = new ArrayList<>(List.of(
                "docker", "run", "-d", "--rm",
                "--name", containerName,
                "--network", "none",
                "--memory", memFlag,
                "--memory-swap", memFlag,
                "--cpus", "1.0",
                "--pids-limit", "128",
                "--cap-drop=ALL",
                "--security-opt=no-new-privileges",
                "--read-only",
                "--tmpfs", "/tmp:rw,noexec,nosuid,size=64m",
                "-v", hostPath + ":/workspace:ro",
                "-w", "/workspace",
                imageForLanguage(lang),
                "sleep", "300"
        ));

        DockerResult startResult = executeDockerCommand(cmd, containerName, null, startupBufferMs + 5000);
        if (startResult.timedOut || startResult.exitCode != 0) {
            forceRemoveContainer(containerName);
            throw new RuntimeException("Failed to start runner container: " + startResult.stderr);
        }
        return containerName;
    }

    private DockerResult execTestCaseInContainer(
            String containerName,
            String lang,
            String stdinData,
            int timeLimitMs,
            int memoryLimitMb
    ) throws Exception {
        List<String> cmd = new ArrayList<>(List.of("docker", "exec", "-i", containerName));

        switch (lang) {
            case "JAVA" -> {
                int xmxMb = Math.max(64, memoryLimitMb - 64);
                cmd.addAll(List.of("java", "-XX:ActiveProcessorCount=1", "-Xmx" + xmxMb + "m", "Main"));
            }
            case "PYTHON" -> cmd.addAll(List.of("python3", "main.py"));
            case "CPP" -> cmd.addAll(List.of("./main"));
            default -> throw new RuntimeException("Unsupported Language: " + lang);
        }

        return executeDockerCommand(cmd, containerName, stdinData, timeLimitMs + execBufferMs);
    }

    private DockerResult executeDockerCommand(
            List<String> cmd,
            String containerName,
            String stdinData,
            long timeoutMs
    ) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        long startNs = System.nanoTime();
        Process process = pb.start();

        CompletableFuture<String> stdoutFuture = CompletableFuture.supplyAsync(() -> readStreamCapped(process.getInputStream()));
        CompletableFuture<String> stderrFuture = CompletableFuture.supplyAsync(() -> readStreamCapped(process.getErrorStream()));

        // Write stdin and close immediately so programs receive EOF
        try (OutputStream os = process.getOutputStream()) {
            if (stdinData != null && !stdinData.isEmpty()) {
                os.write(stdinData.getBytes(StandardCharsets.UTF_8));
                os.flush();
            }
        } catch (IOException ignored) {
            // Child may exit before reading all stdin (Broken pipe)
        }

        boolean finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS);
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;

        if (!finished) {
            forceRemoveContainer(containerName);
            process.destroyForcibly();
            return new DockerResult(-1, stdoutFuture.join(), stderrFuture.join(), elapsedMs, true);
        }

        int exitCode = process.exitValue();
        return new DockerResult(exitCode, stdoutFuture.join(), stderrFuture.join(), elapsedMs, false);
    }

    private void forceRemoveContainer(String containerName) {
        if (containerName == null || containerName.isBlank()) {
            return;
        }
        try {
            new ProcessBuilder("docker", "rm", "-f", containerName)
                    .redirectErrorStream(true)
                    .start()
                    .waitFor(5, TimeUnit.SECONDS);
        } catch (Exception ignored) {
        }
    }

    private String readStreamCapped(InputStream is) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int total = 0;
        try {
            int n;
            while ((n = is.read(chunk)) != -1) {
                if (total < MAX_OUTPUT_BYTES) {
                    int toWrite = Math.min(n, MAX_OUTPUT_BYTES - total);
                    buffer.write(chunk, 0, toWrite);
                    total += toWrite;
                }
            }
        } catch (IOException ignored) {
        }
        return buffer.toString(StandardCharsets.UTF_8);
    }

    private void deleteDirectory(Path dir) {
        if (dir == null || !Files.exists(dir)) return;
        try (Stream<Path> paths = Files.walk(dir)) {
            paths.sorted(Comparator.reverseOrder())
                    .forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                        } catch (IOException ignored) {
                        }
                    });
        } catch (IOException ignored) {
        }
    }

    private record DockerResult(int exitCode, String stdout, String stderr, long elapsedMs, boolean timedOut) {}
}
