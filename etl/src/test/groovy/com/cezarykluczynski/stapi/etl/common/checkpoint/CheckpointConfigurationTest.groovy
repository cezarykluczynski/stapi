package com.cezarykluczynski.stapi.etl.common.checkpoint

import com.cezarykluczynski.stapi.etl.common.aws.S3ClientFactory
import software.amazon.awssdk.services.s3.S3Client
import spock.lang.Specification

import java.time.YearMonth

class CheckpointConfigurationTest extends Specification {

	S3ClientFactory s3ClientFactoryMock
	CheckpointConfiguration checkpointConfiguration

	void setup() {
		s3ClientFactoryMock = Mock()
		checkpointConfiguration = new CheckpointConfiguration()
	}

	void "creates S3 client with configured region and profile"() {
		given:
		CheckpointProperties checkpointProperties = new CheckpointProperties(runId: '2026-12')
		CheckpointS3Properties checkpointS3Properties = new CheckpointS3Properties(enabled: true, bucket: 'BUCKET', region: 'eu-central-1',
				profile: 'stapi-admin')
		S3Client s3Client = Mock()

		when:
		S3Client createdS3Client = checkpointConfiguration.checkpointS3Client(checkpointProperties, checkpointS3Properties, s3ClientFactoryMock)

		then:
		1 * s3ClientFactoryMock.create('checkpoints in S3', 'eu-central-1', 'stapi-admin') >> s3Client
		0 * _
		createdS3Client == s3Client
		checkpointProperties.runId == '2026-12'
	}

	void "throws exception when bucket is missing"() {
		given:
		CheckpointProperties checkpointProperties = new CheckpointProperties(runId: '2026-12')
		CheckpointS3Properties checkpointS3Properties = new CheckpointS3Properties(enabled: true, bucket: bucket)

		when:
		checkpointConfiguration.checkpointS3Client(checkpointProperties, checkpointS3Properties, s3ClientFactoryMock)

		then:
		0 * _
		thrown(IllegalStateException)

		where:
		bucket << [null, '', ' ']
	}

	void "uses current month as run id when none is set"() {
		given:
		CheckpointProperties checkpointProperties = new CheckpointProperties(runId: runId)
		CheckpointS3Properties checkpointS3Properties = new CheckpointS3Properties(enabled: true, bucket: 'BUCKET')
		String monthBefore = YearMonth.now()

		when:
		checkpointConfiguration.checkpointS3Client(checkpointProperties, checkpointS3Properties, s3ClientFactoryMock)

		then:
		1 * s3ClientFactoryMock.create(*_)
		0 * _
		checkpointProperties.runId in [monthBefore, YearMonth.now().toString()]

		where:
		runId << [null, '', ' ']
	}

}
