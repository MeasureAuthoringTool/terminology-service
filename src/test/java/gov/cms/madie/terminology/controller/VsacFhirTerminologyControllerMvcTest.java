package gov.cms.madie.terminology.controller;

import ca.uhn.fhir.context.FhirContext;
import gov.cms.madie.models.measure.ManifestExpansion;
import gov.cms.madie.terminology.dto.Code;
import gov.cms.madie.terminology.dto.CodeSystemJobStatus;
import gov.cms.madie.terminology.dto.QdmValueSet;
import gov.cms.madie.terminology.dto.ValueSetsSearchCriteria;
import gov.cms.madie.terminology.exceptions.VsacUnauthorizedException;
import gov.cms.madie.terminology.models.CodeSystemJobExecutionState.Status;
import gov.cms.madie.terminology.models.UmlsUser;
import gov.cms.madie.terminology.service.FhirTerminologyService;
import gov.cms.madie.terminology.service.CodeSystemJobExecutionService;
import gov.cms.madie.terminology.service.CodeSystemService;
import gov.cms.madie.terminology.clients.UserServiceClient;
import gov.cms.madie.terminology.service.VsacService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import gov.cms.madie.terminology.config.SecurityConfig;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.security.Principal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.CoreMatchers.*;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.skyscreamer.jsonassert.JSONAssert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(VsacFhirTerminologyController.class)
@ActiveProfiles("test")
@Import(SecurityConfig.class)
class VsacFhirTerminologyControllerMvcTest {

  private static final String TEST_USR = "FAKE";

  @MockitoBean private VsacService vsacService;

  @MockitoBean private FhirTerminologyService fhirTerminologyService;
  @MockitoBean private CodeSystemService codeSystemService;
  @MockitoBean private CodeSystemJobExecutionService codeSystemJobExecutionService;

  @MockitoBean private FhirContext fhirContext;

  @MockitoBean private UserServiceClient userServiceClient;

  @Autowired private MockMvc mockMvc;

  private UmlsUser umlsUser;
  private final List<ManifestExpansion> mockManifests = new ArrayList<>();

  private final List<QdmValueSet> mockQdmValueSets = new ArrayList<>();
  private static final String TEST_USER = "test.user";
  private static final String TEST_API_KEY = "te$tKey";
  private static final String TEST_TOKEN = "test-okta";

  @BeforeEach
  public void setup() {
    umlsUser = UmlsUser.builder().apiKey(TEST_API_KEY).harpId(TEST_USER).build();
    mockManifests.add(
        ManifestExpansion.builder()
            .fullUrl("https://cts.nlm.nih.gov/fhir/Library/ecqm-update-4q2017-eh")
            .id("ecqm-update-4q2017-eh")
            .build());
    mockManifests.add(
        ManifestExpansion.builder()
            .fullUrl("https://cts.nlm.nih.gov/fhir/Library/mu2-update-2012-10-25")
            .id("mu2-update-2012-10-25")
            .build());
    mockQdmValueSets.add(
        QdmValueSet.builder()
            .oid("test-value-set-id-1234")
            .concepts(List.of(QdmValueSet.Concept.builder().code("test-code-052").build()))
            .version("20240101")
            .displayName("test-value-set-display-name")
            .build());
  }

