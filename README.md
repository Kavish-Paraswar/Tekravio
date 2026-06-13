# EduTrack — Production-Ready EdTech Backend

A complete, production-ready **Spring Boot 3.x** backend for an EdTech learning platform, implementing real business rules across courses, modules, lessons, quizzes, enrollments, progress tracking, dashboards, reviews, scheduled reminders, and PDF certificate generation.

---

## Tech Stack

| Component | Technology |
|-----------|-----------|
| Language | Java 17 |
| Framework | Spring Boot 3.2.x |
| Database | PostgreSQL 16 |
| ORM | Spring Data JPA / Hibernate |
| Security | Spring Security + JWT (jjwt 0.11.5) |
| Validation | Spring Validation (Jakarta) |
| PDF | Apache PDFBox 3.0.x |
| Docs | SpringDoc OpenAPI / Swagger UI |
| Testing | JUnit 5 + Mockito |
| Container | Docker + Docker Compose |
| Build | Maven 3.9.x |

---

## Project Structure

```
src/main/java/com/edutrack/
├── EduTrackApplication.java
├── config/
│   └── OpenApiConfig.java
├── controller/
│   ├── AuthController.java
│   ├── CourseController.java
│   ├── ModuleController.java
│   ├── LessonController.java
│   ├── EnrollmentController.java
│   ├── ProgressController.java
│   ├── QuizController.java
│   ├── StudentController.java
│   └── InstructorController.java
├── domain/
│   ├── entity/          (User, Course, Module, Lesson, Quiz, Question, Option,
│   │                     Enrollment, LessonProgress, QuizAttempt, Review)
│   └── enums/           (Role, Category, Difficulty, LessonType, AttemptStatus)
├── dto/
│   ├── request/         (RegisterRequest, LoginRequest, CreateCourse/Module/Lesson/Quiz/...)
│   └── response/        (AuthResponse, CourseResponse, ProgressResponse, ...)
├── exception/
│   ├── GlobalExceptionHandler.java
│   ├── ErrorResponse.java
│   └── (12 custom exception classes)
├── repository/          (7 Spring Data JPA repositories)
├── scheduler/
│   └── ReminderScheduler.java
├── security/
│   ├── SecurityConfig.java
│   ├── JwtTokenProvider.java
│   ├── JwtAuthenticationFilter.java
│   ├── JwtAuthenticationEntryPoint.java
│   ├── CustomUserDetailsService.java
│   └── UserPrincipal.java
└── service/
    ├── AuthService.java
    ├── CourseService.java
    ├── EnrollmentService.java
    ├── QuizService.java
    ├── ReviewService.java
    ├── DashboardService.java
    └── CertificateService.java
```

---

## Quick Start

### With Docker Compose (Recommended)

```bash
# Start PostgreSQL + Application
docker-compose up -d

# Check logs
docker-compose logs -f app
```

### Local Development

```bash
# Start only the database
docker-compose up -d postgres

# Run the application
./mvnw spring-boot:run

# API available at:
# http://localhost:8080
# Swagger UI: http://localhost:8080/swagger-ui.html
# API Docs:   http://localhost:8080/api-docs
```

### Run Tests

```bash
./mvnw test
```

---

## API Endpoints

### Authentication
| Method | Path | Role | Description |
|--------|------|------|-------------|
| POST | `/api/auth/register` | Public | Register STUDENT or INSTRUCTOR |
| POST | `/api/auth/login` | Public | Login, returns JWT |

### Courses
| Method | Path | Role | Description |
|--------|------|------|-------------|
| POST | `/api/courses` | INSTRUCTOR | Create course |
| PUT | `/api/courses/{id}/publish` | INSTRUCTOR | Publish (requires 1+ modules, 1+ lessons) |
| GET | `/api/courses/{id}` | Public | Get course details |
| DELETE | `/api/courses/{id}` | INSTRUCTOR | Delete (fails if enrollments exist) |
| GET | `/api/courses` | Public | Search with filters |
| GET | `/api/courses/popular` | Public | Top N by enrollment count |
| POST | `/api/courses/{id}/modules` | INSTRUCTOR | Add module |
| POST | `/api/courses/{id}/reviews` | STUDENT | Submit review (course must be completed) |

### Modules & Lessons
| Method | Path | Role | Description |
|--------|------|------|-------------|
| POST | `/api/modules/{moduleId}/lessons` | INSTRUCTOR | Add lesson |
| POST | `/api/modules/{moduleId}/quizzes` | INSTRUCTOR | Add quiz |
| DELETE | `/api/lessons/{lessonId}` | INSTRUCTOR | Delete (fails if student progress exists) |

