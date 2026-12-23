package com.cezarykluczynski.stapi.etl.template.military_conflict.processor;

import com.cezarykluczynski.stapi.etl.common.dto.EnrichablePair;
import com.cezarykluczynski.stapi.etl.common.processor.ItemWithTemplatePartListEnrichingProcessor;
import com.cezarykluczynski.stapi.etl.common.processor.WikitextToEntitiesProcessor;
import com.cezarykluczynski.stapi.etl.mediawiki.dto.Template;
import com.cezarykluczynski.stapi.etl.template.common.dto.datetime.YearRange;
import com.cezarykluczynski.stapi.etl.template.common.processor.datetime.WikitextToYearRangeProcessor;
import com.cezarykluczynski.stapi.etl.template.military_conflict.dto.MilitaryConflictTemplate;
import com.cezarykluczynski.stapi.etl.template.military_conflict.dto.MilitaryConflictTemplateParameter;
import com.cezarykluczynski.stapi.util.constant.TemplateTitle;
import com.google.common.collect.Lists;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

@Service
public class MilitaryConflictTemplatePartsEnrichingProcessor implements ItemWithTemplatePartListEnrichingProcessor<MilitaryConflictTemplate> {

	private final MilitaryConflictTemplatePartOfEnrichingProcessor militaryConflictTemplatePartOfEnrichingProcessor;

	private final WikitextToYearRangeProcessor wikitextToYearRangeProcessor;

	private final WikitextToEntitiesProcessor wikitextToEntitiesProcessor;

	public MilitaryConflictTemplatePartsEnrichingProcessor(
			MilitaryConflictTemplatePartOfEnrichingProcessor militaryConflictTemplatePartOfEnrichingProcessor,
			WikitextToYearRangeProcessor wikitextToYearRangeProcessor,
			WikitextToEntitiesProcessor wikitextToEntitiesProcessor) {
		this.militaryConflictTemplatePartOfEnrichingProcessor = militaryConflictTemplatePartOfEnrichingProcessor;
		this.wikitextToYearRangeProcessor = wikitextToYearRangeProcessor;
		this.wikitextToEntitiesProcessor = wikitextToEntitiesProcessor;
	}

	@Override
	public void enrich(EnrichablePair<List<Template.Part>, MilitaryConflictTemplate> enrichablePair) throws Exception {
		MilitaryConflictTemplate militaryConflictTemplate = enrichablePair.getOutput();

		for (Template.Part part : enrichablePair.getInput()) {
			String key = part.getKey();
			String value = part.getValue();
			String valueWithLists = getValueWithLists(part);

			switch (key) {
				case MilitaryConflictTemplateParameter.PART_OF:
					militaryConflictTemplatePartOfEnrichingProcessor.enrich(EnrichablePair.of(part, militaryConflictTemplate));
					break;
				case MilitaryConflictTemplateParameter.DATE:
					YearRange yearRange = wikitextToYearRangeProcessor.process(value);
					if (yearRange != null) {
						militaryConflictTemplate.setYearFrom(yearRange.getYearFrom());
						militaryConflictTemplate.setYearTo(yearRange.getYearTo());
					}
					break;
				case MilitaryConflictTemplateParameter.LOCATION:
					militaryConflictTemplate.getLocations().addAll(wikitextToEntitiesProcessor.findLocations(valueWithLists));
					break;
				case MilitaryConflictTemplateParameter.COMBATANT_1:
					militaryConflictTemplate.getFirstSideBelligerents().addAll(wikitextToEntitiesProcessor.findOrganizations(valueWithLists));
					militaryConflictTemplate.getFirstSideBelligerents().addAll(wikitextToEntitiesProcessor.findOrganizations(part));
					militaryConflictTemplate.getFirstSideLocations().addAll(wikitextToEntitiesProcessor.findLocations(valueWithLists));
					break;
				case MilitaryConflictTemplateParameter.COMMANDER_1:
					militaryConflictTemplate.getFirstSideCommanders().addAll(wikitextToEntitiesProcessor.findCharacters(valueWithLists));
					break;
				case MilitaryConflictTemplateParameter.COMBATANT_2:
					militaryConflictTemplate.getSecondSideBelligerents().addAll(wikitextToEntitiesProcessor.findOrganizations(valueWithLists));
					militaryConflictTemplate.getSecondSideBelligerents().addAll(wikitextToEntitiesProcessor.findOrganizations(part));
					militaryConflictTemplate.getSecondSideLocations().addAll(wikitextToEntitiesProcessor.findLocations(valueWithLists));
					break;
				case MilitaryConflictTemplateParameter.COMMANDER_2:
					militaryConflictTemplate.getSecondSideCommanders().addAll(wikitextToEntitiesProcessor.findCharacters(valueWithLists));
					break;
				default:
					break;
			}
		}
	}

	private String getValueWithLists(Template.Part part) {
		List<String> values = Lists.newArrayList();
		for (Template template : part.getTemplates()) {
			List<Template.Part> parts = template.getParts();
			if (TemplateTitle.PLAINLIST.equals(template.getTitle()) || TemplateTitle.SMALL.equals(template.getTitle())) {
				parts.stream().map(this::getValueWithLists).filter(Objects::nonNull).forEach(values::add);
			} else if (TemplateTitle.DIS.equals(template.getTitle()) && parts.size() > 1) {
				values.add(String.format("[[%s (%s)]]", parts.get(0).getValue(), parts.get(1).getValue()));
			}
		}
		if (values.isEmpty()) {
			return part.getValue();
		}
		if (part.getValue() != null) {
			values.add(0, part.getValue());
		}
		return String.join("\n", values);
	}

}
