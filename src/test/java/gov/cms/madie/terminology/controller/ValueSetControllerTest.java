package gov.cms.madie.terminology.controller;

import gov.cms.madie.terminology.dto.MadieValueSetDto;
import gov.cms.madie.terminology.models.MadieValueSet;
import gov.cms.madie.terminology.models.ValueSetError;
import gov.cms.madie.terminology.service.ValueSetExpansionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ValueSetControllerTest {

  @Mock private ValueSetExpansionService valueSetExpansionService;

  @InjectMocks private ValueSetController valueSetController;

  @Test
  void expandValueSetsReturnsOkWithMappedResponseBody() {
    String url = "https://example.com/fhir/ValueSet/test";
    String version = "1.0.0";
    String valueSetExpansion = "{\"resourceType\":\"ValueSet\"}";

    MadieValueSet serviceResult =
        MadieValueSet.builder()
            .url(url)
            .version(version)
            .valueSet(valueSetExpansion)
            .error(ValueSetError.NOT_FOUND)
            .build();

    when(valueSetExpansionService.getValueSet(url, version)).thenReturn(serviceResult);

    ResponseEntity<MadieValueSetDto> response = valueSetController.expandValueSets(url, version);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals(url, response.getBody().getUrl());
    assertEquals(version, response.getBody().getVersion());
    assertEquals(valueSetExpansion, response.getBody().getValueSetExpansion());
    assertEquals(ValueSetError.NOT_FOUND, response.getBody().getErrorCode());
    verify(valueSetExpansionService).getValueSet(url, version);
  }

  @Test
  void expandValueSetsPassesNullVersionToService() {
    String url = "https://example.com/fhir/ValueSet/test";

    MadieValueSet serviceResult =
        MadieValueSet.builder()
            .url(url)
            .version(null)
            .valueSet("{\"resourceType\":\"ValueSet\"}")
            .build();

    when(valueSetExpansionService.getValueSet(url, null)).thenReturn(serviceResult);

    ResponseEntity<MadieValueSetDto> response = valueSetController.expandValueSets(url, null);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals(url, response.getBody().getUrl());
    assertNull(response.getBody().getVersion());
    verify(valueSetExpansionService).getValueSet(url, null);
  }
}
