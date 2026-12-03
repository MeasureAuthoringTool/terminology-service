package gov.cms.madie.terminology.controller;

import gov.cms.madie.terminology.dto.MadieValueSetDto;
import gov.cms.madie.terminology.models.MadieValueSet;
import gov.cms.madie.terminology.service.ValueSetExpansionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/terminology")
@Slf4j
@RequiredArgsConstructor
public class ValueSetController {
  private final ValueSetExpansionService valueSetExpansionService;

  /**
   * This API fetches the value set expansion for a given URL and version.
   *
   * @param url value set url
   * @param version value set version
   */
  @GetMapping(path = "/value-set/expand", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<MadieValueSetDto> expandValueSets(
      @RequestParam String url, @RequestParam(required = false) String version) {
    log.info("Fetching the expansion for ValueSet with URL: {} and version: {}", url, version);

    MadieValueSet result = valueSetExpansionService.getValueSet(url, version);

    return ResponseEntity.ok()
        .body(
            MadieValueSetDto.builder()
                .url(result.getUrl())
                .version(result.getVersion())
                .valueSetExpansion(result.getValueSet())
                .errorCode(result.getError())
                .build());
  }
}
