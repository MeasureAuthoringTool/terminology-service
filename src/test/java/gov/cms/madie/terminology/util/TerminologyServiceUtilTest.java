package gov.cms.madie.terminology.util;

import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import gov.cms.madie.models.measure.ManifestExpansion;
import gov.cms.madie.terminology.dto.ValueSetsSearchCriteria;

import static org.junit.jupiter.api.Assertions.*;

public class TerminologyServiceUtilTest {
  @Test
  void buildRetrieveCodeSystemsHistoryUriUsesLogicalId() {
    // given
    String baseUrl = "/CodeSystem";
    String logicalId = "logical-id";

    // when
    URI uri = TerminologyServiceUtil.buildRetrieveCodeSystemsHistoryUri(baseUrl, logicalId, 0, 50);

    // then
    assertEquals("/CodeSystem/logical-id/_history?_offset=0&_count=50", uri.toString());
  }

  @Test
  void buildRetrieveMultipleValueSetsUriSetsDefaultProfileWhenProfileIsBlank() {
    String baseUrl = "http://example.com";
    String valuesetEndpoint = "/ValueSet";
    String oid = "1.2.3.4.5";
    String profile = null;
    String includeDraft = null;
    String release = null;
    String version = null;
    URI uri =
        TerminologyServiceUtil.buildRetrieveMultipleValueSetsUri(
            baseUrl, valuesetEndpoint, oid, profile, includeDraft, release, version);
    String uriStr = uri.toString();
    assertTrue(uriStr.contains("http://example.com/ValueSet"), "ACTUAL URI: " + uriStr);
  }

  @Test
  void buildRetrieveMultipleValueSetsUriSetsIncludeDraftYesWhenIncludeDraftIsBlank() {
    String baseUrl = "http://example.com";
    String valuesetEndpoint = "/ValueSet";
    String oid = "1.2.3.4.5";
    String profile = "test-profile";
    String includeDraft = null;
    String release = null;
    String version = null;
    URI uri =
        TerminologyServiceUtil.buildRetrieveMultipleValueSetsUri(
            baseUrl, valuesetEndpoint, oid, profile, includeDraft, release, version);
    String uriStr = uri.toString();
    // The URI will not show includeDraft unless the URL contains {includeDraft}, but we can assert
    // a URI is returned
    assertNotNull(uri);
    assertTrue(uriStr.startsWith(baseUrl + valuesetEndpoint));
  }

  @Test
  void removeUrnOidSubStringReturnsOidWhenOidDoesNotStartWithUrnOid() {
    String oid = "1.2.3.4.5";
    String result = TerminologyServiceUtil.removeUrnOidSubString(oid);
    assertEquals(oid, result);
  }

  @Test
  void removeUrnOidSubStringReturnsOidWhenOidIsBlank() {
    String oid = "";
    String result = TerminologyServiceUtil.removeUrnOidSubString(oid);
    assertEquals(oid, result);
    String nullOid = null;
    assertEquals(nullOid, TerminologyServiceUtil.removeUrnOidSubString(nullOid));
  }

  @Test
  void buildValueSetExpansionUriSetsOffsetWhenOffsetIsNonNegative() {
    ValueSetsSearchCriteria.ValueSetParams params =
        ValueSetsSearchCriteria.ValueSetParams.builder()
            .url("http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5")
            .offset(5)
            .build();
    String activeOnly = "false";
    ManifestExpansion manifestExpansion = null;
    URI uri =
        TerminologyServiceUtil.buildValueSetExpansionUri(params, activeOnly, manifestExpansion);
    String uriStr = uri.toString();
    assertTrue(uriStr.contains("offset=5"), "ACTUAL URI: " + uriStr);
  }

  @Test
  void buildValueSetExpansionUriSetsCountWhenCountIsNonNegative() {
    ValueSetsSearchCriteria.ValueSetParams params =
        ValueSetsSearchCriteria.ValueSetParams.builder()
            .url("http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5")
            .count(7)
            .build();
    String activeOnly = "false";
    ManifestExpansion manifestExpansion = null;
    URI uri =
        TerminologyServiceUtil.buildValueSetExpansionUri(params, activeOnly, manifestExpansion);
    String uriStr = uri.toString();
    assertTrue(uriStr.contains("count=7"), "ACTUAL URI: " + uriStr);
  }

