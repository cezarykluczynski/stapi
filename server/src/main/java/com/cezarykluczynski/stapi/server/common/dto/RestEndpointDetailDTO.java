package com.cezarykluczynski.stapi.server.common.dto;

import com.cezarykluczynski.stapi.model.common.annotation.enums.TrackedEntityType;

public class RestEndpointDetailDTO {

	private String name;

	private TrackedEntityType type;

	private String apiEndpointSuffix;

	private String symbol;

	private String singularName;

	private String pluralName;

	private String version;

	private String fullVersion;

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public TrackedEntityType getType() {
		return type;
	}

	public void setType(TrackedEntityType type) {
		this.type = type;
	}

	public String getApiEndpointSuffix() {
		return apiEndpointSuffix;
	}

	public void setApiEndpointSuffix(String apiEndpointSuffix) {
		this.apiEndpointSuffix = apiEndpointSuffix;
	}

	public String getSymbol() {
		return symbol;
	}

	public void setSymbol(String symbol) {
		this.symbol = symbol;
	}

	public String getSingularName() {
		return singularName;
	}

	public void setSingularName(String singularName) {
		this.singularName = singularName;
	}

	public String getPluralName() {
		return pluralName;
	}

	public void setPluralName(String pluralName) {
		this.pluralName = pluralName;
	}

	public String getVersion() {
		return version;
	}

	public void setVersion(String version) {
		this.version = version;
	}

	public String getFullVersion() {
		return fullVersion;
	}

	public void setFullVersion(String fullVersion) {
		this.fullVersion = fullVersion;
	}
}
