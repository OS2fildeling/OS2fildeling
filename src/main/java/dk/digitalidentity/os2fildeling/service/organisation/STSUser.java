package dk.digitalidentity.os2fildeling.service.organisation;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@JsonFormat(with = JsonFormat.Feature.ACCEPT_CASE_INSENSITIVE_PROPERTIES)
@JsonIgnoreProperties(ignoreUnknown = true)
public class STSUser {
	private String uuid;
	private String name;
	private String userId;
	private String email;
	private String telephone;
	private List<STSPosition> positions;
}
