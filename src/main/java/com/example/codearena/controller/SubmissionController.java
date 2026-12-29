package com.example.codearena.controller;


import com.example.codearena.dto.SubmissionRequestDto;
import com.example.codearena.entity.Submission;
import com.example.codearena.services.ExecutionService;
import com.example.codearena.services.SubmissionRequest;
import com.example.codearena.services.SubmissionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;

@RequestMapping("/api/submissions")
@RestController
public class SubmissionController {

    private final SubmissionService submissionService;
    private final ExecutionService executionService;

    public SubmissionController(SubmissionService submissionService, ExecutionService executionService) {
        this.submissionService = submissionService;
        this.executionService = executionService;
    }

    @PostMapping
    public ResponseEntity<Submission> submitCode(@RequestBody SubmissionRequestDto request) {
        // Save as PENDING; SubmissionDispatcher picks it up asynchronously
        Submission savedSubmission = submissionService.submitCode(request);
        return ResponseEntity.accepted().body(savedSubmission);
    }
    @GetMapping("/{id}")
    public ResponseEntity<Submission> getSubmission(@PathVariable Long id) {
        return ResponseEntity.ok(submissionService.getSubmissionById(id));
    }
}
