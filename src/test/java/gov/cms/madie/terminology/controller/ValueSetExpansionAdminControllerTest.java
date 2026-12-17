package gov.cms.madie.terminology.controller;

import gov.cms.madie.terminology.audit.AdminAuditService;
import gov.cms.madie.terminology.audit.AdminAuditService.Action;
import gov.cms.madie.terminology.audit.AuditResource;
import gov.cms.madie.terminology.audit.AuditResource.ResourceType;
import gov.cms.madie.terminology.dto.ValueSetDisplayForAdmin;
import gov.cms.madie.terminology.exceptions.DuplicateValueSetException;
import gov.cms.madie.terminology.exceptions.InvalidValueSetException;
import gov.cms.madie.terminology.exceptions.ValueSetNotFoundException;
import gov.cms.madie.terminology.models.MadieValueSet;
import gov.cms.madie.terminology.service.ValueSetExpansionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.security.Principal;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ValueSetExpansionAdminControllerTest {

  @Mock private ValueSetExpansionService vses;
  @Mock private AdminAuditService adminAuditService;
  @InjectMocks private ValueSetExpansionAdminController controller;

  private static final String TEST_USER = "test.admin.user";
  private static final String MOCK_VALUE_SET_JSON =
      """
      {
        "resourceType": "ValueSet",
        "id": "test-vs",
        "url": "http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3",
        "version": "20230401",
        "status": "active",
        "expansion": {
          "contains": [
            { "system": "http://snomed.info/sct", "code": "123456789", "display": "Test Concept" }
          ]
        }
      }
      """;

  private Principal principal;
  private MadieValueSet madieValueSet;

  @BeforeEach
  void setUp() {
    principal = mock(Principal.class);

    madieValueSet =
        MadieValueSet.builder()
            .id("test-id")
            .url("http://cts.nlm.nih.gov/fhir/ValueSet/2.16.840.1.113883.3.464.1003.101.12.1001")
            .version("20240101")
            .valueSet(MOCK_VALUE_SET_JSON)
            .build();
  }

  @Test
  void testUpsertValueSetSuccessfully() {
    when(principal.getName()).thenReturn(TEST_USER);
    when(vses.upsertValueSet(any(MadieValueSet.class))).thenReturn(madieValueSet);

    ResponseEntity<MadieValueSet> response = controller.upsertValueSet(principal, madieValueSet);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(madieValueSet, response.getBody());
    verify(vses, times(1)).upsertValueSet(any(MadieValueSet.class));
    verify(adminAuditService)
        .logAdminAction(principal, Action.UPDATE, AuditResource.from(madieValueSet));
  }

  @Test
  void testUpsertValueSetNotFoundDoesNotAudit() {
    when(principal.getName()).thenReturn(TEST_USER);
    doThrow(new ValueSetNotFoundException("ValueSet not found"))
        .when(vses)
        .upsertValueSet(any(MadieValueSet.class));

    assertThrows(
        ValueSetNotFoundException.class, () -> controller.upsertValueSet(principal, madieValueSet));
    verifyNoInteractions(adminAuditService);
  }

  @Test
  void testAddValueSetSuccessfully() {
    when(principal.getName()).thenReturn(TEST_USER);
    ValueSetDisplayForAdmin request =
        ValueSetDisplayForAdmin.builder()
            .url(madieValueSet.getUrl())
            .version(madieValueSet.getVersion())
            .valueSet(MOCK_VALUE_SET_JSON)
            .build();
    when(vses.addValueSet(any(ValueSetDisplayForAdmin.class))).thenReturn(madieValueSet);

    ResponseEntity<MadieValueSet> response = controller.addValueSet(principal, request);

    assertEquals(HttpStatus.CREATED, response.getStatusCode());
    assertEquals(madieValueSet, response.getBody());
    verify(vses, times(1)).addValueSet(request);
    verify(adminAuditService)
        .logAdminAction(principal, Action.CREATE, AuditResource.from(madieValueSet));
  }

  @Test
  void testAddValueSetPropagatesInvalidValueSetException() {
    when(principal.getName()).thenReturn(TEST_USER);
    ValueSetDisplayForAdmin request =
        ValueSetDisplayForAdmin.builder()
            .url(madieValueSet.getUrl())
            .valueSet(MOCK_VALUE_SET_JSON)
            .build();
    doThrow(new InvalidValueSetException("bad json")).when(vses).addValueSet(request);

    assertThrows(InvalidValueSetException.class, () -> controller.addValueSet(principal, request));
    verifyNoInteractions(adminAuditService);
  }

  @Test
  void testAddValueSetPropagatesDuplicateValueSetException() {
    when(principal.getName()).thenReturn(TEST_USER);
    ValueSetDisplayForAdmin request =
        ValueSetDisplayForAdmin.builder()
            .url(madieValueSet.getUrl())
            .version(madieValueSet.getVersion())
            .valueSet(MOCK_VALUE_SET_JSON)
            .build();
    doThrow(new DuplicateValueSetException("duplicate")).when(vses).addValueSet(request);

    assertThrows(
        DuplicateValueSetException.class, () -> controller.addValueSet(principal, request));
  }

  @Test
  void testDeleteValueSetSuccessfully() {
    when(principal.getName()).thenReturn(TEST_USER);
    when(vses.deleteValueSet(anyString())).thenReturn(madieValueSet);

    ResponseEntity<Void> response = controller.deleteValueSet(principal, madieValueSet.getId());

    assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
    verify(vses, times(1)).deleteValueSet(madieValueSet.getId());
    verify(adminAuditService)
        .logAdminAction(principal, Action.DELETE, AuditResource.from(madieValueSet));
  }

  @Test
  void testDeleteValueSetNotFound() {
    when(principal.getName()).thenReturn(TEST_USER);
    doThrow(new ValueSetNotFoundException("ValueSet not found for id: nonexistent"))
        .when(vses)
        .deleteValueSet(anyString());

    assertThrows(
        ValueSetNotFoundException.class, () -> controller.deleteValueSet(principal, "nonexistent"));
    verifyNoInteractions(adminAuditService);
  }

  @Test
  void testUpdateValueSetDependenciesForAllIgsAudits() {
    when(principal.getName()).thenReturn(TEST_USER);
    when(vses.tryAcquireValueSetUpdate()).thenReturn(true);

    ResponseEntity<Void> response = controller.updateValueSetDependencies(null, null, principal);

    assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
    verify(vses, times(1)).updateValueSetDependencies();
    verify(adminAuditService)
        .logAdminAction(
            principal,
            Action.UPDATE,
            AuditResource.bulk(
                ResourceType.VALUE_SET,
                "Update VSES Data: started job to refresh value set expansions from TX.FHIR"
                    + " for all implementation guides"));
  }

  @Test
  void testUpdateValueSetDependenciesForIgAudits() {
    when(principal.getName()).thenReturn(TEST_USER);
    when(vses.tryAcquireValueSetUpdate()).thenReturn(true);

    ResponseEntity<Void> response =
        controller.updateValueSetDependencies("qicore", "6.0.0", principal);

    assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
    verify(vses, times(1)).updateIgValueSetDependencies("qicore", "6.0.0");
    verify(adminAuditService)
        .logAdminAction(
            principal,
            Action.UPDATE,
            AuditResource.bulk(
                ResourceType.VALUE_SET,
                "Update VSES Data: started job to refresh value set expansions from TX.FHIR"
                    + " for implementation guide qicore version 6.0.0"));
  }

  @Test
  void testUpdateValueSetDependenciesRejectsRequestWhenUpdateIsAlreadyRunning() {
    when(principal.getName()).thenReturn(TEST_USER);
    when(vses.tryAcquireValueSetUpdate()).thenReturn(false);

    ResponseEntity<Void> response = controller.updateValueSetDependencies(null, null, principal);

    assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    verify(vses, never()).updateValueSetDependencies();
    verify(vses, never()).updateIgValueSetDependencies(anyString(), anyString());
    verifyNoInteractions(adminAuditService);
  }

  @Test
  void testGetValueSetsWithDefaultSort() {
    Page<ValueSetDisplayForAdmin> page = new PageImpl<>(Collections.emptyList());
    when(vses.getValueSets(any(Pageable.class), anyString())).thenReturn(page);

    ResponseEntity<Page<ValueSetDisplayForAdmin>> response =
        controller.getValueSets(10, 0, null, "test");

    assertEquals(HttpStatus.OK, response.getStatusCode());

    ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
    ArgumentCaptor<String> searchTermCaptor = ArgumentCaptor.forClass(String.class);
    verify(vses).getValueSets(pageableCaptor.capture(), searchTermCaptor.capture());

    Pageable pageable = pageableCaptor.getValue();

    assertEquals(0, pageable.getPageNumber());
    assertEquals(10, pageable.getPageSize());
    assertEquals("lastUpdated", pageable.getSort().iterator().next().getProperty());
    assertTrue(pageable.getSort().iterator().next().isDescending());
  }

  @Test
  void testGetValueSetsWithAscendingUrlSort() {
    Page<ValueSetDisplayForAdmin> page = new PageImpl<>(Collections.emptyList());
    when(vses.getValueSets(any(Pageable.class), any())).thenReturn(page);

    controller.getValueSets(25, 1, "url,false", null);
    ArgumentCaptor<String> searchTermCaptor = ArgumentCaptor.forClass(String.class);
    ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
    verify(vses).getValueSets(pageableCaptor.capture(), searchTermCaptor.capture());

    Pageable pageable = pageableCaptor.getValue();

    assertEquals(1, pageable.getPageNumber());
    assertEquals(25, pageable.getPageSize());
    assertEquals("url", pageable.getSort().iterator().next().getProperty());
    assertTrue(pageable.getSort().iterator().next().isAscending());
  }

  @Test
  void testGetValueSetsWithDescendingVersionSort() {
    Page<ValueSetDisplayForAdmin> page = new PageImpl<>(Collections.emptyList());
    when(vses.getValueSets(any(Pageable.class), any())).thenReturn(page);

    controller.getValueSets(10, 0, "version,true", null);

    ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
    ArgumentCaptor<String> searchTermCaptor = ArgumentCaptor.forClass(String.class);
    verify(vses).getValueSets(pageableCaptor.capture(), searchTermCaptor.capture());

    Pageable pageable = pageableCaptor.getValue();

    assertEquals("version", pageable.getSort().iterator().next().getProperty());
    assertTrue(pageable.getSort().iterator().next().isDescending());
  }

  @Test
  void testGetValueSetsWithDescendingManuallyModifiedSort() {
    Page<ValueSetDisplayForAdmin> page = new PageImpl<>(Collections.emptyList());
    when(vses.getValueSets(any(Pageable.class), any())).thenReturn(page);

    controller.getValueSets(10, 0, "manuallyModified,true", null);

    ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
    ArgumentCaptor<String> searchTermCaptor = ArgumentCaptor.forClass(String.class);
    verify(vses).getValueSets(pageableCaptor.capture(), searchTermCaptor.capture());

    Pageable pageable = pageableCaptor.getValue();

    assertEquals("manuallyModified", pageable.getSort().iterator().next().getProperty());
    assertTrue(pageable.getSort().iterator().next().isDescending());
  }

  @Test
  void testGetValueSetsWithInvalidSortFieldDefaultsToLastUpdated() {
    Page<ValueSetDisplayForAdmin> page = new PageImpl<>(Collections.emptyList());
    when(vses.getValueSets(any(Pageable.class), any())).thenReturn(page);

    controller.getValueSets(10, 0, "badField,false", null);

    ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
    ArgumentCaptor<String> searchTermCaptor = ArgumentCaptor.forClass(String.class);
    verify(vses).getValueSets(pageableCaptor.capture(), searchTermCaptor.capture());

    Pageable pageable = pageableCaptor.getValue();

    assertEquals("lastUpdated", pageable.getSort().iterator().next().getProperty());
    assertTrue(pageable.getSort().iterator().next().isAscending());
  }

  @Test
  void testGetValueSetsWithMalformedSortInfoDefaultsToLastUpdatedDesc() {
    Page<ValueSetDisplayForAdmin> page = new PageImpl<>(Collections.emptyList());
    when(vses.getValueSets(any(Pageable.class), any())).thenReturn(page);

    controller.getValueSets(10, 0, "url", null);

    ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
    ArgumentCaptor<String> searchTermCaptor = ArgumentCaptor.forClass(String.class);
    verify(vses).getValueSets(pageableCaptor.capture(), searchTermCaptor.capture());

    Pageable pageable = pageableCaptor.getValue();

    assertEquals("lastUpdated", pageable.getSort().iterator().next().getProperty());
    assertTrue(pageable.getSort().iterator().next().isDescending());
  }
}
