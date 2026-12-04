package com.example.codearena.services;

import com.example.codearena.dto.ProblemDto;
import com.example.codearena.dto.TestCaseDto;
import com.example.codearena.entity.Problem;
import com.example.codearena.entity.TestCase;
import com.example.codearena.repository.ProblemRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProblemService {

    private final ProblemRepo problemRepo;
    private final CodeWrapperService codeWrapperService;

    public Problem createProblem(Problem problem) {
        problem.setCreatedAt(LocalDateTime.now());

        if (problem.getTimeLimitMs() == null) {
            problem.setTimeLimitMs(1000);
        }
        if (problem.getMemoryLimitMb() == null) {
            problem.setMemoryLimitMb(256);
        }

        if (problem.getTestCases() != null) {
            for (TestCase testCase : problem.getTestCases()) {
                testCase.setProblem(problem);
            }
        }

        return problemRepo.save(problem);
    }

    public List<ProblemDto> getAllProblems() {
        List<Problem> problems = problemRepo.findAll();
        return problems.stream().map(this::toProblemDto).collect(Collectors.toList());
    }

    public ProblemDto getProblemById(Long id) {
        Problem problem = problemRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Problem not found with id: " + id));
        return toProblemDto(problem);
    }

    private ProblemDto toProblemDto(Problem problem) {
        List<TestCaseDto> visibleTestCases = problem.getTestCases() != null ? problem.getTestCases().stream()
                .filter(tc -> tc.getHidden() == null || !tc.getHidden())
                .map(tc -> TestCaseDto.builder()
                        .input(tc.getInputData())
                        .output(tc.getExpectedOutput())
                        .build())
                .collect(Collectors.toList()) : List.of();

        String bpJava = problem.getBoilerplateJava();
        String bpPython = problem.getBoilerplatePython();
        String bpCpp = problem.getBoilerplateCpp();

        if (bpJava == null || bpJava.isBlank()) {
            bpJava = codeWrapperService.getDefaultBoilerplate("JAVA", problem.getTitle());
        }
        if (bpPython == null || bpPython.isBlank()) {
            bpPython = codeWrapperService.getDefaultBoilerplate("PYTHON", problem.getTitle());
        }
        if (bpCpp == null || bpCpp.isBlank()) {
            bpCpp = codeWrapperService.getDefaultBoilerplate("CPP", problem.getTitle());
        }

        return ProblemDto.builder()
                .id(problem.getId())
                .title(problem.getTitle())
                .description(problem.getDescription())
                .difficulty(problem.getDifficulty().name())
                .timeComplexity(problem.getTimeComplexity())
                .spaceComplexity(problem.getSpaceComplexity())
                .boilerplateJava(bpJava)
                .boilerplatePython(bpPython)
                .boilerplateCpp(bpCpp)
                .testCases(visibleTestCases)
                .build();
    }
}
