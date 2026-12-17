package gov.cms.madie.terminology.repositories;

import gov.cms.madie.terminology.models.MadieValueSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ValueSetExpansionRepositoryTest {
  private static final String VS_URL = "http://example.org/ValueSet/test";
  private static final String VS_VERSION = "1.0.0";

  @Mock private ValueSetExpansionRepository repository;

  @Test
  void testFindByUrlAndVersionOrNullWhenVersionIsPresent() {
    MadieValueSet valueSet = MadieValueSet.builder().url(VS_URL).version(VS_VERSION).build();
    Optional<MadieValueSet> expected = Optional.of(valueSet);
    doCallRealMethod().when(repository).findByUrlAndVersionOrNull(VS_URL, VS_VERSION);
    when(repository.findByUrlAndVersion(VS_URL, VS_VERSION)).thenReturn(expected);

    Optional<MadieValueSet> result = repository.findByUrlAndVersionOrNull(VS_URL, VS_VERSION);

    assertSame(expected, result);
    verify(repository).findByUrlAndVersion(VS_URL, VS_VERSION);
    verify(repository, never()).findAllByUrl(eq(VS_URL), any(Sort.class));
  }

  @Test
  void testFindByUrlAndVersionOrNullWhenVersionIsNull() {
    MadieValueSet valueSet = MadieValueSet.builder().url(VS_URL).build();
    doCallRealMethod().when(repository).findByUrlAndVersionOrNull(VS_URL, null);
    when(repository.findAllByUrl(eq(VS_URL), any(Sort.class))).thenReturn(List.of(valueSet));

    Optional<MadieValueSet> result = repository.findByUrlAndVersionOrNull(VS_URL, null);

    assertEquals(Optional.of(valueSet), result);
    verify(repository).findAllByUrl(eq(VS_URL), any(Sort.class));
    verify(repository, never()).findByUrlAndVersion(eq(VS_URL), any());

    ArgumentCaptor<Sort> sortCaptor = ArgumentCaptor.forClass(Sort.class);
    verify(repository).findAllByUrl(eq(VS_URL), sortCaptor.capture());
    Sort.Order versionOrder = sortCaptor.getValue().getOrderFor("version");
    assertThat(versionOrder.getDirection(), is(Sort.Direction.DESC));
    assertThat(versionOrder.getNullHandling(), is(Sort.NullHandling.NULLS_FIRST));
  }

  @Test
  void testFindByUrlAndVersionOrNullWhenVersionIsEmpty() {
    MadieValueSet valueSet = MadieValueSet.builder().url(VS_URL).build();
    doCallRealMethod().when(repository).findByUrlAndVersionOrNull(VS_URL, "");
    when(repository.findAllByUrl(eq(VS_URL), any(Sort.class))).thenReturn(List.of(valueSet));

    Optional<MadieValueSet> result = repository.findByUrlAndVersionOrNull(VS_URL, "");

    assertEquals(Optional.of(valueSet), result);
    verify(repository).findAllByUrl(eq(VS_URL), any(Sort.class));
    verify(repository, never()).findByUrlAndVersion(eq(VS_URL), any());
  }

  @Test
  void testFindByUrlAndVersionOrNullReturnsEmptyWhenNoMatchesExist() {
    doCallRealMethod().when(repository).findByUrlAndVersionOrNull(VS_URL, null);
    when(repository.findAllByUrl(eq(VS_URL), any(Sort.class))).thenReturn(Collections.emptyList());

    Optional<MadieValueSet> result = repository.findByUrlAndVersionOrNull(VS_URL, null);

    assertEquals(Optional.empty(), result);
  }

  @Test
  void testFindByUrlAndVersionOrNullPrefersAvailableValueSet() {
    MadieValueSet unavailable =
        MadieValueSet.builder().url(VS_URL).version("1.0.0").unavailable(true).build();
    MadieValueSet available =
        MadieValueSet.builder().url(VS_URL).version("2.0.0").unavailable(false).build();
    doCallRealMethod().when(repository).findByUrlAndVersionOrNull(VS_URL, null);
    when(repository.findAllByUrl(eq(VS_URL), any(Sort.class)))
        .thenReturn(List.of(unavailable, available));

    Optional<MadieValueSet> result = repository.findByUrlAndVersionOrNull(VS_URL, null);

    assertEquals(Optional.of(available), result);
  }

  @Test
  void testFindByUrlAndVersionOrNullFallsBackToFirstWhenAllUnavailable() {
    MadieValueSet first =
        MadieValueSet.builder().url(VS_URL).version("2.0.0").unavailable(true).build();
    MadieValueSet second =
        MadieValueSet.builder().url(VS_URL).version("1.0.0").unavailable(true).build();
    doCallRealMethod().when(repository).findByUrlAndVersionOrNull(VS_URL, null);
    when(repository.findAllByUrl(eq(VS_URL), any(Sort.class))).thenReturn(List.of(first, second));

    Optional<MadieValueSet> result = repository.findByUrlAndVersionOrNull(VS_URL, null);

    assertEquals(Optional.of(first), result);
  }
}