### Enrollments & Progress
| Method | Path | Role | Description |
|--------|------|------|-------------|
| POST | `/api/enrollments` | STUDENT | Enroll in a course |
| GET | `/api/enrollments/{id}/progress` | STUDENT | Get progress stats |
| GET | `/api/enrollments/{id}/completion-status` | STUDENT | Get completion + certificate code |
| GET | `/api/enrollments/{id}/certificate` | STUDENT | Download certificate PDF |
| POST | `/api/progress/lessons/{lessonId}/complete` | STUDENT | Mark lesson complete (idempotent) |

### Quizzes
| Method | Path | Role | Description |
|--------|------|------|-------------|
| GET | `/api/quizzes/{quizId}` | AUTH | Get quiz (correct answers hidden) |
| POST | `/api/quizzes/{quizId}/attempts` | STUDENT | Submit quiz attempt |
| GET | `/api/quizzes/{quizId}/my-attempts` | STUDENT | Attempt history (newest first) |

### Dashboards
| Method | Path | Role | Description |
|--------|------|------|-------------|
| GET | `/api/students/me/dashboard` | STUDENT | Active enrollments, completed courses, upcoming quizzes |
| GET | `/api/instructors/me/dashboard` | INSTRUCTOR | Published courses, student count, per-course stats |

---

## Domain Rules (Enforced in Service Layer)

- Course must have ≥1 module and ≥1 lesson to be published
- Course title: 5–100 characters; price: 0–99999.99
- Course with enrollments cannot be deleted (`CourseHasEnrollmentsException`)
- Lesson with student progress cannot be deleted (`LessonInUseException`)
- Students cannot enroll in unpublished courses (`CourseNotPublishedException`)
- Duplicate enrollment throws `AlreadyEnrolledException`
- Lesson completion is idempotent — safe to call twice
- Quiz attempt rules: must be enrolled, not already passed, attempts < max
- Quiz questions must have exactly one correct option (`MultipleCorrectOptionsException`)
- Reviews require course completion and are unique per student per course
- Certificate code is generated once and remains stable

---

## Q&A

### Q1. A student completes all lessons but fails the quiz 3 times. How should the system handle this? Should an instructor be able to reset attempts?

**Answer:** When a student exhausts all `maxAttempts` (default: 3) without passing, the system throws `MaxAttemptsExceededException` on any further attempt. The student is permanently blocked from retrying that quiz. Since they have not passed, the `completion-status` API will return `eligible: false` and no certificate is issued.

**Instructor reset:** The current implementation does not expose a reset endpoint, but the design supports it cleanly. An instructor endpoint (e.g., `DELETE /api/quizzes/{quizId}/attempts/student/{studentId}`) could delete the student's attempt records, resetting the count to zero. This would be a targeted admin action and should be logged for audit purposes.

---

### Q2. If the same lesson completion request is sent twice, what happens? Is the endpoint idempotent? What HTTP status is returned on the second call?

**Answer:** Yes, the endpoint is **fully idempotent**. When `POST /api/progress/lessons/{lessonId}/complete` is called a second time for an already-completed lesson:

1. The service checks if a `LessonProgress` record already exists with `completed = true`.
2. If it does, it immediately returns the existing state **without** calling `lessonProgressRepository.save()`.
3. The HTTP status returned on both the first and second call is **`200 OK`** with the same response body: `{ "completed": true, "completedAt": "<original timestamp>" }`.

The `completedAt` timestamp is preserved from the first call, ensuring consistency.

---

### Q3. If two options are marked correct for the same question, where is validation done and what error is returned?

**Answer:** Validation is performed in the **service layer** (`QuizService.createQuiz()`), not just at the controller validation level. Before saving any quiz data, the service iterates each question and counts the number of options with `correct = true`. If the count is anything other than exactly 1, it throws:

```
MultipleCorrectOptionsException: "Question 'X' must have exactly one correct option, but found: 2"
```

The global exception handler maps this to:
```json
{
  "timestamp": "2025-01-01T10:00:00",
  "status": 422,
  "error": "Unprocessable Entity",
  "message": "Question 'What is 2+2?' must have exactly one correct option, but found: 2",
  "path": "/api/modules/{moduleId}/quizzes"
}
```

This catches the error before any database persistence occurs.