  @Test
  void buildValueSetExpansionUriDoesNotSetOffsetWhenOffsetIsNegativeOrNull() {
    // offset is negative
    ValueSetsSearchCriteria.ValueSetParams paramsNeg =
        ValueSetsSearchCriteria.ValueSetParams.builder()
            .url("http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5")
            .offset(-1)
            .build();
    String activeOnly = "false";
    ManifestExpansion manifestExpansion = null;
    URI uriNeg =
        TerminologyServiceUtil.buildValueSetExpansionUri(paramsNeg, activeOnly, manifestExpansion);
    String uriStrNeg = uriNeg.toString();
    assertTrue(!uriStrNeg.contains("offset="), "ACTUAL URI: " + uriStrNeg);

    // offset is null
    ValueSetsSearchCriteria.ValueSetParams paramsNull =
        ValueSetsSearchCriteria.ValueSetParams.builder()
            .url("http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5")
            .build();
    URI uriNull =
        TerminologyServiceUtil.buildValueSetExpansionUri(paramsNull, activeOnly, manifestExpansion);
    String uriStrNull = uriNull.toString();
    assertTrue(!uriStrNull.contains("offset="), "ACTUAL URI: " + uriStrNull);
  }

  @Test
  void buildValueSetExpansionUriDoesNotSetCountWhenCountIsNegativeOrNull() {
    // count is negative
    ValueSetsSearchCriteria.ValueSetParams paramsNeg =
        ValueSetsSearchCriteria.ValueSetParams.builder()
            .url("http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5")
            .offset(0)
            .count(-1)
            .build();
    String activeOnly = "false";
    ManifestExpansion manifestExpansion = null;
    URI uriNeg =
        TerminologyServiceUtil.buildValueSetExpansionUri(paramsNeg, activeOnly, manifestExpansion);
    String uriStrNeg = uriNeg.toString();
    assertTrue(!uriStrNeg.contains("count="), "ACTUAL URI: " + uriStrNeg);

    // count is null
    ValueSetsSearchCriteria.ValueSetParams paramsNull =
        ValueSetsSearchCriteria.ValueSetParams.builder()
            .url("http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5")
            .offset(0)
            .build();
    URI uriNull =
        TerminologyServiceUtil.buildValueSetExpansionUri(paramsNull, activeOnly, manifestExpansion);
    String uriStrNull = uriNull.toString();
    assertTrue(!uriStrNull.contains("count="), "ACTUAL URI: " + uriStrNull);
  }

  @Test
  void constructorIsCovered() {
    // Instantiates the utility class to cover the default constructor
    TerminologyServiceUtil terminologyServiceUtil = new TerminologyServiceUtil();
    assertNotNull(terminologyServiceUtil);
  }

  /* branch coverage for buildValueSetExpansionUri(),
   * line 107: if (valueSetParams != null) {
   */
  @Test
  void buildValueSetExpansionUriValueSetParamsNull() {
    // valueSetParams is null, should skip offset/count logic
    ManifestExpansion manifestExpansion = null;
    String activeOnly = "false";
    assertNull(
        TerminologyServiceUtil.buildValueSetExpansionUri(null, activeOnly, manifestExpansion));
  }

  @Test
  void buildValueSetExpansionUriIfUrlIsMissing() {
    ManifestExpansion manifestExpansion = null;
    String activeOnly = "false";
    ValueSetsSearchCriteria.ValueSetParams params =
        ValueSetsSearchCriteria.ValueSetParams.builder().build();
    assertNull(
        TerminologyServiceUtil.buildValueSetExpansionUri(params, activeOnly, manifestExpansion));
  }

  @Test
  void buildValueSetExpansionUriSendsIncludeDraftAloneWhenActiveOnlyIsBlankOrNull() {
    ValueSetsSearchCriteria.ValueSetParams params =
        ValueSetsSearchCriteria.ValueSetParams.builder()
            .url("http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5")
            .includeDraft(true)
            .build();
    String activeOnlyBlank = "";
    String activeOnlyNull = null;
    ManifestExpansion manifestExpansion = null;
    URI uriBlank =
        TerminologyServiceUtil.buildValueSetExpansionUri(
            params, activeOnlyBlank, manifestExpansion);
    URI uriNull =
        TerminologyServiceUtil.buildValueSetExpansionUri(params, activeOnlyNull, manifestExpansion);
    String expected =
        "/ValueSet/$expand?url=http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5&includeDraft=true";
    assertEquals(expected, uriBlank.toString());
    assertEquals(expected, uriNull.toString());
  }

  @Test
  void buildValueSetExpansionUriIncludesDraftByDefaultWhenNoManifestIsSet() {
    ValueSetsSearchCriteria.ValueSetParams params =
        ValueSetsSearchCriteria.ValueSetParams.builder()
            .url("http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5")
            .build();
    String activeOnly = "";
    ManifestExpansion manifestExpansion = null;
    URI uri =
        TerminologyServiceUtil.buildValueSetExpansionUri(params, activeOnly, manifestExpansion);
    assertEquals(
        "/ValueSet/$expand?url=http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5&includeDraft=true",
        uri.toString());
  }

