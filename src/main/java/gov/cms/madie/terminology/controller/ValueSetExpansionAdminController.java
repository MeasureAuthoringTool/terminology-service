package gov.cms.madie.terminology.controller;

import gov.cms.madie.terminology.audit.AdminAuditService;
import gov.cms.madie.terminology.audit.AdminAuditService.Action;
import gov.cms.madie.terminology.audit.AuditResource;
import gov.cms.madie.terminology.audit.AuditResource.ResourceType;
import gov.cms.madie.terminology.dto.ValueSetDisplayForAdmin;
import gov.cms.madie.terminology.models.MadieValueSet;
import gov.cms.madie.terminology.service.ValueSetExpansionService;
import gov.cms.madie.terminology.util.PagingUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping(path = "/terminology/admin")
@Slf4j
@RequiredArgsConstructor
public class ValueSetExpansionAdminController {

  private static final String UPDATE_VSES_DATA_AUDIT_DESCRIPTION =
      "Update VSES Data: started job to refresh value set expansions from TX.FHIR for ";

  private final ValueSetExpansionService vses;
  private final AdminAuditService adminAuditService;

  @GetMapping(
      value = "/implementation-guides/value-sets",
      produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("hasRole('MADIE-ADMIN')")
  public ResponseEntity<List<String>> getValueSetDependencies(
      Principal principal,
      @RequestParam(required = false) String ig,
      @RequestParam(required = false) String version) {
    if (StringUtils.isNotBlank(ig) && StringUtils.isNotBlank(version)) {
      log.info(
          "Admin User [{}] requested Value Set dependencies for IG {}, version {}",
          principal.getName(),
          ig,
          version);
      return ResponseEntity.ok(vses.getValueSetDependencies(ig, version));
    }
    log.info("Admin User [{}] requested Value Set dependencies for all IGs", principal.getName());
    return ResponseEntity.ok(vses.getValueSetDependencies());
  }

  @GetMapping(
      value = "/implementation-guides/update-value-sets",
      produces = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("hasRole('MADIE-ADMIN')")
  public ResponseEntity<Void> updateValueSetDependencies(
      @RequestParam(required = false) String ig,
      @RequestParam(required = false) String version,
      Principal principal) {
    if (!vses.tryAcquireValueSetUpdate()) {
      log.warn(
          "Admin User [{}] request to update Value Set dependencies was rejected because an "
              + "update is already in progress.",
          principal.getName());
      return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }

    if (StringUtils.isNotBlank(ig) && StringUtils.isNotBlank(version)) {
      log.info(
          "Admin User [{}] is updating Value Set dependencies for IG {} version {}.",
          principal.getName(),
          ig,
          version);
      try {
        vses.updateIgValueSetDependencies(ig, version);
      } catch (RuntimeException e) {
        vses.releaseValueSetUpdate();
        throw e;
      }
      adminAuditService.logAdminAction(
          principal,
          Action.UPDATE,
          AuditResource.bulk(
              ResourceType.VALUE_SET,
              UPDATE_VSES_DATA_AUDIT_DESCRIPTION
                  + "implementation guide "
                  + ig
                  + " version "
                  + version));
    } else {
      log.info(
          "Admin User [{}] is updating Value Set dependencies for all IGs.", principal.getName());
      try {
        vses.updateValueSetDependencies();
      } catch (RuntimeException e) {
        vses.releaseValueSetUpdate();
        throw e;
      }
      adminAuditService.logAdminAction(
          principal,
          Action.UPDATE,
          AuditResource.bulk(
              ResourceType.VALUE_SET,
              UPDATE_VSES_DATA_AUDIT_DESCRIPTION + "all implementation guides"));
    }
    return ResponseEntity.status(HttpStatus.ACCEPTED).build();
  }

  @GetMapping(value = "/implementation-guides", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<String>> getImplementationGuides() {
    return ResponseEntity.ok(vses.getImplementationGuides());
  }

  @PutMapping(
      value = "/value-set",
      produces = MediaType.APPLICATION_JSON_VALUE,
      consumes = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("hasRole('MADIE-ADMIN')")
  public ResponseEntity<MadieValueSet> upsertValueSet(
      Principal principal, @Valid @RequestBody MadieValueSet valueSet) {
    log.info(
        "Admin user [{}] is upserting value set with url: [{}] version: [{}]",
        principal.getName(),
        valueSet.getUrl(),
        valueSet.getVersion());
    MadieValueSet updated = vses.upsertValueSet(valueSet);
    adminAuditService.logAdminAction(principal, Action.UPDATE, AuditResource.from(updated));
    return ResponseEntity.ok().body(updated);
  }

  @PostMapping(
      value = "/value-set",
      produces = MediaType.APPLICATION_JSON_VALUE,
      consumes = MediaType.APPLICATION_JSON_VALUE)
  @PreAuthorize("hasRole('MADIE-ADMIN')")
  public ResponseEntity<MadieValueSet> addValueSet(
      Principal principal, @Valid @RequestBody ValueSetDisplayForAdmin valueSet) {
    log.info(
        "Admin user [{}] is adding a new value set with url: [{}] version: [{}]",
        principal.getName(),
        valueSet.getUrl(),
        valueSet.getVersion());
    MadieValueSet created = vses.addValueSet(valueSet);
    adminAuditService.logAdminAction(principal, Action.CREATE, AuditResource.from(created));
    return ResponseEntity.status(HttpStatus.CREATED).body(created);
  }

  @DeleteMapping(value = "/value-set/{id}")
  @PreAuthorize("hasRole('MADIE-ADMIN')")
  public ResponseEntity<Void> deleteValueSet(Principal principal, @PathVariable String id) {
    log.info("Admin user [{}] is deleting value set with id: [{}]", principal.getName(), id);
    MadieValueSet deleted = vses.deleteValueSet(id);
    adminAuditService.logAdminAction(principal, Action.DELETE, AuditResource.from(deleted));
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/valuesets")
  public ResponseEntity<Page<ValueSetDisplayForAdmin>> getValueSets(
      @RequestParam(required = false, defaultValue = "10") int limit,
      @RequestParam(required = false, defaultValue = "0") int page,
      @RequestParam(required = false) String sortInfo,
      @RequestParam(required = false) String searchTerm) {

    Pageable pageReq =
        PagingUtil.buildPageable(page, limit, sortInfo, "lastUpdated", this::mapSortField);

    return ResponseEntity.ok(vses.getValueSets(pageReq, searchTerm));
  }

  private String mapSortField(String sortField) {
    return switch (sortField) {
      case "url" -> "url";
      case "version" -> "version";
      case "lastUpdated" -> "lastUpdated";
      case "manuallyModified" -> "manuallyModified";
      case "unavailable" -> "unavailable";
      default -> "lastUpdated";
    };
  }
}
