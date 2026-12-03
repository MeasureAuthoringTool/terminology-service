package gov.cms.madie.terminology.repositories;

import gov.cms.madie.terminology.models.MadieValueSet;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ValueSetExpansionRepository extends MongoRepository<MadieValueSet, String> {
  MadieValueSet findByUrlAndVersionIsNull(String url);

  List<MadieValueSet> findByUrlStartingWith(String urlPrefix);

  Page<MadieValueSet> findByUrlContainingIgnoreCase(String searchTerm, Pageable pageable);

  Optional<MadieValueSet> findByUrlAndVersion(String url, String version);

  default Optional<MadieValueSet> findByUrlAndVersionOrNull(String url, String version) {
    if (StringUtils.isEmpty(version)) {
      return findFirstByUrlAndUnavailableFalse(
          url, Sort.by(Sort.Order.by("version").with(Sort.Direction.DESC).nullsFirst()));
    }
    return findByUrlAndVersion(url, version);
  }

  @Query(
      "{ 'url': ?0, '$or': [ { 'unavailable': false }, { 'unavailable': { '$exists': false } } ] }")
  List<MadieValueSet> findByUrlAndUnavailableFalseOrMissing(String url, Sort sort);

  default Optional<MadieValueSet> findFirstByUrlAndUnavailableFalse(String url, Sort sort) {
    return findByUrlAndUnavailableFalseOrMissing(url, sort).stream().findFirst();
  }
}