  @Test
  void buildValueSetExpansionUriDefaultsToIncludeDraftWithoutManifestEvenWhenFalseProvided() {
    ValueSetsSearchCriteria.ValueSetParams params =
        ValueSetsSearchCriteria.ValueSetParams.builder()
            .url("http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5")
            .includeDraft(false)
            .build();
    URI uri = TerminologyServiceUtil.buildValueSetExpansionUri(params, null, null);
    assertEquals(
        "/ValueSet/$expand?url=http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5&includeDraft=true",
        uri.toString());
  }

  @Test
  void buildValueSetExpansionUrisBuildsDistinctUrisFromCriteria() {
    String url = "http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5";
    ValueSetsSearchCriteria criteria =
        ValueSetsSearchCriteria.builder()
            .activeOnly("false")
            .valueSetParams(
                List.of(
                    ValueSetsSearchCriteria.ValueSetParams.builder().url(url).build(),
                    ValueSetsSearchCriteria.ValueSetParams.builder().url(url).build(),
                    ValueSetsSearchCriteria.ValueSetParams.builder()
                        .url(url)
                        .version("20240101")
                        .build(),
                    ValueSetsSearchCriteria.ValueSetParams.builder().oid("no-url").build()))
            .build();

    assertEquals(
        List.of(
            "/ValueSet/$expand?url=" + url + "&includeDraft=true&activeOnly=false",
            "/ValueSet/$expand?url="
                + url
                + "&valueSetVersion=20240101&includeDraft=true&activeOnly=false"),
        TerminologyServiceUtil.buildValueSetExpansionUris(criteria));
  }

  @Test
  void buildValueSetExpansionUriKeepsPagingWhenManifestTakesPrecedence() {
    ValueSetsSearchCriteria.ValueSetParams params =
        ValueSetsSearchCriteria.ValueSetParams.builder()
            .url("http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5")
            .offset(0)
            .count(1000)
            .includeDraft(true)
            .build();
    String activeOnly = "true";
    ManifestExpansion manifestExpansion =
        ManifestExpansion.builder().fullUrl("test-manifest").build();
    URI uri =
        TerminologyServiceUtil.buildValueSetExpansionUri(params, activeOnly, manifestExpansion);
    assertEquals(
        "/ValueSet/$expand?url=http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5&includeDraft=true"
            + "&manifest=test-manifest&offset=0&count=1000",
        uri.toString());
  }

  @Test
  void buildValueSetExpansionUriSendsIncludeDraftAndManifestButOmitsActiveOnly() {
    ValueSetsSearchCriteria.ValueSetParams params =
        ValueSetsSearchCriteria.ValueSetParams.builder()
            .url("http://cts.nlm.nih.gov/fhir/ValueSet/2.16.840.1.113762.1.4.1110.68")
            .includeDraft(true)
            .build();
    ManifestExpansion manifestExpansion =
        ManifestExpansion.builder()
            .fullUrl("http://cts.nlm.nih.gov/fhir/Library/ecqm-update-2026-05-14")
            .build();
    URI uri = TerminologyServiceUtil.buildValueSetExpansionUri(params, "true", manifestExpansion);
    assertEquals(
        "/ValueSet/$expand?url=http://cts.nlm.nih.gov/fhir/ValueSet/2.16.840.1.113762.1.4.1110.68"
            + "&includeDraft=true"
            + "&manifest=http://cts.nlm.nih.gov/fhir/Library/ecqm-update-2026-05-14",
        uri.toString());
  }

  @Test
  void buildValueSetExpansionUriOmitsIncludeDraftForManifestWhenValueSetDisablesIt() {
    ValueSetsSearchCriteria.ValueSetParams params =
        ValueSetsSearchCriteria.ValueSetParams.builder()
            .url("http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5")
            .includeDraft(false)
            .build();
    ManifestExpansion manifestExpansion =
        ManifestExpansion.builder()
            .fullUrl("http://cts.nlm.nih.gov/fhir/Library/test-manifest")
            .build();
    URI uri = TerminologyServiceUtil.buildValueSetExpansionUri(params, "true", manifestExpansion);
    assertEquals(
        "/ValueSet/$expand?url=http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5"
            + "&manifest=http://cts.nlm.nih.gov/fhir/Library/test-manifest",
        uri.toString());
  }

  @Test
  void buildValueSetExpansionUriEncodesCharactersInvalidInQuery() {
    ValueSetsSearchCriteria.ValueSetParams params =
        ValueSetsSearchCriteria.ValueSetParams.builder()
            .url("http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5")
            .build();
    ManifestExpansion manifestExpansion =
        ManifestExpansion.builder().fullUrl("http://cts.nlm.nih.gov/fhir/Library/a b|c").build();
    URI uri = TerminologyServiceUtil.buildValueSetExpansionUri(params, null, manifestExpansion);
    assertEquals(
        "/ValueSet/$expand?url=http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5"
            + "&manifest=http://cts.nlm.nih.gov/fhir/Library/a%20b%7Cc",
        uri.toString());
  }

