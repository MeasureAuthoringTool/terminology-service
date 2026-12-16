package gov.cms.madie.terminology.service;

import gov.cms.madie.terminology.dto.CodeSystemJobAdminStatus;
import gov.cms.madie.terminology.dto.CodeSystemJobStatus;
import gov.cms.madie.terminology.dto.CodeSystemRefreshResult;
import gov.cms.madie.terminology.dto.FailedCodeSystemRun.CodeSystemReportStatus;
import gov.cms.madie.terminology.dto.FailedCodeSystemRun.FailedCodeSystem;
import gov.cms.madie.terminology.dto.FailedCodeSystemRun;
import gov.cms.madie.terminology.models.CodeSystem;
import gov.cms.madie.terminology.models.CodeSystemJobExecutionState;
import gov.cms.madie.terminology.models.CodeSystemJobExecutionState.CodeSystemFailure;
import gov.cms.madie.terminology.models.CodeSystemJobExecutionState.CodeSystemUpdate;
import gov.cms.madie.terminology.models.CodeSystemJobExecutionState.Status;
import gov.cms.madie.terminology.repositories.CodeSystemJobExecutionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CodeSystemJobExecutionStateServiceTest {

  private static final String HARP_ID = "test-harp-id";

  @Mock private CodeSystemJobExecutionRepository codeSystemJobExecutionRepository;

  @InjectMocks private CodeSystemJobExecutionService codeSystemJobExecutionService;

  private CodeSystemJobExecutionState runningExecution(Instant startedAt) {
    return CodeSystemJobExecutionState.builder()
        .id("job-1")
        .status(Status.RUNNING)
        .triggeredBy(HARP_ID)
        .startedAt(startedAt)
        .build();
  }

  private CodeSystemJobExecutionState finishedExecution(Status status, Instant completedAt) {
    return CodeSystemJobExecutionState.builder().status(status).completedAt(completedAt).build();
  }

  @Test
  void testStartSavesNewRunningRecord() {
    // given
    when(codeSystemJobExecutionRepository.save(any(CodeSystemJobExecutionState.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    Instant before = Instant.now();

    // when
    CodeSystemJobExecutionState execution = codeSystemJobExecutionService.start(HARP_ID);

    // then
    ArgumentCaptor<CodeSystemJobExecutionState> captor =
        ArgumentCaptor.forClass(CodeSystemJobExecutionState.class);
    verify(codeSystemJobExecutionRepository).save(captor.capture());
    CodeSystemJobExecutionState saved = captor.getValue();
    assertNull(saved.getId());
    assertEquals(Status.RUNNING, saved.getStatus());
    assertEquals(HARP_ID, saved.getTriggeredBy());
    assertNotNull(saved.getStartedAt());
    assertFalse(saved.getStartedAt().isBefore(before));
    assertNull(saved.getCompletedAt());
    assertNull(saved.getDurationMs());
    assertEquals(List.of(), saved.getFailures());
    assertTrue(saved.getSuccessfulCodeSystems().isEmpty());
    assertTrue(saved.getSkippedCodeSystems().isEmpty());
    assertSame(saved, execution);
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void finishIncludesSkippedEntriesInStatusAndPreservesCompletionDetails(boolean hasSkipped) {
    // given
    Instant startedAt = Instant.now().minusSeconds(90);
    CodeSystemJobExecutionState execution = runningExecution(startedAt);
    List<CodeSystemFailure> skipped =
        List.of(
            new CodeSystemFailure(
                null,
                "http://ncicb.nci.nih.gov/xml/owl/EVS/Thesaurus.owl",
                null,
                "VALIDATION",
                "CodeSystem is missing a valid FHIR version"));
    CodeSystemRefreshResult result =
        new CodeSystemRefreshResult(
            List.of(
                CodeSystem.builder()
                    .id("stored-1")
                    .fullUrl("http://example.com/system")
                    .version(CodeSystem.Version.builder().fhirVersion("2").build())
                    .build()),
            List.of(),
            hasSkipped ? skipped : List.of());

    // when
    codeSystemJobExecutionService.finish(execution, result);

    // then
    verify(codeSystemJobExecutionRepository).save(execution);
    assertEquals("job-1", execution.getId());
    assertEquals(
        hasSkipped ? Status.COMPLETED_WITH_FAILURES : Status.COMPLETED, execution.getStatus());
    assertEquals(hasSkipped ? skipped : List.of(), execution.getSkippedCodeSystems());
    assertEquals(startedAt, execution.getStartedAt());
    assertNotNull(execution.getCompletedAt());
    assertFalse(execution.getCompletedAt().isBefore(startedAt));
    assertEquals(
        Duration.between(startedAt, execution.getCompletedAt()).toMillis(),
        execution.getDurationMs());
    assertTrue(execution.getDurationMs() >= 90_000);
    assertEquals(
        List.of(new CodeSystemUpdate("stored-1", "http://example.com/system", "2")),
        execution.getSuccessfulCodeSystems());
    assertTrue(execution.getFailures().isEmpty());
    assertEquals(
        hasSkipped ? "0 code system update failure(s), 1 skipped code system entry/entries" : null,
        execution.getFailureMessage());
  }

  @Test
  void testFailUpdatesRecordWithCompletionTimeAndDuration() {
    // given
    Instant startedAt = Instant.now().minusSeconds(30);
    CodeSystemJobExecutionState execution = runningExecution(startedAt);

    // when
    codeSystemJobExecutionService.fail(execution);

    // then
    verify(codeSystemJobExecutionRepository).save(execution);
    assertEquals(Status.FAILED, execution.getStatus());
    assertNotNull(execution.getCompletedAt());
    assertEquals(
        Duration.between(startedAt, execution.getCompletedAt()).toMillis(),
        execution.getDurationMs());
  }

  @Test
  void finishMarksCompletedWithFailuresWhenSomeCodeSystemsFail() {
    // given
    Instant startedAt = Instant.now().minusSeconds(30);
    CodeSystemJobExecutionState execution = runningExecution(startedAt);
    List<CodeSystemFailure> failures =
        List.of(
            new CodeSystemFailure(
                "LOINC", "http://loinc.org", "2.83", "HISTORY", "VSAC unavailable"),
            new CodeSystemFailure(
                null, "http://snomed.info/sct", "2026", "SAVE", "Mongo write failed"));
    CodeSystemRefreshResult result =
        new CodeSystemRefreshResult(
            List.of(
                CodeSystem.builder()
                    .id("stored-1")
                    .fullUrl("http://example.com/system")
                    .version(CodeSystem.Version.builder().fhirVersion("2").build())
                    .build()),
            failures,
            List.of());

    // when
    codeSystemJobExecutionService.finish(execution, result);

    // then
    verify(codeSystemJobExecutionRepository).save(execution);
    assertEquals("job-1", execution.getId());
    assertEquals(HARP_ID, execution.getTriggeredBy());
    assertEquals(startedAt, execution.getStartedAt());
    assertEquals(Status.COMPLETED_WITH_FAILURES, execution.getStatus());
    assertEquals(failures, execution.getFailures());
    assertEquals(
        List.of(new CodeSystemUpdate("stored-1", "http://example.com/system", "2")),
        execution.getSuccessfulCodeSystems());
    assertTrue(execution.getFailureMessage().contains("2 code system update failure(s)"));
    assertEquals(
        Duration.between(startedAt, execution.getCompletedAt()).toMillis(),
        execution.getDurationMs());
  }

  @Test
  void finishMarksFailedWhenCodeSystemsFailAndNoneSucceed() {
    // given
    CodeSystemJobExecutionState execution = runningExecution(Instant.now().minusSeconds(30));
    List<CodeSystemFailure> failures =
        List.of(
            new CodeSystemFailure(
                "LOINC", "http://loinc.org", "2.83", "HISTORY", "VSAC unavailable"));
    CodeSystemRefreshResult result = new CodeSystemRefreshResult(List.of(), failures, List.of());

    // when
    codeSystemJobExecutionService.finish(execution, result);

    // then
    verify(codeSystemJobExecutionRepository).save(execution);
    assertEquals(Status.FAILED, execution.getStatus());
    assertEquals(failures, execution.getFailures());
    assertTrue(execution.getSuccessfulCodeSystems().isEmpty());
    assertEquals("1 code system update failure(s)", execution.getFailureMessage());
  }

  @Test
  void finishMarksFailedWhenAllCodeSystemsAreSkipped() {
    // given
    CodeSystemJobExecutionState execution = runningExecution(Instant.now().minusSeconds(30));
    List<CodeSystemFailure> skipped =
        List.of(
            new CodeSystemFailure(
                null, "http://example.com/system", null, "VALIDATION", "Missing FHIR version"));
    CodeSystemRefreshResult result = new CodeSystemRefreshResult(List.of(), List.of(), skipped);

    // when
    codeSystemJobExecutionService.finish(execution, result);

    // then
    verify(codeSystemJobExecutionRepository).save(execution);
    assertEquals(Status.FAILED, execution.getStatus());
    assertEquals(skipped, execution.getSkippedCodeSystems());
    assertTrue(execution.getFailures().isEmpty());
    assertTrue(execution.getSuccessfulCodeSystems().isEmpty());
    assertEquals(
        "0 code system update failure(s), 1 skipped code system entry/entries",
        execution.getFailureMessage());
    assertNotNull(execution.getCompletedAt());
    assertEquals(
        Duration.between(execution.getStartedAt(), execution.getCompletedAt()).toMillis(),
        execution.getDurationMs());
  }

  @Test
  void failPersistsJobLevelErrorWithoutInventingCodeSystemFailures() {
    // given
    CodeSystemJobExecutionState execution = runningExecution(Instant.now().minusSeconds(30));
    IllegalStateException error = new IllegalStateException("Search request failed");

    // when
    codeSystemJobExecutionService.fail(execution, error);

    // then
    verify(codeSystemJobExecutionRepository).save(execution);
    assertEquals(Status.FAILED, execution.getStatus());
    assertEquals(error.toString(), execution.getFailureMessage());
    assertNotNull(execution.getCompletedAt());
  }

  @Test
  void testFailInterruptedJobsMarksRunningRecordsFailed() {
    CodeSystemJobExecutionState first = runningExecution(Instant.now().minusSeconds(600));
    CodeSystemJobExecutionState second =
        runningExecution(Instant.now().minusSeconds(60)).toBuilder().id("job-2").build();
    when(codeSystemJobExecutionRepository.findByStatusAndStartedAtBefore(
            eq(Status.RUNNING), any(Instant.class)))
        .thenReturn(List.of(first, second));

    codeSystemJobExecutionService.failInterruptedJobs();

    verify(codeSystemJobExecutionRepository).save(first);
    verify(codeSystemJobExecutionRepository).save(second);
    assertEquals(Status.FAILED, first.getStatus());
    assertEquals(Status.FAILED, second.getStatus());
    assertNotNull(first.getCompletedAt());
    assertNotNull(second.getCompletedAt());
  }

  @Test
  void testFailInterruptedJobsIgnoresJobsStartedAfterServiceStart() {
    when(codeSystemJobExecutionRepository.findByStatusAndStartedAtBefore(
            eq(Status.RUNNING), any(Instant.class)))
        .thenReturn(List.of());

    codeSystemJobExecutionService.failInterruptedJobs();

    Instant serviceStartedAt =
        (Instant) ReflectionTestUtils.getField(codeSystemJobExecutionService, "serviceStartedAt");
    verify(codeSystemJobExecutionRepository)
        .findByStatusAndStartedAtBefore(Status.RUNNING, serviceStartedAt);
  }

  @Test
  void testFailInterruptedJobsDoesNothingWhenNoneRunning() {
    when(codeSystemJobExecutionRepository.findByStatusAndStartedAtBefore(
            eq(Status.RUNNING), any(Instant.class)))
        .thenReturn(List.of());

    codeSystemJobExecutionService.failInterruptedJobs();

    verify(codeSystemJobExecutionRepository, never()).save(any());
  }

  @Test
  void testFailInterruptedJobsNeverThrows() {
    when(codeSystemJobExecutionRepository.findByStatusAndStartedAtBefore(
            eq(Status.RUNNING), any(Instant.class)))
        .thenThrow(new RuntimeException("Mongo is down"));

    assertDoesNotThrow(() -> codeSystemJobExecutionService.failInterruptedJobs());
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  void testIsJobRunningReflectsRunningRecordInDatabase(boolean running) {
    when(codeSystemJobExecutionRepository.existsByStatus(Status.RUNNING)).thenReturn(running);

    assertEquals(running, codeSystemJobExecutionService.isJobRunning());
  }

  @Test
  void testGetLatestJobStatusReturnsRunningWhenAJobIsRunning() {
    when(codeSystemJobExecutionRepository.existsByStatus(Status.RUNNING)).thenReturn(true);

    Optional<CodeSystemJobAdminStatus> jobStatus =
        codeSystemJobExecutionService.getLatestJobStatus();

    assertEquals(CodeSystemJobAdminStatus.running(), jobStatus.orElseThrow());
  }

  @ParameterizedTest
  @EnumSource(
      value = Status.class,
      names = {"COMPLETED", "COMPLETED_WITH_FAILURES", "FAILED"})
  void testGetLatestJobStatusReturnsMostRecentlyFinishedJobWithCounts(Status status) {
    // given
    Instant completedAt = Instant.now();
    CodeSystemFailure problem = new CodeSystemFailure(null, "http://x", null, "SAVE", "error");
    CodeSystemJobExecutionState execution =
        finishedExecution(status, completedAt).toBuilder()
            .successfulCodeSystems(
                List.of(
                    new CodeSystemUpdate("1", "http://a", "1"),
                    new CodeSystemUpdate("2", "http://a", "2")))
            .failures(List.of(problem))
            .skippedCodeSystems(List.of(problem, problem, problem))
            .build();
    when(codeSystemJobExecutionRepository.existsByStatus(Status.RUNNING)).thenReturn(false);
    when(codeSystemJobExecutionRepository.findFirstByStatusInOrderByCompletedAtDesc(
            List.of(Status.COMPLETED, Status.COMPLETED_WITH_FAILURES, Status.FAILED)))
        .thenReturn(Optional.of(execution));

    // when
    Optional<CodeSystemJobAdminStatus> jobStatus =
        codeSystemJobExecutionService.getLatestJobStatus();

    // then
    assertEquals(
        new CodeSystemJobAdminStatus(status, completedAt, 2, 1, 3), jobStatus.orElseThrow());
  }

  @Test
  void testGetLatestJobStatusReturnsNullCountsForJobsWithoutRecordedDetails() {
    // given
    Instant completedAt = Instant.now();
    when(codeSystemJobExecutionRepository.existsByStatus(Status.RUNNING)).thenReturn(false);
    when(codeSystemJobExecutionRepository.findFirstByStatusInOrderByCompletedAtDesc(any()))
        .thenReturn(Optional.of(finishedExecution(Status.COMPLETED, completedAt)));

    // when
    Optional<CodeSystemJobAdminStatus> jobStatus =
        codeSystemJobExecutionService.getLatestJobStatus();

    // then
    assertEquals(
        new CodeSystemJobAdminStatus(Status.COMPLETED, completedAt, null, null, null),
        jobStatus.orElseThrow());
  }

  @Test
  void testGetLatestJobStatusIsEmptyWhenNoJobHasRun() {
    when(codeSystemJobExecutionRepository.existsByStatus(Status.RUNNING)).thenReturn(false);
    when(codeSystemJobExecutionRepository.findFirstByStatusInOrderByCompletedAtDesc(any()))
        .thenReturn(Optional.empty());

    assertTrue(codeSystemJobExecutionService.getLatestJobStatus().isEmpty());
  }

  @ParameterizedTest
  @EnumSource(
      value = Status.class,
      names = {"COMPLETED", "COMPLETED_WITH_FAILURES"})
  void testGetLastCompletedJobIncludesJobsCompletedWithFailures(Status status) {
    // given
    Instant completedAt = Instant.now();
    when(codeSystemJobExecutionRepository.findFirstByStatusInOrderByCompletedAtDesc(
            List.of(Status.COMPLETED, Status.COMPLETED_WITH_FAILURES)))
        .thenReturn(Optional.of(finishedExecution(status, completedAt)));

    // when
    Optional<CodeSystemJobStatus> jobStatus = codeSystemJobExecutionService.getLastCompletedJob();

    // then
    assertEquals(new CodeSystemJobStatus(status, completedAt), jobStatus.orElseThrow());
  }

  @Test
  void testGetLastCompletedJobIsEmptyWhenNoJobHasCompleted() {
    // given
    when(codeSystemJobExecutionRepository.findFirstByStatusInOrderByCompletedAtDesc(
            List.of(Status.COMPLETED, Status.COMPLETED_WITH_FAILURES)))
        .thenReturn(Optional.empty());

    // when
    Optional<CodeSystemJobStatus> jobStatus = codeSystemJobExecutionService.getLastCompletedJob();

    // then
    assertTrue(jobStatus.isEmpty());
  }

  @Test
  void testGetFailedCodeSystemRunsReturnsFailedThenSkippedCodeSystemsNewestRunFirst() {
    Instant newerStartedAt = Instant.parse("2026-11-10T02:00:00Z");
    Instant olderStartedAt = Instant.parse("2026-11-09T02:00:00Z");
    CodeSystemJobExecutionState newer =
        CodeSystemJobExecutionState.builder()
            .id("job-newer")
            .status(Status.COMPLETED_WITH_FAILURES)
            .startedAt(newerStartedAt)
            .completedAt(newerStartedAt.plusSeconds(300))
            .failures(
                List.of(
                    new CodeSystemFailure(
                        "cs-1", "http://loinc.org", "2.78", "SAVE", "save blew up")))
            .skippedCodeSystems(
                List.of(
                    new CodeSystemFailure(
                        "cs-2", "http://snomed.info/sct", null, "VALIDATE", "missing version")))
            .build();
    CodeSystemJobExecutionState older =
        CodeSystemJobExecutionState.builder()
            .id("job-older")
            .status(Status.COMPLETED)
            .startedAt(olderStartedAt)
            .completedAt(olderStartedAt.plusSeconds(200))
            .failures(List.of())
            .skippedCodeSystems(List.of())
            .build();
    when(codeSystemJobExecutionRepository.findByStatusInOrderByStartedAtDesc(
            eq(List.of(Status.COMPLETED, Status.COMPLETED_WITH_FAILURES, Status.FAILED)),
            any(Pageable.class)))
        .thenReturn(List.of(newer, older));

    List<FailedCodeSystemRun> runs = codeSystemJobExecutionService.getFailedCodeSystemRuns(4);

    assertEquals(
        List.of(
            new FailedCodeSystemRun(
                "job-newer",
                newerStartedAt,
                newerStartedAt.plusSeconds(300),
                Status.COMPLETED_WITH_FAILURES,
                List.of(
                    new FailedCodeSystem(
                        "http://loinc.org", "2.78", CodeSystemReportStatus.FAILED, "save blew up"),
                    new FailedCodeSystem(
                        "http://snomed.info/sct",
                        null,
                        CodeSystemReportStatus.SKIPPED,
                        "missing version"))),
            new FailedCodeSystemRun(
                "job-older",
                olderStartedAt,
                olderStartedAt.plusSeconds(200),
                Status.COMPLETED,
                List.of())),
        runs);
  }

  @Test
  void testGetFailedCodeSystemRunsLimitsTheQueryToTheRequestedNumberOfRuns() {
    when(codeSystemJobExecutionRepository.findByStatusInOrderByStartedAtDesc(
            any(), any(Pageable.class)))
        .thenReturn(List.of());

    List<FailedCodeSystemRun> runs = codeSystemJobExecutionService.getFailedCodeSystemRuns(7);

    assertTrue(runs.isEmpty());
    verify(codeSystemJobExecutionRepository)
        .findByStatusInOrderByStartedAtDesc(any(), eq(PageRequest.ofSize(7)));
  }

  @Test
  void testGetFailedCodeSystemRunsToleratesRunsWithoutRecordedCodeSystems() {
    Instant startedAt = Instant.parse("2026-11-10T02:00:00Z");
    when(codeSystemJobExecutionRepository.findByStatusInOrderByStartedAtDesc(
            any(), any(Pageable.class)))
        .thenReturn(
            List.of(
                CodeSystemJobExecutionState.builder()
                    .id("job-1")
                    .status(Status.FAILED)
                    .startedAt(startedAt)
                    .build()));

    List<FailedCodeSystemRun> runs = codeSystemJobExecutionService.getFailedCodeSystemRuns(4);

    assertEquals(1, runs.size());
    assertTrue(runs.get(0).codeSystems().isEmpty());
    assertEquals(Status.FAILED, runs.get(0).status());
    assertEquals(startedAt, runs.get(0).startedAt());
  }
}