  @Test
  void testGetManifestsSuccessfullyMvc() throws Exception {
    Principal principal = mock(Principal.class);
    when(principal.getName()).thenReturn(TEST_USER);
    when(vsacService.verifyUmlsAccess(anyString())).thenReturn(umlsUser);
    when(fhirTerminologyService.getManifests(any(UmlsUser.class))).thenReturn(mockManifests);
    MvcResult result =
        mockMvc
            .perform(
                MockMvcRequestBuilders.get("/terminology/manifest-list")
                    .with(user(TEST_USR))
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON_VALUE))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(result.getResponse().getStatus(), is(equalTo(200)));
    String content = result.getResponse().getContentAsString();
    verify(fhirTerminologyService, times(1)).getManifests(any(UmlsUser.class));
    assertThat(
        content,
        containsString(
            "[{\"fullUrl\":\"https://cts.nlm.nih.gov/fhir/Library/ecqm-update-4q2017-eh\",\"id\":\"ecqm-update-4q2017-eh\",\"title\":null},{\"fullUrl\":\"https://cts.nlm.nih.gov/fhir/Library/mu2-update-2012-10-25\",\"id\":\"mu2-update-2012-10-25\",\"title\":null}]"));
  }

  @Test
  void testUnAuthorizedUmlsUserWhileFetchingManifestsMvc() throws Exception {
    Principal principal = mock(Principal.class);
    when(principal.getName()).thenReturn(TEST_USER);
    doThrow(new VsacUnauthorizedException("Please login to UMLS before proceeding"))
        .when(vsacService)
        .verifyUmlsAccess(anyString());
    MvcResult result =
        mockMvc
            .perform(
                MockMvcRequestBuilders.get("/terminology/manifest-list")
                    .with(user(TEST_USR))
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON_VALUE))
            .andExpect(status().isUnauthorized())
            .andReturn();
    assertThat(result.getResponse().getStatus(), is(equalTo(401)));
  }

  @Test
  void testGetValueSetsExpansionsSuccessfullyMvc() throws Exception {
    String valueSetsSearchCriteria =
        "{\n"
            + "    \"profile\": \"\",\n"
            + "    \"manifestExpansion\": {\n"
            + "        \"fullUrl\": \"https://cts.nlm.nih.gov/fhir/Library/ecqm-update-2022-05-05\",\n"
            + "        \"id\": \"ecqm-update-2022-05-05\"\n"
            + "    },\n"
            + "    \"valueSetParams\": [\n"
            + "        {\n"
            + "            \"oid\": \"2.16.840.1.113883.3.464.1003.113.11.1090\",\n"
            + "            \"release\": \"\",\n"
            + "            \"version\": \"\",\n"
            + "            \"includeDraft\": true\n"
            + "        }\n"
            + "    ]\n"
            + "}";

    Principal principal = mock(Principal.class);
    when(principal.getName()).thenReturn(TEST_USER);
    when(vsacService.verifyUmlsAccess(anyString())).thenReturn(umlsUser);
    when(fhirTerminologyService.getValueSetsExpansionsForQdm(
            any(ValueSetsSearchCriteria.class), any(UmlsUser.class)))
        .thenReturn(mockQdmValueSets);
    MvcResult result =
        mockMvc
            .perform(
                MockMvcRequestBuilders.put("/terminology/value-sets/expansion/qdm")
                    .with(user(TEST_USR))
                    .with(csrf())
                    .content(valueSetsSearchCriteria)
                    .contentType(MediaType.APPLICATION_JSON_VALUE))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(result.getResponse().getStatus(), is(equalTo(200)));
    String content = result.getResponse().getContentAsString();
    verify(fhirTerminologyService, times(1))
        .getValueSetsExpansionsForQdm(any(ValueSetsSearchCriteria.class), any(UmlsUser.class));
    String valueSetExpansion =
        """
    		[{"oid":"test-value-set-id-1234","display_name":"test-value-set-display-name","version":"20240101","concepts":[{"code":"test-code-052","code_system_oid":null,"code_system_name":null,"code_system_version":null,"display_name":null}]}]
    		""";
    assertEquals(valueSetExpansion.trim(), content, JSONCompareMode.STRICT);
  }

  @Test
  void testUnAuthorizedUmlsUserWhileGetValueSetsExpansionsMvc() throws Exception {
    String valueSetsSearchCriteria =
        "{\n"
            + "    \"profile\": \"\",\n"
            + "    \"manifestExpansion\": {\n"
            + "        \"fullUrl\": \"https://cts.nlm.nih.gov/fhir/Library/ecqm-update-2022-05-05\",\n"
            + "        \"id\": \"ecqm-update-2022-05-05\"\n"
            + "    },\n"
            + "    \"valueSetParams\": [\n"
            + "        {\n"
            + "            \"oid\": \"2.16.840.1.113883.3.464.1003.113.11.1090\",\n"
            + "            \"release\": \"\",\n"
            + "            \"version\": \"\",\n"
            + "            \"includeDraft\": false\n"
            + "        }\n"
            + "    ]\n"
            + "}";
    Principal principal = mock(Principal.class);
    when(principal.getName()).thenReturn(TEST_USER);
    doThrow(new VsacUnauthorizedException("Please login to UMLS before proceeding"))
        .when(vsacService)
        .verifyUmlsAccess(anyString());
    MvcResult result =
        mockMvc
            .perform(
                MockMvcRequestBuilders.put("/terminology/value-sets/expansion/qdm")
                    .with(user(TEST_USR))
                    .with(csrf())
                    .content(valueSetsSearchCriteria)
                    .contentType(MediaType.APPLICATION_JSON_VALUE))
            .andExpect(status().isUnauthorized())
            .andReturn();
    assertThat(result.getResponse().getStatus(), is(equalTo(401)));
  }

  @ParameterizedTest
  @ValueSource(strings = {"/terminology/value-sets/fhir"})
  void testGetFhirValueSetsPassesIncludeExpansionFlagMvc(String path) throws Exception {
    when(vsacService.verifyUmlsAccess(anyString())).thenReturn(umlsUser);
    when(fhirTerminologyService.getValueSets(
            any(ValueSetsSearchCriteria.class), any(UmlsUser.class)))
        .thenReturn(List.of());
    MvcResult result =
        mockMvc
            .perform(
                MockMvcRequestBuilders.put(path)
                    .with(user(TEST_USR))
                    .with(csrf())
                    .content(
                        "{\"includeExpansion\": false, \"valueSetParams\": [{\"oid\": \"1.2.3\","
                            + " \"version\": \"2020\","
                            + " \"url\": \"http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3\"}]}")
                    .contentType(MediaType.APPLICATION_JSON_VALUE))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(result.getResponse().getContentAsString(), is(equalTo("[]")));
    ArgumentCaptor<ValueSetsSearchCriteria> criteriaCaptor =
        ArgumentCaptor.forClass(ValueSetsSearchCriteria.class);
    verify(fhirTerminologyService, times(1))
        .getValueSets(criteriaCaptor.capture(), any(UmlsUser.class));
    assertThat(criteriaCaptor.getValue().getIncludeExpansion(), is(false));
    assertThat(criteriaCaptor.getValue().getValueSetParams().get(0).getOid(), is("1.2.3"));
    assertThat(
        criteriaCaptor.getValue().getValueSetParams().get(0).getUrl(),
        is("http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3"));
  }

  @Test
  void testGetFhirValueSetsLeavesIncludeExpansionUnsetWhenNotProvidedMvc() throws Exception {
    when(vsacService.verifyUmlsAccess(anyString())).thenReturn(umlsUser);
    when(fhirTerminologyService.getValueSets(
            any(ValueSetsSearchCriteria.class), any(UmlsUser.class)))
        .thenReturn(List.of());
    mockMvc
        .perform(
            MockMvcRequestBuilders.put("/terminology/value-sets/fhir")
                .with(user(TEST_USR))
                .with(csrf())
                .content("{\"valueSetParams\": [{\"oid\": \"1.2.3\"}]}")
                .contentType(MediaType.APPLICATION_JSON_VALUE))
        .andExpect(status().isOk());
    ArgumentCaptor<ValueSetsSearchCriteria> criteriaCaptor =
        ArgumentCaptor.forClass(ValueSetsSearchCriteria.class);
    verify(fhirTerminologyService, times(1))
        .getValueSets(criteriaCaptor.capture(), any(UmlsUser.class));
    assertThat(criteriaCaptor.getValue().getIncludeExpansion(), is(nullValue()));
  }

  @Test
  public void testGetCodeSuccessfully() throws Exception {
    String codeName = "1963-8";
    String codeSystem = "LOINC";
    String version = "2.40";
    Code code =
        Code.builder()
            .name(codeName)
            .codeSystem(codeSystem)
            .fhirVersion(version)
            .svsVersion(version)
            .display("Bicarbonate [Moles/volume] in Serum")
            .codeSystemOid("2.16.840.1.113883.6.1")
            .build();
    Principal principal = mock(Principal.class);
    when(principal.getName()).thenReturn(TEST_USER);
    when(vsacService.verifyUmlsAccess(anyString())).thenReturn(umlsUser);
    when(fhirTerminologyService.retrieveCode(anyString(), anyString(), anyString(), anyString()))
        .thenReturn(code);
    MvcResult result =
        mockMvc
            .perform(
                MockMvcRequestBuilders.get("/terminology/code")
                    .with(csrf())
                    .with(user(TEST_USR))
                    .param("code", codeName)
                    .param("codeSystem", codeSystem)
                    .param("version", version)
                    .header("Authorization", TEST_TOKEN))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(result.getResponse().getStatus(), is(equalTo(200)));
    assertThat(result.getResponse().getContentAsString(), containsString(code.getName()));
    assertThat(result.getResponse().getContentAsString(), containsString(code.getDisplay()));
  }

  @Test
  void testGetCodeSystemsLastUpdatedAvailableToNonAdminUsers() throws Exception {
    when(codeSystemJobExecutionService.getLastCompletedJob())
        .thenReturn(
            Optional.of(
                new CodeSystemJobStatus(Status.COMPLETED, Instant.parse("2026-11-09T15:04:05Z"))));

    MvcResult result =
        mockMvc
            .perform(
                MockMvcRequestBuilders.get("/terminology/code-system-job/last-updated")
                    .with(user(TEST_USR)))
            .andExpect(status().isOk())
            .andReturn();

    String content = result.getResponse().getContentAsString();
    assertThat(content, containsString("\"status\":\"COMPLETED\""));
    assertThat(content, containsString("\"completedAt\":\"2026-11-09T15:04:05Z\""));
  }

  @Test
  void testGetCodeSystemsLastUpdatedReturnsNoContentWhenNoJobHasCompleted() throws Exception {
    when(codeSystemJobExecutionService.getLastCompletedJob()).thenReturn(Optional.empty());

    mockMvc
        .perform(
            MockMvcRequestBuilders.get("/terminology/code-system-job/last-updated")
                .with(user(TEST_USR)))
        .andExpect(status().isNoContent());
  }
}
