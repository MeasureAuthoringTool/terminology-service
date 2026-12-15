package gov.cms.madie.terminology.controller;

import gov.cms.madie.terminology.audit.AdminAuditService;
import gov.cms.madie.terminology.audit.AdminAuditService.Action;
import gov.cms.madie.terminology.audit.AuditResource;
import gov.cms.madie.terminology.audit.AuditResource.ResourceType;
import gov.cms.madie.terminology.dto.CodeSystemJobAdminStatus;
import gov.cms.madie.terminology.dto.FailedCodeSystemRun;
import gov.cms.madie.terminology.models.CodeSystem;
import gov.cms.madie.terminology.service.CodeSystemExportService;
import gov.cms.madie.terminology.service.CodeSystemJobExecutionService;
import gov.cms.madie.terminology.service.CodeSystemService;
import gov.cms.madie.terminology.task.UpdateCodeSystemTask;
import gov.cms.madie.terminology.util.PagingUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping(path = "/terminology/admin")
@Slf4j
@RequiredArgsConstructor
public class AdminController {

  private static final DateTimeFormatter FILENAME_TIMESTAMP =
      DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
  private static final String UPDATE_CODE_SYSTEMS_AUDIT_DESCRIPTION =
      "Update Code Systems: started job to refresh all code systems from VSAC";
  private static final String CODE_SYSTEM_JOB_ALREADY_RUNNING =
      "Code System update Job already running.";

  /** Job runs covered by the Failed Code System Report when the caller does not ask for a count. */
  static final int DEFAULT_REPORT_RUNS = 4;

  /** Upper bound on the report's run count, so one call can't pull the whole job history. */
  static final int MAX_REPORT_RUNS = 50;

  private final UpdateCodeSystemTask updateCodeSystemTask;
  private final CodeSystemService codeSystemService;
  private final CacheManager cacheManager;
  private final CodeSystemExportService codeSystemExportService;
  private final AdminAuditService adminAuditService;
  private final CodeSystemJobExecutionService codeSystemJobExecutionService;

