package gov.cms.madie.terminology.repositories;

import gov.cms.madie.terminology.models.MadieValueSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.util.Optional;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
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
    verify(repository, times(1)).findByUrlAndVersion(VS_URL, VS_VERSION);
    verify(repository, never()).findFirstByUrlAndUnavailableFalse(eq(VS_URL), any(Sort.class));
  }

  @Test
  void testFindByUrlAndVersionOrNullWhenVersionIsNull() {
    MadieValueSet valueSet = MadieValueSet.builder().url(VS_URL).build();
    Optional<MadieValueSet> expected = Optional.of(valueSet);
    doCallRealMethod().when(repository).findByUrlAndVersionOrNull(VS_URL, null);
    when(repository.findFirstByUrlAndUnavailableFalse(eq(VS_URL), any(Sort.class)))
        .thenReturn(expected);

    Optional<MadieValueSet> result = repository.findByUrlAndVersionOrNull(VS_URL, null);

    assertSame(expected, result);
    verify(repository, times(1)).findFirstByUrlAndUnavailableFalse(eq(VS_URL), any(Sort.class));
    verify(repository, never()).findByUrlAndVersion(VS_URL, null);

    ArgumentCaptor<Sort> sortCaptor = ArgumentCaptor.forClass(Sort.class);
    verify(repository).findFirstByUrlAndUnavailableFalse(eq(VS_URL), sortCaptor.capture());
    Sort.Order versionOrder = sortCaptor.getValue().getOrderFor("version");
    assertThat(versionOrder.getDirection(), is(Sort.Direction.DESC));
    assertThat(versionOrder.getNullHandling(), is(Sort.NullHandling.NULLS_FIRST));
  }

  @Test
  void testFindByUrlAndVersionOrNullWhenVersionIsEmpty() {
    MadieValueSet valueSet = MadieValueSet.builder().url(VS_URL).build();
    Optional<MadieValueSet> expected = Optional.of(valueSet);
    doCallRealMethod().when(repository).findByUrlAndVersionOrNull(VS_URL, "");
    when(repository.findFirstByUrlAndUnavailableFalse(eq(VS_URL), any(Sort.class)))
        .thenReturn(expected);

    Optional<MadieValueSet> result = repository.findByUrlAndVersionOrNull(VS_URL, "");

    assertSame(expected, result);
    verify(repository, times(1)).findFirstByUrlAndUnavailableFalse(eq(VS_URL), any(Sort.class));
    verify(repository, never()).findByUrlAndVersion(VS_URL, "");
  }
}
