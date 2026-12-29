package com.example.codearena.services;

import com.example.codearena.entity.Submission;
import com.example.codearena.entity.Verdict;
import com.example.codearena.repository.SubmissionRepo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Semaphore;

@Slf4j
@Service
public class SubmissionDispatcher {

    private static final int MAX_CONCURRENT_WORKERS = 4;

    private final SubmissionRepo submissionRepo;
    private final ExecutionService executionService;
    private final Executor judgeExecutor;
    private final Semaphore workerSlots = new Semaphore(MAX_CONCURRENT_WORKERS);

    public SubmissionDispatcher(
            SubmissionRepo submissionRepo,
            ExecutionService executionService,
            @Qualifier("judgeExecutor") Executor judgeExecutor
    ) {
        this.submissionRepo = submissionRepo;
        this.executionService = executionService;
        this.judgeExecutor = judgeExecutor;
    }

    // Recover any submissions left in RUNNING if the server restarted mid-execution
    @EventListener(ApplicationReadyEvent.class)
    public void recoverStaleSubmissions() {
        int reset = submissionRepo.resetStaleRunningSubmissions();
        if (reset > 0) {
            log.warn("Recovered {} stale RUNNING submissions back to PENDING", reset);
        }
    }

    @Scheduled(fixedDelay = 300)
    public void dispatchPending() {
        if (workerSlots.availablePermits() <= 0) {
            return;
        }

        List<Submission> pending = submissionRepo.findTop10ByVerdictOrderBySubmittedAtAsc(Verdict.PENDING);
        for (Submission sub : pending) {
            if (!workerSlots.tryAcquire()) {
                break;
            }

            int claimed = submissionRepo.transitionVerdict(sub.getId(), Verdict.PENDING, Verdict.RUNNING);
            if (claimed == 0) {
                workerSlots.release();
                continue;
            }

            Long submissionId = sub.getId();
            CompletableFuture.runAsync(() -> {
                try {
                    executionService.executeSubmission(submissionId);
                } catch (Exception e) {
                    log.error("[Sub {}] Worker failed: {}", submissionId, e.getMessage(), e);
                    submissionRepo.findById(submissionId).ifPresent(s -> {
                        s.setVerdict(Verdict.FAILED);
                        s.setErrorMessage("Internal judge error: " + e.getMessage());
                        submissionRepo.save(s);
                    });
                } finally {
                    workerSlots.release();
                }
            }, judgeExecutor);
        }
    }
}