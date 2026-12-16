package com.cezarykluczynski.stapi.etl.common.checkpoint

import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.S3Client
import spock.lang.Specification

import java.time.YearMonth

class CheckpointConfigurationTest extends Specification {

	CheckpointConfiguration checkpointConfiguration

	void setup() {
		checkpointConfiguration = new CheckpointConfiguration()
	}

	void "creates S3 client in configured region"() {
		given:
		CheckpointProperties checkpointProperties = new CheckpointProperties(runId: '2026-12')
		CheckpointS3Properties checkpointS3Properties = new CheckpointS3Properties(enabled: true, bucket: 'BUCKET', region: 'eu-central-1')

		when:
		S3Client s3Client = checkpointConfiguration.checkpointS3Client(checkpointProperties, checkpointS3Properties)

		then:
		s3Client.serviceClientConfiguration().region() == Region.EU_CENTRAL_1

		cleanup:
		s3Client?.close()
	}

	void "creates S3 client with credentials from profile"() {
		given:
		CheckpointProperties checkpointProperties = new CheckpointProperties(runId: '2026-12')
		CheckpointS3Properties checkpointS3Properties = new CheckpointS3Properties(enabled: true, bucket: 'BUCKET', region: 'eu-central-1',
				profile: 'stapi-test-profile')

		when:
		S3Client s3Client = checkpointConfiguration.checkpointS3Client(checkpointProperties, checkpointS3Properties)

		then:
		s3Client.serviceClientConfiguration().credentialsProvider() instanceof ProfileCredentialsProvider
		s3Client.serviceClientConfiguration().region() == Region.EU_CENTRAL_1

		cleanup:
		s3Client?.close()
	}

	void "throws exception naming the profile when region cannot be found"() {
		given:
		CheckpointProperties checkpointProperties = new CheckpointProperties(runId: '2026-12')
		CheckpointS3Properties checkpointS3Properties = new CheckpointS3Properties(enabled: true, bucket: 'BUCKET',
				profile: 'stapi-profile-that-does-not-exist')

		when:
		checkpointConfiguration.checkpointS3Client(checkpointProperties, checkpointS3Properties)

		then:
		IllegalStateException exception = thrown(IllegalStateException)
		exception.message.contains('stapi-profile-that-does-not-exist')
	}

	void "throws exception when bucket is missing"() {
		given:
		CheckpointProperties checkpointProperties = new CheckpointProperties(runId: '2026-12')
		CheckpointS3Properties checkpointS3Properties = new CheckpointS3Properties(enabled: true, bucket: bucket, region: 'eu-central-1')

		when:
		checkpointConfiguration.checkpointS3Client(checkpointProperties, checkpointS3Properties)

		then:
		thrown(IllegalStateException)

		where:
		bucket << [null, '', ' ']
	}

	void "uses current month as run id when none is set"() {
		given:
		CheckpointProperties checkpointProperties = new CheckpointProperties(runId: runId)
		CheckpointS3Properties checkpointS3Properties = new CheckpointS3Properties(enabled: true, bucket: 'BUCKET', region: 'eu-central-1')
		String monthBefore = YearMonth.now()

		when:
		S3Client s3Client = checkpointConfiguration.checkpointS3Client(checkpointProperties, checkpointS3Properties)

		then:
		checkpointProperties.runId in [monthBefore, YearMonth.now().toString()]

		cleanup:
		s3Client?.close()

		where:
		runId << [null, '', ' ']
	}

}
