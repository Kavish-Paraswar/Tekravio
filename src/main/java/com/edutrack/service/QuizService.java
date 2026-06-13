package com.edutrack.service;

import com.edutrack.domain.entity.*;
import com.edutrack.domain.enums.AttemptStatus;
import com.edutrack.dto.request.CreateQuizRequest;
import com.edutrack.dto.request.CreateQuestionRequest;
import com.edutrack.dto.request.CreateOptionRequest;
import com.edutrack.dto.request.QuizAttemptRequest;
import com.edutrack.dto.response.QuizAttemptResponse;
import com.edutrack.dto.response.QuizResponse;
import com.edutrack.dto.response.StartAttemptResponse;
import com.edutrack.exception.*;
import com.edutrack.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class QuizService {

    private final QuizRepository quizRepository;
    private final ModuleRepository moduleRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final QuizAttemptRepository quizAttemptRepository;
    private final CourseRepository courseRepository;

    // ─── Create Quiz (Instructor) ─────────────────────────────────────────────

    @Transactional
    public QuizResponse createQuiz(UUID moduleId, CreateQuizRequest request, UUID instructorId) {
        Module module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Module", "id", moduleId));

        if (!module.getCourse().getCreatedBy().getId().equals(instructorId)) {
            throw new AccessDeniedException("You are not the owner of this course");
        }

        // ── Validate every question has exactly ONE correct option ─────────────
        for (CreateQuestionRequest qReq : request.getQuestions()) {
            long correctCount = qReq.getOptions().stream()
                    .filter(o -> Boolean.TRUE.equals(o.getCorrect()))
                    .count();

            if (correctCount == 0) {
                throw new NoCorrectOptionException(
                        "Question '" + qReq.getText() + "' has no correct option marked. " +
                        "Each question must have exactly one correct answer.");
            }
            if (correctCount > 1) {
                throw new MultipleCorrectOptionsException(
                        "Question '" + qReq.getText() + "' has " + correctCount + " options marked correct. " +
                        "Each question must have exactly one correct answer.");
            }
        }

        Quiz quiz = Quiz.builder()
                .title(request.getTitle())
                .passPercentage(request.getPassPercentage() != null ? request.getPassPercentage() : 70)
                .maxAttempts(request.getMaxAttempts() != null ? request.getMaxAttempts() : 3)
                .timeoutMinutes(request.getTimeoutMinutes())
                .module(module)
                .course(module.getCourse())
                .build();

        List<Question> questions = request.getQuestions().stream().map(qReq -> {
            Question q = new Question();
            q.setId(UUID.randomUUID());
            q.setText(qReq.getText());
            q.setQuestionOrder(qReq.getQuestionOrder());
            q.setQuiz(quiz);

            List<Option> options = qReq.getOptions().stream().map(oReq -> {
                Option o = new Option();
                o.setId(UUID.randomUUID());
                o.setText(oReq.getText());
                o.setCorrect(Boolean.TRUE.equals(oReq.getCorrect()));
                o.setQuestion(q);
                return o;
            }).collect(Collectors.toList());

            q.setOptions(options);
            return q;
        }).collect(Collectors.toList());

        quiz.setQuestions(questions);
        Quiz saved = quizRepository.save(quiz);
        return mapToStudentSafeQuizResponse(saved);
    }

    // ─── Get Quiz (student-safe) ──────────────────────────────────────────────

    @Transactional(readOnly = true)
    public QuizResponse getQuiz(UUID quizId) {
        Quiz quiz = quizRepository.findByIdWithQuestions(quizId)
                .orElseThrow(() -> new ResourceNotFoundException("Quiz", "id", quizId));
        return mapToStudentSafeQuizResponse(quiz);
    }

    // ─── Start Attempt (IN_PROGRESS lifecycle) ────────────────────────────────

    /**
     * Starts a new quiz attempt, transitioning it to IN_PROGRESS.
     *
     * <strong>Pre-conditions (all enforced in service layer):</strong>
     * <ol>
     *   <li>Student must be enrolled in the course.</li>
     *   <li>Student must not have already passed this quiz.</li>
     *   <li>Student must not exceed maxAttempts (counting only submitted attempts).</li>
     *   <li>Student must not already have an IN_PROGRESS attempt for this quiz.</li>
     * </ol>
     */
    @Transactional
    public StartAttemptResponse startAttempt(UUID quizId, UUID studentId) {
        Quiz quiz = quizRepository.findByIdWithQuestions(quizId)
                .orElseThrow(() -> new ResourceNotFoundException("Quiz", "id", quizId));

        UUID courseId = quiz.getCourse().getId();

        // Rule 1: must be enrolled
        if (!enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)) {
            throw new NotEnrolledException("You must be enrolled in this course to take the quiz.");
        }

        // Rule 2: if already passed, cannot start again
        if (quizAttemptRepository.existsByQuizIdAndStudentIdAndStatus(quizId, studentId, AttemptStatus.PASSED)) {
            throw new QuizAlreadyPassedException("You have already passed this quiz.");
        }

        // Rule 3: max submitted attempts exceeded
        int submittedCount = quizAttemptRepository.countSubmittedAttemptsByQuizAndStudent(quizId, studentId);
        if (submittedCount >= quiz.getMaxAttempts()) {
            throw new MaxAttemptsExceededException(
                    "You have exhausted your " + quiz.getMaxAttempts() + " attempts for this quiz.");
        }

        // Rule 4: no existing IN_PROGRESS attempt
        quizAttemptRepository.findInProgressAttempt(quizId, studentId).ifPresent(inProgress -> {
            throw new QuizAttemptInProgressException(
                    "You already have an in-progress attempt (id=" + inProgress.getId() +
                    "). Submit it before starting a new one.");
        });

        User student = new User();
        student.setId(studentId);

        QuizAttempt attempt = QuizAttempt.builder()
                .quiz(quiz)
                .student(student)
                .attemptNumber(submittedCount + 1)
                .status(AttemptStatus.IN_PROGRESS)
                .build();

        QuizAttempt saved = quizAttemptRepository.save(attempt);

        return StartAttemptResponse.builder()
                .attemptId(saved.getId())
                .quizId(quizId)
                .quizTitle(quiz.getTitle())
                .attemptNumber(saved.getAttemptNumber())
                .status(AttemptStatus.IN_PROGRESS)
                .maxAttempts(quiz.getMaxAttempts())
                .attemptsRemaining(quiz.getMaxAttempts() - submittedCount - 1)
                .timeoutMinutes(quiz.getTimeoutMinutes())
                .startedAt(saved.getStartedAt())
                .message("Attempt started. Submit your answers using the attempt ID.")
                .build();
    }

    // ─── Submit Attempt ───────────────────────────────────────────────────────

    /**
     * Submits answers for an IN_PROGRESS attempt and scores it.
     * Transitions status from IN_PROGRESS → PASSED or FAILED.
     */
    @Transactional
    public QuizAttemptResponse submitAttempt(UUID quizId, UUID attemptId,
                                              QuizAttemptRequest request, UUID studentId) {
        Quiz quiz = quizRepository.findByIdWithQuestions(quizId)
                .orElseThrow(() -> new ResourceNotFoundException("Quiz", "id", quizId));

        QuizAttempt attempt = quizAttemptRepository.findById(attemptId)
                .orElseThrow(() -> new ResourceNotFoundException("QuizAttempt", "id", attemptId));

        // Validate ownership
        if (!attempt.getStudent().getId().equals(studentId)) {
            throw new AccessDeniedException("This attempt does not belong to you.");
        }

        // Validate it belongs to this quiz
        if (!attempt.getQuiz().getId().equals(quizId)) {
            throw new IllegalArgumentException("This attempt does not belong to the specified quiz.");
        }

        // Validate it's still in progress
        if (attempt.getStatus() != AttemptStatus.IN_PROGRESS) {
            throw new IllegalArgumentException(
                    "This attempt has already been submitted (status: " + attempt.getStatus() + ").");
        }

        // Build correct answer map: questionId → correct optionId
        Map<UUID, UUID> correctAnswerMap = new HashMap<>();
        for (Question question : quiz.getQuestions()) {
            question.getOptions().stream()
                    .filter(Option::isCorrect)
                    .findFirst()
                    .ifPresent(opt -> correctAnswerMap.put(question.getId(), opt.getId()));
        }

        // Score the submission
        long correctCount = request.getAnswers().stream()
                .filter(answer -> {
                    UUID correctOpt = correctAnswerMap.get(answer.getQuestionId());
                    return correctOpt != null && correctOpt.equals(answer.getSelectedOptionId());
                })
                .count();

        int totalQuestions = quiz.getQuestions().size();
        double score = totalQuestions == 0 ? 0.0 : (double) correctCount / totalQuestions * 100;
        double roundedScore = Math.round(score * 100.0) / 100.0;
        AttemptStatus status = roundedScore >= quiz.getPassPercentage()
                ? AttemptStatus.PASSED : AttemptStatus.FAILED;

        // Persist submission
        attempt.setScore(roundedScore);
        attempt.setStatus(status);
        attempt.setSubmittedAt(LocalDateTime.now());
        attempt.setSelectedOptionIds(
                request.getAnswers().stream()
                        .map(QuizAttemptRequest.AnswerRequest::getSelectedOptionId)
                        .collect(Collectors.toList()));

        QuizAttempt saved = quizAttemptRepository.save(attempt);

        log.info("Quiz attempt {} submitted: score={}, status={}", attemptId, roundedScore, status);

        return QuizAttemptResponse.builder()
                .id(saved.getId())
                .quizId(quizId)
                .quizTitle(quiz.getTitle())
                .attemptNumber(saved.getAttemptNumber())
                .score(saved.getScore())
                .status(saved.getStatus())
                .submittedAt(saved.getSubmittedAt())
                .passed(status == AttemptStatus.PASSED)
                .passPercentage(quiz.getPassPercentage())
                .build();
    }

    // ─── Attempt History ──────────────────────────────────────────────────────

    /**
     * Returns submitted attempt history (newest first), excluding IN_PROGRESS attempts.
     */
    @Transactional(readOnly = true)
    public List<QuizAttemptResponse> getMyAttempts(UUID quizId, UUID studentId) {
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> new ResourceNotFoundException("Quiz", "id", quizId));

        return quizAttemptRepository
                .findSubmittedByQuizIdAndStudentIdOrderBySubmittedAtDesc(quizId, studentId)
                .stream()
                .map(attempt -> QuizAttemptResponse.builder()
                        .id(attempt.getId())
                        .quizId(quizId)
                        .quizTitle(quiz.getTitle())
                        .attemptNumber(attempt.getAttemptNumber())
                        .score(attempt.getScore())
                        .status(attempt.getStatus())
                        .submittedAt(attempt.getSubmittedAt())
                        .passed(attempt.getStatus() == AttemptStatus.PASSED)
                        .passPercentage(quiz.getPassPercentage())
                        .build())
                .collect(Collectors.toList());
    }

    // ─── Student-safe response mapping ───────────────────────────────────────

    /**
     * Maps a quiz to a student-safe response. Correct answers are NEVER included.
     */
    private QuizResponse mapToStudentSafeQuizResponse(Quiz quiz) {
        List<QuizResponse.QuestionResponse> questions = quiz.getQuestions().stream()
                .sorted(Comparator.comparing(Question::getQuestionOrder))
                .map(q -> {
                    List<QuizResponse.OptionResponse> options = q.getOptions().stream()
                            .map(opt -> QuizResponse.OptionResponse.builder()
                                    .id(opt.getId())
                                    .text(opt.getText())
                                    // NOTE: 'correct' field is intentionally excluded
                                    .build())
                            .collect(Collectors.toList());
                    return QuizResponse.QuestionResponse.builder()
                            .id(q.getId())
                            .text(q.getText())
                            .questionOrder(q.getQuestionOrder())
                            .options(options)
                            .build();
                })
                .collect(Collectors.toList());

        return QuizResponse.builder()
                .id(quiz.getId())
                .title(quiz.getTitle())
                .passPercentage(quiz.getPassPercentage())
                .maxAttempts(quiz.getMaxAttempts())
                .timeoutMinutes(quiz.getTimeoutMinutes())
                .questions(questions)
                .build();
    }
}