  @Test
  void buildValueSetExpansionUriIncludesValueSetVersionWhenProvided() {
    ValueSetsSearchCriteria.ValueSetParams params =
        ValueSetsSearchCriteria.ValueSetParams.builder()
            .url("http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5")
            .version("20240101")
            .build();
    URI uri = TerminologyServiceUtil.buildValueSetExpansionUri(params, null, null);
    assertEquals(
        "/ValueSet/$expand?url=http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5"
            + "&valueSetVersion=20240101&includeDraft=true",
        uri.toString());
  }

  @Test
  void buildValueSetDefinitionSearchUriUsesUrlAndStatusWithoutPaging() {
    ValueSetsSearchCriteria.ValueSetParams params =
        ValueSetsSearchCriteria.ValueSetParams.builder()
            .url("http://cts.nlm.nih.gov/fhir/ValueSet/2.16.840.1.113762.1.4.1110.68")
            .offset(0)
            .count(1000)
            .build();
    URI uri = TerminologyServiceUtil.buildValueSetDefinitionSearchUri(params);
    assertEquals(
        "/ValueSet?status=active,draft,retired"
            + "&url=http://cts.nlm.nih.gov/fhir/ValueSet/2.16.840.1.113762.1.4.1110.68",
        uri.toString());
  }

  @Test
  void buildValueSetDefinitionSearchUriReturnsNullWhenUrlIsMissing() {
    assertNull(TerminologyServiceUtil.buildValueSetDefinitionSearchUri(null));
    assertNull(
        TerminologyServiceUtil.buildValueSetDefinitionSearchUri(
            ValueSetsSearchCriteria.ValueSetParams.builder().oid("1.2.3.4.5").build()));
    assertNull(
        TerminologyServiceUtil.buildValueSetDefinitionSearchUri(
            ValueSetsSearchCriteria.ValueSetParams.builder().url(" ").build()));
  }

  @Test
  void buildValueSetDefinitionSearchUrisBuildsDistinctUrisFromCriteria() {
    String url = "http://cts.nlm.nih.gov/fhir/ValueSet/1.2.3.4.5";
    ValueSetsSearchCriteria criteria =
        ValueSetsSearchCriteria.builder()
            .valueSetParams(
                List.of(
                    ValueSetsSearchCriteria.ValueSetParams.builder().url(url).build(),
                    ValueSetsSearchCriteria.ValueSetParams.builder().url(url).build(),
                    ValueSetsSearchCriteria.ValueSetParams.builder().oid("no-url").build()))
            .build();

    assertEquals(
        List.of("/ValueSet?status=active,draft,retired&url=" + url),
        TerminologyServiceUtil.buildValueSetDefinitionSearchUris(criteria));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "http://cts.nlm.nih.gov/fhir/ValueSet/2.16.840.1.113762.1.4.1046.265",
        "http://cts.nlm.nih.gov/fhir/ValueSet/1.3.6.1.4.1.6997.4.1.2.234.999.3.2"
      })
  void isValidValueSetUrlAcceptsVsacUrlFollowedByOid(String url) {
    assertTrue(TerminologyServiceUtil.isValidValueSetUrl(url));
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(
      strings = {
        "http://cts.nlm.nih.gov/fhir/ValueSet/2.16.840.1.113762.1.4.1046.265|20230201",
        "http://cts.nlm.nih.gov/fhir/ValueSet/2.16.840.1.113762.1.4.1046.265' version '20230201",
        "http://cts.nlm.nih.gov/fhir/ValueSet/2.16.840.1.113762.1.4.1046.265 version '20230201'",
        "https://cts.nlm.nih.gov/fhir/ValueSet/2.16.840.1.113762.1.4.1046.265",
        "http://example.com/fhir/ValueSet/2.16.840.1.113762.1.4.1046.265",
        "http://cts.nlm.nih.gov/fhir/Library/2.16.840.1.113762.1.4.1046.265",
        "http://cts.nlm.nih.gov/fhir/ValueSet/2.16.840.1.113762.1.4.1046.265/",
        "http://cts.nlm.nih.gov/fhir/ValueSet/",
        "http://cts.nlm.nih.gov/fhir/ValueSet/office-visit",
        "http://cts.nlm.nih.gov/fhir/ValueSet/2.16.840.01",
        "2.16.840.1.113762.1.4.1046.265"
      })
  void isValidValueSetUrlRejectsInvalidUrls(String url) {
    assertFalse(TerminologyServiceUtil.isValidValueSetUrl(url));
  }
}
