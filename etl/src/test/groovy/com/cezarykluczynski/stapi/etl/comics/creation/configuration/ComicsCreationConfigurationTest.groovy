package com.cezarykluczynski.stapi.etl.comics.creation.configuration

import com.cezarykluczynski.stapi.etl.comics.creation.processor.ComicsReader
import com.cezarykluczynski.stapi.etl.common.configuration.AbstractCreationConfigurationTest
import com.cezarykluczynski.stapi.etl.configuration.job.service.StepCompletenessDecider
import com.cezarykluczynski.stapi.etl.util.constant.CategoryTitle
import com.cezarykluczynski.stapi.etl.util.constant.CategoryTitles
import com.cezarykluczynski.stapi.etl.util.constant.JobName
import com.cezarykluczynski.stapi.etl.util.constant.StepName
import com.cezarykluczynski.stapi.etl.mediawiki.api.CategoryApi
import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource

class ComicsCreationConfigurationTest extends AbstractCreationConfigurationTest {

	private static final String TITLE_COMICS = 'TITLE_COMICS'
	private static final String TITLE_COMIC_ADAPTATIONS = 'TITLE_COMIC_ADAPTATIONS'
	private static final String TITLE_PHOTONOVEL = 'TITLE_PHOTONOVEL'

	private CategoryApi categoryApiMock

	private StepCompletenessDecider jobCompletenessDeciderMock

	private ComicsCreationConfiguration comicsCreationConfiguration

	void setup() {
		categoryApiMock = Mock()
		jobCompletenessDeciderMock = Mock()
		comicsCreationConfiguration = new ComicsCreationConfiguration(
				categoryApi: categoryApiMock,
				stepCompletenessDecider: jobCompletenessDeciderMock)
	}

	void "ComicsReader is created with all pages when step is not completed"() {
		when:
		ComicsReader comicsReader = comicsCreationConfiguration.comicsReader()
		List<String> categoryHeaderTitleList = pageHeaderReaderToList(comicsReader)

		then:
		1 * jobCompletenessDeciderMock.isStepComplete(JobName.JOB_CREATE, StepName.CREATE_COMICS) >> false
		1 * categoryApiMock.getPages(CategoryTitle.COMICS, MediaWikiSource.MEMORY_ALPHA_EN) >> createListWithPageHeaderTitle(TITLE_COMICS)
		1 * categoryApiMock.getPages(CategoryTitle.COMIC_ADAPTATIONS, MediaWikiSource.MEMORY_ALPHA_EN) >>
				createListWithPageHeaderTitle(TITLE_COMIC_ADAPTATIONS)
		1 * categoryApiMock.getPages(CategoryTitle.PHOTONOVELS, MediaWikiSource.MEMORY_ALPHA_EN) >> createListWithPageHeaderTitle(TITLE_PHOTONOVEL)
		1 * categoryApiMock.getPages(CategoryTitles.COMICS_PUBLISHERS, MediaWikiSource.MEMORY_ALPHA_EN) >> createListWithPageHeaderTitle('IDW comic')
		1 * categoryApiMock.getPages(CategoryTitle.LOS_ANGELES_TIMES_SYNDICATE_COMIC_STRIPS, MediaWikiSource.MEMORY_ALPHA_EN) >>
				createListWithPageHeaderTitle('Comic strip')
		0 * _
		categoryHeaderTitleList.contains 'IDW comic'
		categoryHeaderTitleList.contains TITLE_COMICS
		categoryHeaderTitleList.contains TITLE_COMIC_ADAPTATIONS
		categoryHeaderTitleList.contains TITLE_PHOTONOVEL
	}

	void "ComicsReader is created with no pages when step is completed"() {
		when:
		ComicsReader comicsReader = comicsCreationConfiguration.comicsReader()
		List<String> categoryHeaderTitleList = pageHeaderReaderToList(comicsReader)

		then:
		1 * jobCompletenessDeciderMock.isStepComplete(JobName.JOB_CREATE, StepName.CREATE_COMICS) >> true
		0 * _
		categoryHeaderTitleList.empty
	}

}