---

### Q4. What is the N+1 query problem in the dashboard API and how does your implementation avoid it?

**Answer:** The **N+1 problem** occurs when fetching a list of N records causes N additional queries. For example, naively fetching all enrollments and then calling `enrollment.getCourse().getTitle()` for each would trigger N separate SQL queries to load each course.

**In the EduTrack dashboard, this is addressed by:**

1. **`EnrollmentRepository.findByStudentIdWithCourse()`** uses `JOIN FETCH e.course JOIN FETCH c.createdBy` — a single JPQL query that eagerly loads course and instructor data in one SQL join, avoiding lazy-loading triggers.

2. **`EnrollmentRepository.findEnrollmentsOlderThan()`** similarly fetches student and course in one query.

3. **`LessonProgressRepository.countCompletedByEnrollmentId()`** uses an aggregate `COUNT` query rather than loading all progress records and counting in Java.

4. **`QuizAttemptRepository.findAverageScoreByCourseId()`** computes `AVG()` in the database for the instructor dashboard rather than loading all attempts.

5. **`hibernate.default_batch_fetch_size: 20`** in `application.yml` enables Hibernate batch fetching for any remaining lazy associations, reducing N+1 to N/20 queries.

The result: the student dashboard loads all enrollment + course data in **1 query**, followed by per-enrollment progress counts (which are simple indexed aggregates).

---

## Error Response Format

All errors return a consistent JSON body:

```json
{
  "timestamp": "2025-01-01T10:00:00",
  "status": 409,
  "error": "Conflict",
  "message": "You are already enrolled in course 'Python 101'.",
  "path": "/api/enrollments",
  "fieldErrors": {
    "email": "must be a valid email address"
  }
}
```

The `fieldErrors` field is only present for validation errors (HTTP 400).

---

## Custom Exceptions

| Exception | HTTP Status | Trigger |
|-----------|-------------|---------|
| `ResourceNotFoundException` | 404 | Entity not found by ID |
| `AlreadyEnrolledException` | 409 | Duplicate enrollment |
| `CourseHasEnrollmentsException` | 409 | Delete course with active enrollments |
| `LessonInUseException` | 409 | Delete lesson with student progress |
| `QuizAlreadyPassedException` | 409 | Attempt already-passed quiz |
| `MaxAttemptsExceededException` | 403 | Attempt quota exhausted |
| `CourseNotPublishedException` | 422 | Enroll in unpublished course |
| `CourseNotReadyToPublishException` | 422 | Publish without modules/lessons |
| `DuplicateReviewException` | 409 | Second review for same course |
| `NotEnrolledException` | 403 | Progress/quiz without enrollment |
| `MultipleCorrectOptionsException` | 422 | Quiz question with ≠1 correct option |
| `CourseNotCompletedException` | 403 | Review without course completion |

---

## Security

- JWT-based stateless authentication
- Roles: `ROLE_STUDENT`, `ROLE_INSTRUCTOR`
- Access enforced at both the security filter chain level AND within service methods
- JWT tokens expire in 24 hours (configurable via `jwt.expiration`)
- Correct answers are **never** exposed in student-facing quiz API responses

---

## Scheduled Jobs

**Daily Progress Reminder** (`0 0 8 * * *` — 8 AM every day):
- Finds all enrollments older than 7 days
- Skips completed courses (those with a certificate code)
- Logs a warning for students with < 10% progress
- Production extension: send reminder emails via a notification service

---

## Certificate Generation

PDF certificates are generated using **Apache PDFBox** when a student first achieves full completion eligibility:
- All lessons completed ✅
- All required quizzes passed ✅

The certificate includes student name, course title, completion date, and a unique certificate code. The code is **generated once and remains stable** — subsequent calls to `/completion-status` return the same code. Certificates are served via `GET /api/enrollments/{id}/certificate` as a downloadable PDF.

---

## Configuration

Key configuration in `application.yml`:

```yaml
jwt:
  secret: "your-256-bit-secret-key-here"
  expiration: 86400000  # 24 hours

app:
  certificate:
    output-dir: ./certificates
```

For production, override via environment variables:
- `JWT_SECRET`
- `JWT_EXPIRATION`
- `SPRING_DATASOURCE_URL`
- `SPRING_DATASOURCE_USERNAME`
- `SPRING_DATASOURCE_PASSWORD`
- `APP_CERTIFICATE_OUTPUT_DIR`

---

## License

MIT License — EduTrack Platform
