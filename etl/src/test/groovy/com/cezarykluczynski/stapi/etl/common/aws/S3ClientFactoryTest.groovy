package com.cezarykluczynski.stapi.etl.common.aws

import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.S3Client
import spock.lang.Specification
import spock.util.environment.RestoreSystemProperties

class S3ClientFactoryTest extends Specification {

	S3ClientFactory s3ClientFactory

	void setup() {
		s3ClientFactory = new S3ClientFactory()
	}

	void "creates S3 client in given region"() {
		when:
		S3Client s3Client = s3ClientFactory.create('tests', 'eu-central-1', null)

		then:
		s3Client.serviceClientConfiguration().region() == Region.EU_CENTRAL_1

		cleanup:
		s3Client?.close()
	}

	void "creates S3 client with credentials from profile"() {
		when:
		S3Client s3Client = s3ClientFactory.create('tests', 'eu-central-1', 'stapi-test-profile')

		then:
		s3Client.serviceClientConfiguration().credentialsProvider() instanceof ProfileCredentialsProvider
		s3Client.serviceClientConfiguration().region() == Region.EU_CENTRAL_1

		cleanup:
		s3Client?.close()
	}

	@RestoreSystemProperties
	void "throws exception naming purpose and profile when region cannot be found"() {
		given: 'region is not taken from the machine the test runs on, which can be a cloud one, like in CI'
		System.setProperty('aws.disableEc2Metadata', 'true')

		when:
		s3ClientFactory.create('tests', null, 'stapi-profile-that-does-not-exist')

		then:
		IllegalStateException exception = thrown(IllegalStateException)
		exception.message.contains('tests')
		exception.message.contains('stapi-profile-that-does-not-exist')
	}

}
