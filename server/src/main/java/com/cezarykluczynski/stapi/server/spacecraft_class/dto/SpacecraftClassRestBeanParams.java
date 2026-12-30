package com.cezarykluczynski.stapi.server.spacecraft_class.dto;

import com.cezarykluczynski.stapi.server.common.dto.PageSortBeanParams;
import jakarta.ws.rs.FormParam;

public class SpacecraftClassRestBeanParams extends PageSortBeanParams {

	private String uid;

	@FormParam("name")
	private String name;

	@FormParam("warpCapable")
	private Boolean warpCapable;

	// name used in the API documentation and by the clients
	@FormParam("warpCapableSpecies")
	private Boolean warpCapableSpecies;

	@FormParam("alternateReality")
	private Boolean alternateReality;

	public String getUid() {
		return uid;
	}

	public void setUid(String uid) {
		this.uid = uid;
	}

	public String getName() {
		return name;
	}

	public Boolean getWarpCapable() {
		return warpCapable == null ? warpCapableSpecies : warpCapable;
	}

	public Boolean getAlternateReality() {
		return alternateReality;
	}

	public static SpacecraftClassRestBeanParams fromPageSortBeanParams(PageSortBeanParams pageSortBeanParams) {
		if (pageSortBeanParams == null) {
			return null;
		}

		SpacecraftClassRestBeanParams spacecraftClassRestBeanParams = new SpacecraftClassRestBeanParams();
		spacecraftClassRestBeanParams.setPageNumber(pageSortBeanParams.getPageNumber());
		spacecraftClassRestBeanParams.setPageSize(pageSortBeanParams.getPageSize());
		spacecraftClassRestBeanParams.setSort(pageSortBeanParams.getSort());
		return spacecraftClassRestBeanParams;
	}

}
