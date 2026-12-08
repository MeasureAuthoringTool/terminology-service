package gov.cms.madie.terminology.dto;

import gov.cms.madie.terminology.models.CodeSystemJobExecutionState;
import gov.cms.madie.terminology.models.CodeSystemJobExecutionState.CodeSystemFailure;
import gov.cms.madie.terminology.models.CodeSystemJobExecutionState.Status;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public record FailedCodeSystemRun(
    String jobId,
    Instant startedAt,
    Instant completedAt,
    Status status,
    List<FailedCodeSystem> codeSystems) {

  public record FailedCodeSystem(
      String fullUrl, String version, CodeSystemReportStatus status, String message) {}

  public enum CodeSystemReportStatus {
    FAILED,
    SKIPPED
  }

  public static FailedCodeSystemRun from(CodeSystemJobExecutionState execution) {
    List<FailedCodeSystem> codeSystems = new ArrayList<>();
    codeSystems.addAll(map(execution.getFailures(), CodeSystemReportStatus.FAILED));
    codeSystems.addAll(map(execution.getSkippedCodeSystems(), CodeSystemReportStatus.SKIPPED));
    return new FailedCodeSystemRun(
        execution.getId(),
        execution.getStartedAt(),
        execution.getCompletedAt(),
        execution.getStatus(),
        List.copyOf(codeSystems));
  }

  private static List<FailedCodeSystem> map(
      List<CodeSystemFailure> entries, CodeSystemReportStatus status) {
    return Stream.ofNullable(entries)
        .flatMap(List::stream)
        .map(
            entry ->
                new FailedCodeSystem(entry.fullUrl(), entry.version(), status, entry.message()))
        .toList();
  }
}
