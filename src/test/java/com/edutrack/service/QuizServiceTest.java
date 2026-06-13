package com.edutrack.service;

import com.edutrack.domain.entity.*;
import com.edutrack.domain.enums.*;
import com.edutrack.dto.request.*;
import com.edutrack.dto.response.QuizAttemptResponse;
import com.edutrack.dto.response.StartAttemptResponse;
import com.edutrack.exception.*;
import com.edutrack.repository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("QuizService — Attempt Lifecycle and Scoring Tests")
class QuizServiceTest {

    @Mock private QuizRepository quizRepository;
    @Mock private ModuleRepository moduleRepository;
    @Mock private EnrollmentRepository enrollmentRepository;
    @Mock private QuizAttemptRepository quizAttemptRepository;
    @Mock private CourseRepository courseRepository;

    @InjectMocks
    private QuizService quizService;

    private UUID studentId;
    private UUID quizId;
    private UUID courseId;
    private Quiz quiz;
    private Question question;
    private Option correctOption;
    private Option wrongOption;

    @BeforeEach
    void setUp() {
        studentId = UUID.randomUUID();
        quizId = UUID.randomUUID();
        courseId = UUID.randomUUID();

        User instructor = User.builder().id(UUID.randomUUID()).role(Role.INSTRUCTOR).build();
        Course course = Course.builder().id(courseId).title("Test Course")
                .createdBy(instructor).published(true).price(BigDecimal.ZERO).build();

        correctOption = new Option();
        correctOption.setId(UUID.randomUUID());
        correctOption.setText("Correct"); correctOption.setCorrect(true);

        wrongOption = new Option();
        wrongOption.setId(UUID.randomUUID());
        wrongOption.setText("Wrong"); wrongOption.setCorrect(false);

        question = new Question();
        question.setId(UUID.randomUUID());
        question.setText("What is 2+2?");
        question.setQuestionOrder(1);
        question.setOptions(List.of(correctOption, wrongOption));
        correctOption.setQuestion(question);
        wrongOption.setQuestion(question);

        quiz = Quiz.builder().id(quizId).title("Test Quiz")
                .passPercentage(70).maxAttempts(3).course(course)
                .questions(List.of(question)).build();
        question.setQuiz(quiz);
    }

    // ─── Start Attempt Lifecycle ──────────────────────────────────────────────

    @Test
    @DisplayName("Should create IN_PROGRESS attempt when conditions are met")
    void shouldStartAttemptSuccessfully() {
        when(quizRepository.findByIdWithQuestions(quizId)).thenReturn(Optional.of(quiz));
        when(enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)).thenReturn(true);
        when(quizAttemptRepository.existsByQuizIdAndStudentIdAndStatus(quizId, studentId, AttemptStatus.PASSED))
                .thenReturn(false);
        when(quizAttemptRepository.countSubmittedAttemptsByQuizAndStudent(quizId, studentId)).thenReturn(0);
        when(quizAttemptRepository.findInProgressAttempt(quizId, studentId)).thenReturn(Optional.empty());
        when(quizAttemptRepository.save(any())).thenAnswer(inv -> {
            QuizAttempt a = inv.getArgument(0);
            a.setId(UUID.randomUUID()); a.setStartedAt(LocalDateTime.now()); return a;
        });

        var response = quizService.startAttempt(quizId, studentId);

