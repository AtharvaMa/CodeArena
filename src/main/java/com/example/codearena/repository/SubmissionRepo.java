package com.example.codearena.repository;

import com.example.codearena.entity.Problem;
import com.example.codearena.entity.Submission;
import com.example.codearena.entity.User;
import com.example.codearena.entity.Verdict;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface SubmissionRepo extends JpaRepository<Submission, Long> {

    List<Submission> findByUser(User user);

    List<Submission> findByProblem(Problem problem);

    List<Submission> findByUserAndProblem(User user, Problem problem);

    List<Submission> findTop10ByVerdictOrderBySubmittedAtAsc(Verdict verdict);

    @Modifying
    @Transactional
    @Query("UPDATE Submission s SET s.verdict = :next WHERE s.id = :id AND s.verdict = :expected")
    int transitionVerdict(@Param("id") Long id, @Param("expected") Verdict expected, @Param("next") Verdict next);

    @Modifying
    @Transactional
    @Query("UPDATE Submission s SET s.verdict = 'PENDING' WHERE s.verdict = 'RUNNING'")
    int resetStaleRunningSubmissions();
}
