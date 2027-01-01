package com.cezarykluczynski.stapi.server.common.validator;

import com.cezarykluczynski.stapi.server.common.validator.exceptions.MissingUIDException;
import com.cezarykluczynski.stapi.server.common.validator.exceptions.UidNotFoundException;
import com.google.common.collect.Iterables;
import org.apache.commons.lang3.StringUtils;

import java.util.List;

public class StaticValidator {

	public static void requireUid(String uid) {
		if (StringUtils.isBlank(uid)) {
			throw new MissingUIDException();
		}
	}

	public static <T> T requireFound(List<T> entities) {
		T entity = Iterables.getOnlyElement(entities, null);
		if (entity == null) {
			throw new UidNotFoundException();
		}
		return entity;
	}

}