        assertThat(response.getStatus()).isEqualTo(AttemptStatus.IN_PROGRESS);
        assertThat(response.getAttemptId()).isNotNull();
        assertThat(response.getAttemptsRemaining()).isEqualTo(2); // maxAttempts=3, submitted=0, this=1
    }

    @Test
    @DisplayName("Should throw QuizAttemptInProgressException when another attempt is already in-progress")
    void shouldRejectStartWhenAlreadyInProgress() {
        QuizAttempt inProgress = QuizAttempt.builder()
                .id(UUID.randomUUID()).quiz(quiz).status(AttemptStatus.IN_PROGRESS).build();

        when(quizRepository.findByIdWithQuestions(quizId)).thenReturn(Optional.of(quiz));
        when(enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)).thenReturn(true);
        when(quizAttemptRepository.existsByQuizIdAndStudentIdAndStatus(quizId, studentId, AttemptStatus.PASSED))
                .thenReturn(false);
        when(quizAttemptRepository.countSubmittedAttemptsByQuizAndStudent(quizId, studentId)).thenReturn(0);
        when(quizAttemptRepository.findInProgressAttempt(quizId, studentId))
                .thenReturn(Optional.of(inProgress));

        assertThatThrownBy(() -> quizService.startAttempt(quizId, studentId))
                .isInstanceOf(QuizAttemptInProgressException.class)
                .hasMessageContaining("in-progress attempt");
    }

    @Test
    @DisplayName("Should throw QuizAlreadyPassedException if student already passed")
    void shouldRejectStartIfAlreadyPassed() {
        when(quizRepository.findByIdWithQuestions(quizId)).thenReturn(Optional.of(quiz));
        when(enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)).thenReturn(true);
        when(quizAttemptRepository.existsByQuizIdAndStudentIdAndStatus(quizId, studentId, AttemptStatus.PASSED))
                .thenReturn(true);

        assertThatThrownBy(() -> quizService.startAttempt(quizId, studentId))
                .isInstanceOf(QuizAlreadyPassedException.class);
    }

    @Test
    @DisplayName("Should throw MaxAttemptsExceededException when all submitted attempts used")
    void shouldRejectStartWhenMaxSubmittedExceeded() {
        when(quizRepository.findByIdWithQuestions(quizId)).thenReturn(Optional.of(quiz));
        when(enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)).thenReturn(true);
        when(quizAttemptRepository.existsByQuizIdAndStudentIdAndStatus(quizId, studentId, AttemptStatus.PASSED))
                .thenReturn(false);
        when(quizAttemptRepository.countSubmittedAttemptsByQuizAndStudent(quizId, studentId))
                .thenReturn(3); // maxAttempts=3

        assertThatThrownBy(() -> quizService.startAttempt(quizId, studentId))
                .isInstanceOf(MaxAttemptsExceededException.class)
                .hasMessageContaining("3 attempts");
    }

    // ─── Submit Attempt Scoring ───────────────────────────────────────────────

    @Test
    @DisplayName("Should score 100% and PASS when all answers correct")
    void shouldScore100AndPassWhenAllCorrect() {
        UUID attemptId = UUID.randomUUID();
        User student = new User(); student.setId(studentId);
        QuizAttempt attempt = QuizAttempt.builder()
                .id(attemptId).quiz(quiz).student(student)
                .status(AttemptStatus.IN_PROGRESS).attemptNumber(1).build();

        when(quizRepository.findByIdWithQuestions(quizId)).thenReturn(Optional.of(quiz));
        when(quizAttemptRepository.findById(attemptId)).thenReturn(Optional.of(attempt));
        when(quizAttemptRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        QuizAttemptRequest.AnswerRequest answer = new QuizAttemptRequest.AnswerRequest();
        answer.setQuestionId(question.getId());
        answer.setSelectedOptionId(correctOption.getId());
        QuizAttemptRequest request = new QuizAttemptRequest();
        request.setAnswers(List.of(answer));

        var response = quizService.submitAttempt(quizId, attemptId, request, studentId);

        assertThat(response.getScore()).isEqualTo(100.0);
        assertThat(response.getStatus()).isEqualTo(AttemptStatus.PASSED);
        assertThat(response.isPassed()).isTrue();
    }

    @Test
    @DisplayName("Should score 0% and FAIL when all answers wrong")
    void shouldScore0AndFailWhenAllWrong() {
        UUID attemptId = UUID.randomUUID();
        User student = new User(); student.setId(studentId);
        QuizAttempt attempt = QuizAttempt.builder()
                .id(attemptId).quiz(quiz).student(student)
                .status(AttemptStatus.IN_PROGRESS).attemptNumber(1).build();

        when(quizRepository.findByIdWithQuestions(quizId)).thenReturn(Optional.of(quiz));
        when(quizAttemptRepository.findById(attemptId)).thenReturn(Optional.of(attempt));
        when(quizAttemptRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        QuizAttemptRequest.AnswerRequest answer = new QuizAttemptRequest.AnswerRequest();
        answer.setQuestionId(question.getId());
        answer.setSelectedOptionId(wrongOption.getId());
        QuizAttemptRequest request = new QuizAttemptRequest();
        request.setAnswers(List.of(answer));

        var response = quizService.submitAttempt(quizId, attemptId, request, studentId);

        assertThat(response.getScore()).isEqualTo(0.0);
        assertThat(response.getStatus()).isEqualTo(AttemptStatus.FAILED);
        assertThat(response.isPassed()).isFalse();
    }

    @Test
    @DisplayName("Should reject submission of already-submitted attempt")
    void shouldRejectDoubleSubmission() {
        UUID attemptId = UUID.randomUUID();
        User student = new User(); student.setId(studentId);
        QuizAttempt alreadySubmitted = QuizAttempt.builder()
                .id(attemptId).quiz(quiz).student(student)
                .status(AttemptStatus.PASSED)  // Already submitted
                .attemptNumber(1).build();

        when(quizRepository.findByIdWithQuestions(quizId)).thenReturn(Optional.of(quiz));
        when(quizAttemptRepository.findById(attemptId)).thenReturn(Optional.of(alreadySubmitted));

        QuizAttemptRequest request = new QuizAttemptRequest();
        request.setAnswers(Collections.emptyList());

        assertThatThrownBy(() -> quizService.submitAttempt(quizId, attemptId, request, studentId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already been submitted");
    }

    // ─── Question Validation ──────────────────────────────────────────────────

    @Test
    @DisplayName("Should throw NoCorrectOptionException when question has zero correct options")
    void shouldRejectQuizWithNoCorrectOptions() {
        User instructor = User.builder().id(UUID.randomUUID()).role(Role.INSTRUCTOR).build();
        Course course = Course.builder().id(courseId).createdBy(instructor).build();
        Module module = Module.builder().id(UUID.randomUUID()).course(course).build();

        when(moduleRepository.findById(any())).thenReturn(Optional.of(module));

        CreateQuizRequest request = new CreateQuizRequest();
        request.setTitle("Bad Quiz");

        CreateQuestionRequest qReq = new CreateQuestionRequest();
        qReq.setText("Question?"); qReq.setQuestionOrder(1);

        CreateOptionRequest opt1 = new CreateOptionRequest();
        opt1.setText("Option A"); opt1.setCorrect(false);
        CreateOptionRequest opt2 = new CreateOptionRequest();
        opt2.setText("Option B"); opt2.setCorrect(false);  // Both wrong!

        qReq.setOptions(List.of(opt1, opt2));
        request.setQuestions(List.of(qReq));

        assertThatThrownBy(() -> quizService.createQuiz(module.getId(), request, instructor.getId()))
                .isInstanceOf(NoCorrectOptionException.class)
                .hasMessageContaining("no correct option");
    }

    @Test
    @DisplayName("Should throw MultipleCorrectOptionsException when question has two correct options")
    void shouldRejectQuizWithMultipleCorrectOptions() {
        User instructor = User.builder().id(UUID.randomUUID()).role(Role.INSTRUCTOR).build();
        Course course = Course.builder().id(courseId).createdBy(instructor).build();
        Module module = Module.builder().id(UUID.randomUUID()).course(course).build();

        when(moduleRepository.findById(any())).thenReturn(Optional.of(module));

        CreateQuizRequest request = new CreateQuizRequest();
        request.setTitle("Bad Quiz");

        CreateQuestionRequest qReq = new CreateQuestionRequest();
        qReq.setText("Question?"); qReq.setQuestionOrder(1);

        CreateOptionRequest opt1 = new CreateOptionRequest();
        opt1.setText("Option A"); opt1.setCorrect(true);
        CreateOptionRequest opt2 = new CreateOptionRequest();
        opt2.setText("Option B"); opt2.setCorrect(true);  // Two correct — invalid!

        qReq.setOptions(List.of(opt1, opt2));
        request.setQuestions(List.of(qReq));

        assertThatThrownBy(() -> quizService.createQuiz(module.getId(), request, instructor.getId()))
                .isInstanceOf(MultipleCorrectOptionsException.class)
                .hasMessageContaining("exactly one correct answer");
    }

    @Test
    @DisplayName("Attempt history should exclude IN_PROGRESS attempts, ordered newest first")
    void shouldReturnOnlySubmittedAttemptsNewestFirst() {
        QuizAttempt failed = QuizAttempt.builder()
                .id(UUID.randomUUID()).quiz(quiz).attemptNumber(1)
                .score(50.0).status(AttemptStatus.FAILED)
                .submittedAt(LocalDateTime.now().minusHours(2)).build();
        QuizAttempt passed = QuizAttempt.builder()
                .id(UUID.randomUUID()).quiz(quiz).attemptNumber(2)
                .score(80.0).status(AttemptStatus.PASSED)
                .submittedAt(LocalDateTime.now().minusHours(1)).build();

        when(quizRepository.findById(quizId)).thenReturn(Optional.of(quiz));
        when(quizAttemptRepository.findSubmittedByQuizIdAndStudentIdOrderBySubmittedAtDesc(quizId, studentId))
                .thenReturn(List.of(passed, failed));  // Newest first

        var responses = quizService.getMyAttempts(quizId, studentId);

        assertThat(responses).hasSize(2);
        assertThat(responses.get(0).getAttemptNumber()).isEqualTo(2);  // Newest
        assertThat(responses.get(0).isPassed()).isTrue();
        assertThat(responses.get(1).getAttemptNumber()).isEqualTo(1);
        assertThat(responses.get(1).isPassed()).isFalse();
    }
}
