package com.cezarykluczynski.stapi.etl.company.creation.configuration

import com.cezarykluczynski.stapi.etl.common.configuration.AbstractCreationConfigurationTest
import com.cezarykluczynski.stapi.etl.company.creation.processor.CompanyReader
import com.cezarykluczynski.stapi.etl.company.creation.provider.UncategorizedStreamingServices
import com.cezarykluczynski.stapi.etl.configuration.job.service.StepCompletenessDecider
import com.cezarykluczynski.stapi.etl.util.constant.CategoryTitles
import com.cezarykluczynski.stapi.etl.util.constant.JobName
import com.cezarykluczynski.stapi.etl.util.constant.StepName
import com.cezarykluczynski.stapi.etl.mediawiki.api.CategoryApi
import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource
import com.cezarykluczynski.stapi.etl.mediawiki.dto.PageHeader

class CompanyCreationConfigurationTest extends AbstractCreationConfigurationTest {

	private static final String TITLE_COMPANY = 'TITLE_COMPANY'

	private CategoryApi categoryApiMock

	private StepCompletenessDecider jobCompletenessDeciderMock

	private CompanyCreationConfiguration companyCreationConfiguration

	void setup() {
		categoryApiMock = Mock()
		jobCompletenessDeciderMock = Mock()
		companyCreationConfiguration = new CompanyCreationConfiguration(
				categoryApi: categoryApiMock,
				stepCompletenessDecider: jobCompletenessDeciderMock)
	}

	void "CompanyReader is created with all pages when step is not completed"() {
		when:
		CompanyReader companyReader = companyCreationConfiguration.companyReader()
		List<String> categoryHeaderTitleList = pageHeaderReaderToList(companyReader)

		then:
		1 * jobCompletenessDeciderMock.isStepComplete(JobName.JOB_CREATE, StepName.CREATE_COMPANIES) >> false
		1 * categoryApiMock.getPagesIncludingSubcategories(CategoryTitles.COMPANIES, MediaWikiSource.MEMORY_ALPHA_EN) >>
				createListWithPageHeaderTitle(TITLE_COMPANY)
		0 * _
		categoryHeaderTitleList.contains TITLE_COMPANY
		categoryHeaderTitleList.containsAll(UncategorizedStreamingServices.TITLES)
	}

	void "CompanyReader does not add an uncategorized streaming service twice when it was found in a category"() {
		when:
		CompanyReader companyReader = companyCreationConfiguration.companyReader()
		List<String> categoryHeaderTitleList = pageHeaderReaderToList(companyReader)

		then:
		1 * jobCompletenessDeciderMock.isStepComplete(JobName.JOB_CREATE, StepName.CREATE_COMPANIES) >> false
		1 * categoryApiMock.getPagesIncludingSubcategories(CategoryTitles.COMPANIES, MediaWikiSource.MEMORY_ALPHA_EN) >>
				[new PageHeader(pageId: 206958L, title: 'YouTube', mediaWikiSource: MediaWikiSource.MEMORY_ALPHA_EN)]
		0 * _
		categoryHeaderTitleList.count('YouTube') == 1
		categoryHeaderTitleList.size() == UncategorizedStreamingServices.TITLES.size()
	}

	void "CompanyReader is created with no pages when step is completed"() {
		when:
		CompanyReader companyReader = companyCreationConfiguration.companyReader()
		List<String> categoryHeaderTitleList = pageHeaderReaderToList(companyReader)

		then:
		1 * jobCompletenessDeciderMock.isStepComplete(JobName.JOB_CREATE, StepName.CREATE_COMPANIES) >> true
		0 * _
		categoryHeaderTitleList.empty
	}

}
