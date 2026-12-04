package com.example.codearena.services;

import com.example.codearena.entity.Difficulty;
import com.example.codearena.entity.Problem;
import com.example.codearena.entity.TestCase;
import com.example.codearena.repository.ProblemRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class ProblemDataSeeder implements CommandLineRunner {

    private final ProblemRepo problemRepo;
    private final CodeWrapperService codeWrapperService;

    @Override
    public void run(String... args) {
        try {
            seedProblems();
        } catch (Exception e) {
            System.err.println("ProblemDataSeeder error: " + e.getMessage());
        }
    }

    private void seedProblems() {
        List<Problem> problems = problemRepo.findAll();

        boolean graphFound = false;

        for (Problem p : problems) {
            String title = p.getTitle() != null ? p.getTitle().toLowerCase() : "";

            if (title.contains("two sum")) {
                updateProblemDefaultsIfMissing(p, "Two Sum");
            } else if (title.contains("swap node")) {
                updateProblemDefaultsIfMissing(p, "Swap Nodes in Pairs");
                // Ensure sample test cases exist if missing
                if (p.getTestCases() == null || p.getTestCases().isEmpty()) {
                    ensureSwapNodesTestCases(p);
                }
            } else if (title.contains("path") || title.contains("graph")) {
                graphFound = true;
                updateProblemDefaultsIfMissing(p, "Find if Path Exists in Graph");
            }
        }

        // If Graph problem does not exist yet, create it!
        if (!graphFound) {
            createGraphProblem();
        }
    }

    private void updateProblemDefaultsIfMissing(Problem p, String standardTitle) {
        boolean changed = false;

        if (p.getBoilerplateJava() == null || p.getBoilerplateJava().isBlank()) {
            p.setBoilerplateJava(codeWrapperService.getDefaultBoilerplate("JAVA", standardTitle));
            changed = true;
        }
        if (p.getBoilerplatePython() == null || p.getBoilerplatePython().isBlank()) {
            p.setBoilerplatePython(codeWrapperService.getDefaultBoilerplate("PYTHON", standardTitle));
            changed = true;
        }
        if (p.getBoilerplateCpp() == null || p.getBoilerplateCpp().isBlank()) {
            p.setBoilerplateCpp(codeWrapperService.getDefaultBoilerplate("CPP", standardTitle));
            changed = true;
        }

        if (p.getDriverJava() == null || p.getDriverJava().isBlank()) {
            p.setDriverJava(codeWrapperService.getDefaultDriver("JAVA", standardTitle));
            changed = true;
        }
        if (p.getDriverPython() == null || p.getDriverPython().isBlank()) {
            p.setDriverPython(codeWrapperService.getDefaultDriver("PYTHON", standardTitle));
            changed = true;
        }
        if (p.getDriverCpp() == null || p.getDriverCpp().isBlank()) {
            p.setDriverCpp(codeWrapperService.getDefaultDriver("CPP", standardTitle));
            changed = true;
        }

        if (changed) {
            problemRepo.save(p);
            System.out.println("ProblemDataSeeder: Updated default boilerplate & drivers for " + p.getTitle());
        }
    }

    private void ensureSwapNodesTestCases(Problem p) {
        List<TestCase> tcs = new ArrayList<>();

        tcs.add(TestCase.builder()
                .problem(p)
                .inputData("[1,2,3,4]")
                .expectedOutput("[2,1,4,3]")
                .hidden(false)
                .build());

        tcs.add(TestCase.builder()
                .problem(p)
                .inputData("[]")
                .expectedOutput("[]")
                .hidden(false)
                .build());

        tcs.add(TestCase.builder()
                .problem(p)
                .inputData("[1]")
                .expectedOutput("[1]")
                .hidden(true)
                .build());

        p.setTestCases(tcs);
        problemRepo.save(p);
    }

    private void createGraphProblem() {
        Problem graphProblem = Problem.builder()
                .title("Find if Path Exists in Graph")
                .description("""
There is a bi-directional graph with n vertices, where each vertex is labeled from 0 to n - 1.

The edges in the graph are represented as a 2D integer array edges, where each edges[i] = [ui, vi] denotes a bi-directional edge between vertex ui and vertex vi.

Every vertex pair is connected by at most one edge, and no vertex has an edge to itself.

You want to determine if there is a valid path that exists from vertex source to vertex destination.

Return true if there is a valid path from source to destination, or false otherwise.

Example 1:
Input: n = 3, edges = [[0,1],[1,2],[2,0]], source = 0, destination = 2
Output: true
Explanation: There are two paths from vertex 0 to vertex 2: 0 → 1 → 2 and 0 → 2.

Example 2:
Input: n = 6, edges = [[0,1],[0,2],[3,5],[5,4],[4,3]], source = 0, destination = 5
Output: false
Explanation: There is no path from vertex 0 to vertex 5.""")
                .difficulty(Difficulty.EASY)
                .timeComplexity("O(V + E)")
                .spaceComplexity("O(V + E)")
                .timeLimitMs(1000)
                .memoryLimitMb(256)
                .createdAt(LocalDateTime.now())
                .boilerplateJava(codeWrapperService.getDefaultBoilerplate("JAVA", "Find if Path Exists in Graph"))
                .boilerplatePython(codeWrapperService.getDefaultBoilerplate("PYTHON", "Find if Path Exists in Graph"))
                .boilerplateCpp(codeWrapperService.getDefaultBoilerplate("CPP", "Find if Path Exists in Graph"))
                .driverJava(codeWrapperService.getDefaultDriver("JAVA", "Find if Path Exists in Graph"))
                .driverPython(codeWrapperService.getDefaultDriver("PYTHON", "Find if Path Exists in Graph"))
                .driverCpp(codeWrapperService.getDefaultDriver("CPP", "Find if Path Exists in Graph"))
                .build();

        List<TestCase> testCases = new ArrayList<>();
        testCases.add(TestCase.builder()
                .problem(graphProblem)
                .inputData("3\n[[0,1],[1,2],[2,0]]\n0 2")
                .expectedOutput("true")
                .hidden(false)
                .build());

        testCases.add(TestCase.builder()
                .problem(graphProblem)
                .inputData("6\n[[0,1],[0,2],[3,5],[5,4],[4,3]]\n0 5")
                .expectedOutput("false")
                .hidden(false)
                .build());

        testCases.add(TestCase.builder()
                .problem(graphProblem)
                .inputData("1\n[]\n0 0")
                .expectedOutput("true")
                .hidden(true)
                .build());

        graphProblem.setTestCases(testCases);
        problemRepo.save(graphProblem);
        System.out.println("ProblemDataSeeder: Created problem 'Find if Path Exists in Graph' with test cases.");
    }
}