  @PostMapping(
      path = "/code-system",
      produces = MediaType.APPLICATION_JSON_VALUE,
      consumes = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("hasRole('MADIE-ADMIN')")
  public ResponseEntity<CodeSystem> createCodeSystem(
      Principal principal, @Valid @RequestBody CodeSystem codeSystem) {
    log.info(
        "Admin user [{}] is creating a new code system version for"
            + " name: [{}] oid: [{}] fullUrl: [{}] version: [{}]",
        principal.getName(),
        codeSystem.getName(),
        codeSystem.getOid(),
        codeSystem.getFullUrl(),
        codeSystem.getVersion());
    CodeSystem created = codeSystemService.createCodeSystem(codeSystem);
    adminAuditService.logAdminAction(principal, Action.CREATE, AuditResource.from(created));
    return ResponseEntity.status(HttpStatus.CREATED).body(created);
  }

  @PutMapping(
      path = "/code-system/{id}",
      produces = MediaType.APPLICATION_JSON_VALUE,
      consumes = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("hasRole('MADIE-ADMIN')")
  public ResponseEntity<CodeSystem> updateCodeSystem(
      Principal principal, @PathVariable String id, @Valid @RequestBody CodeSystem codeSystem) {
    log.info(
        "Admin user [{}] is updating code system with id: [{}]"
            + " name: [{}] oid: [{}] fullUrl: [{}] version: [{}]",
        principal.getName(),
        id,
        codeSystem.getName(),
        codeSystem.getOid(),
        codeSystem.getFullUrl(),
        codeSystem.getVersion());
    CodeSystem updated = codeSystemService.updateCodeSystem(id, codeSystem);
    adminAuditService.logAdminAction(principal, Action.UPDATE, AuditResource.from(updated));
    return ResponseEntity.ok().body(updated);
  }

  @DeleteMapping(path = "/code-system/{id}")
  @PreAuthorize("hasRole('MADIE-ADMIN')")
  public ResponseEntity<Void> deleteCodeSystem(Principal principal, @PathVariable String id) {
    log.info("Admin user [{}] is deleting code system with id: [{}]", principal.getName(), id);
    CodeSystem deleted = codeSystemService.deleteCodeSystem(id);
    adminAuditService.logAdminAction(principal, Action.DELETE, AuditResource.from(deleted));
    return ResponseEntity.noContent().build();
  }

  @DeleteMapping(path = "/cache/evict")
  @PreAuthorize("hasRole('MADIE-ADMIN')")
  public ResponseEntity<List<String>> evictAllCaches(Principal principal) {
    List<String> evictedCaches = new ArrayList<>(cacheManager.getCacheNames());
    log.info("Admin user [{}] is evicting all caches: {}", principal.getName(), evictedCaches);
    evictedCaches.forEach(cacheName -> cacheManager.getCache(cacheName).clear());
    return ResponseEntity.ok(evictedCaches);
  }

  @PostMapping(path = "/trigger-code-system-refresh")
  @PreAuthorize("hasRole('MADIE-ADMIN')")
  public ResponseEntity<String> triggerCodeSystemRefresh(Principal principal) {

    if (updateCodeSystemTask.startJob(principal.getName())) {
      adminAuditService.logAdminAction(
          principal,
          Action.UPDATE,
          AuditResource.bulk(ResourceType.CODE_SYSTEM, UPDATE_CODE_SYSTEMS_AUDIT_DESCRIPTION));
      return ResponseEntity.ok("Code system refresh has been started");
    }

    return ResponseEntity.status(HttpStatus.CONFLICT).body(CODE_SYSTEM_JOB_ALREADY_RUNNING);
  }

  @GetMapping("/code-system-job-status")
  @PreAuthorize("hasRole('MADIE-ADMIN')")
  public ResponseEntity<CodeSystemJobAdminStatus> getCodeSystemJobStatus() {
    return codeSystemJobExecutionService
        .getLatestJobStatus()
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.noContent().build());
  }

  @GetMapping("/code-system-job-failures")
  @PreAuthorize("hasRole('MADIE-ADMIN')")
  public ResponseEntity<List<FailedCodeSystemRun>> getCodeSystemJobFailures(
      Principal principal,
      @RequestParam(required = false, defaultValue = "" + DEFAULT_REPORT_RUNS, name = "runs")
          int runs) {
    if (runs < 1 || runs > MAX_REPORT_RUNS) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "runs must be between 1 and " + MAX_REPORT_RUNS);
    }
    log.info(
        "Admin user [{}] is generating the Failed Code System Report for the {} most recent"
            + " code system update job run(s)",
        principal.getName(),
        runs);
    return ResponseEntity.ok(codeSystemJobExecutionService.getFailedCodeSystemRuns(runs));
  }

  @GetMapping("/codesystems")
  public ResponseEntity<Page<CodeSystem>> getCodeSystems(
      @RequestParam(required = false, defaultValue = "10", name = "limit") int limit,
      @RequestParam(required = false, defaultValue = "0", name = "page") int page,
      @RequestParam(required = false, name = "sortInfo") String sortInfo,
      @RequestParam(required = false, name = "filterField") String filterField,
      @RequestParam(required = false, name = "searchText") String searchText) {

    Pageable pageReq = PagingUtil.buildPageable(page, limit, sortInfo, "title", this::mapSortField);
    return ResponseEntity.ok(codeSystemService.getCodeSystems(pageReq, filterField, searchText));
  }

  @PutMapping(value = "/codesystems/export", produces = CodeSystemExportService.XLSX_MEDIA_TYPE)
  @PreAuthorize("hasRole('MADIE-ADMIN')")
  public ResponseEntity<byte[]> exportCodeSystems(
      @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
      Principal principal) {
    log.info(
        "Admin user [{}] is generating a Code System Export (all code systems)",
        principal.getName());

    byte[] workbook = codeSystemExportService.generateCodeSystemExport(authorization);

    String filename =
        "CodeSystemExport_" + LocalDateTime.now().format(FILENAME_TIMESTAMP) + ".xlsx";

    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(CodeSystemExportService.XLSX_MEDIA_TYPE))
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
        .body(workbook);
  }

  private String mapSortField(String sortField) {
    return switch (sortField) {
      case "name" -> "name";
      case "FHIR Version" -> "version.fhirVersion";
      case "vsacVersion" -> "version.vsacVersion";
      case "fullUrl" -> "fullUrl";
      case "oid" -> "oid";
      case "lastUpdated" -> "lastUpdated";
      case "isLatestVersion" -> "isLatestVersion";
      default -> "title";
    };
  }
}
