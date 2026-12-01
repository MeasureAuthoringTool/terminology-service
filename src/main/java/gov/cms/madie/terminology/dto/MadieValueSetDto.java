package gov.cms.madie.terminology.dto;

import gov.cms.madie.terminology.models.ValueSetError;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;

@Data
@Builder(toBuilder = true)
@AllArgsConstructor
@RequiredArgsConstructor
public class MadieValueSetDto {
  private String url;
  private String version;
  private String valueSetExpansion;
  private ValueSetError errorCode;
}
