package com.cezarykluczynski.stapi.etl.template.actor.processor;

import com.cezarykluczynski.stapi.etl.mediawiki.api.WikitextApi;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Template;
import com.cezarykluczynski.stapi.etl.template.actor.dto.ActorTemplate;
import com.cezarykluczynski.stapi.etl.template.actor.dto.ActorTemplateParameter;
import com.cezarykluczynski.stapi.etl.template.common.processor.gender.PartToGenderProcessor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;

@Service
public class ActorTemplateTemplateProcessor implements ItemProcessor<Template, ActorTemplate> {

	private final PartToGenderProcessor partToGenderProcessor;

	private final WikitextApi wikitextApi;

	public ActorTemplateTemplateProcessor(PartToGenderProcessor partToGenderProcessor, WikitextApi wikitextApi) {
		this.partToGenderProcessor = partToGenderProcessor;
		this.wikitextApi = wikitextApi;
	}

	@Override
	@NonNull
	public ActorTemplate process(Template item) throws Exception {
		ActorTemplate actorTemplate = new ActorTemplate();

		for (Template.Part part : item.getParts()) {
			String key = part.getKey();
			String value = part.getValue();

			if (StringUtils.isBlank(value)) {
				continue;
			}

			switch (key) {
				case ActorTemplateParameter.NAME:
					actorTemplate.setName(value);
					break;
				case ActorTemplateParameter.BIRTH_NAME:
					actorTemplate.setBirthName(StringUtils.trim(value));
					break;
				case ActorTemplateParameter.BIRTHPLACE:
					actorTemplate.setPlaceOfBirth(StringUtils.trim(wikitextApi.getWikitextWithoutLinks(value)));
					break;
				case ActorTemplateParameter.DEATHPLACE:
					actorTemplate.setPlaceOfDeath(StringUtils.trim(wikitextApi.getWikitextWithoutLinks(value)));
					break;
				case ActorTemplateParameter.GENDER:
					actorTemplate.setGender(partToGenderProcessor.process(part));
					break;
				default:
					break;
			}
		}

		return actorTemplate;
	}

}
