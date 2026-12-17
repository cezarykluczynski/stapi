package com.cezarykluczynski.stapi.etl.mediawiki.cache.persistent;

import com.cezarykluczynski.stapi.etl.common.aws.S3ClientFactory;
import com.cezarykluczynski.stapi.etl.mediawiki.api.enums.MediaWikiSource;
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchEvent;
import com.cezarykluczynski.stapi.etl.mediawiki.statistics.PageFetchStatistics;
import com.cezarykluczynski.stapi.util.exception.StapiRuntimeException;
import com.google.common.collect.Maps;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;

/**
 * Keeps pages in S3, in the same layout as {@link FilesystemPersistentPageCacheStore} (see {@link PersistentPageCacheLayout}),
 * under {@code etl.persistent-page-cache.s3.prefix}. Meant for ETL tasks that do not keep a disk between runs, like Fargate.
 * Every object is written with a single PUT, which S3 applies atomically. Reads, read and write failures are counted in
 * PageFetchStatistics. Failures to read or write a page are only logged, and the page is fetched again. When S3 cannot be
 * accessed at startup, or an existing manifest cannot be read, the ETL stops: going on with an empty manifest would fetch
 * everything again, and then replace the stored manifest, which loses the whole cache.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(value = "etl.persistent-page-cache.store", havingValue = PersistentPageCacheProperties.STORE_S3)
public class S3PersistentPageCacheStore implements PersistentPageCacheStore, InitializingBean, DisposableBean {

	private static final String SEPARATOR = "/";

	private final PersistentPageCacheProperties persistentPageCacheProperties;

	private final PersistentPageCacheS3Properties persistentPageCacheS3Properties;

	private final S3ClientFactory s3ClientFactory;

	private final PageFetchStatistics pageFetchStatistics;

	private S3Client s3Client;

	@Override
	public void afterPropertiesSet() {
		if (!persistentPageCacheProperties.isEnabled()) {
			return;
		}
		if (StringUtils.isBlank(persistentPageCacheS3Properties.getBucket())) {
			throw new IllegalStateException("The persistent page cache in S3 needs etl.persistent-page-cache.s3.bucket to be set.");
		}
		s3Client = s3ClientFactory.create("persistent page cache in S3", persistentPageCacheS3Properties.getRegion(),
				persistentPageCacheS3Properties.getProfile());
		checkAccess();
	}

	@Override
	public void destroy() {
		if (s3Client != null) {
			s3Client.close();
		}
	}

	@Override
	public Map<String, Instant> loadManifest(MediaWikiSource mediaWikiSource) {
		String key = createKey(PersistentPageCacheLayout.manifestPath(mediaWikiSource));
		try {
			return PersistentPageCacheLayout.readManifest(new ByteArrayInputStream(PersistentPageCacheLayout.gunzip(read(key))));
		} catch (NoSuchKeyException e) {
			return Maps.newHashMap();
		} catch (IOException | RuntimeException e) {
			pageFetchStatistics.record(PageFetchEvent.PERSISTENT_STORE_READ_FAILURE);
			throw new StapiRuntimeException(String.format("Could not read persistent page cache manifest %s from S3. Stopping, so that it is not "
					+ "replaced with an empty one. If it is damaged, delete it to start with an empty cache.", key), e);
		}
	}

	@Override
	public void saveManifest(MediaWikiSource mediaWikiSource, Map<String, Instant> fetchTimes) {
		String key = createKey(PersistentPageCacheLayout.manifestPath(mediaWikiSource));
		try {
			ByteArrayOutputStream manifest = new ByteArrayOutputStream();
			PersistentPageCacheLayout.writeManifest(fetchTimes, manifest);
			write(key, manifest.toByteArray());
		} catch (SdkException | IOException e) {
			pageFetchStatistics.record(PageFetchEvent.PERSISTENT_STORE_WRITE_FAILURE);
			log.error("Could not save persistent page cache manifest {}", key, e);
		}
	}

	@Override
	public String loadPage(MediaWikiSource mediaWikiSource, String title) {
		String key = createKey(PersistentPageCacheLayout.pagePath(mediaWikiSource, title));
		try {
			String pageBody = new String(PersistentPageCacheLayout.gunzip(read(key)), StandardCharsets.UTF_8);
			pageFetchStatistics.record(PageFetchEvent.PERSISTENT_STORE_READ_HIT);
			return pageBody;
		} catch (NoSuchKeyException e) {
			pageFetchStatistics.record(PageFetchEvent.PERSISTENT_STORE_READ_MISS);
			return null;
		} catch (SdkException | IOException e) {
			pageFetchStatistics.record(PageFetchEvent.PERSISTENT_STORE_READ_FAILURE);
			log.warn("Could not read page {} from persistent page cache object {}", title, key, e);
			return null;
		}
	}

	@Override
	public void savePage(MediaWikiSource mediaWikiSource, String title, String pageBody) {
		String key = createKey(PersistentPageCacheLayout.pagePath(mediaWikiSource, title));
		try {
			write(key, pageBody.getBytes(StandardCharsets.UTF_8));
		} catch (SdkException | IOException e) {
			pageFetchStatistics.record(PageFetchEvent.PERSISTENT_STORE_WRITE_FAILURE);
			log.error("Could not save page {} to persistent page cache object {}", title, key, e);
		}
	}

	@Override
	public void deletePage(MediaWikiSource mediaWikiSource, String title) {
		String key = createKey(PersistentPageCacheLayout.pagePath(mediaWikiSource, title));
		try {
			s3Client.deleteObject(DeleteObjectRequest.builder()
					.bucket(persistentPageCacheS3Properties.getBucket())
					.key(key)
					.build());
		} catch (SdkException e) {
			pageFetchStatistics.record(PageFetchEvent.PERSISTENT_STORE_DELETE_FAILURE);
			log.warn("Could not delete persistent page cache object {}", key, e);
		}
	}

	// needs s3:ListBucket, without which S3 also reports missing objects as access denied, so a missing manifest would stop the ETL
	private void checkAccess() {
		try {
			s3Client.listObjectsV2(ListObjectsV2Request.builder()
					.bucket(persistentPageCacheS3Properties.getBucket())
					.prefix(createKey(""))
					.maxKeys(1)
					.build());
		} catch (SdkException e) {
			throw new IllegalStateException("Cannot access the persistent page cache in S3. Check etl.persistent-page-cache.s3.*, the "
					+ "s3:ListBucket permission, and for an SSO profile, whether aws sso login is needed.", e);
		}
	}

	private byte[] read(String key) {
		return s3Client.getObjectAsBytes(GetObjectRequest.builder()
				.bucket(persistentPageCacheS3Properties.getBucket())
				.key(key)
				.build())
				.asByteArray();
	}

	private void write(String key, byte[] content) throws IOException {
		s3Client.putObject(PutObjectRequest.builder()
				.bucket(persistentPageCacheS3Properties.getBucket())
				.key(key)
				.build(), RequestBody.fromBytes(PersistentPageCacheLayout.gzip(content)));
	}

	private String createKey(String path) {
		String prefix = Strings.CS.removeEnd(Strings.CS.removeStart(StringUtils.defaultString(persistentPageCacheS3Properties.getPrefix()),
				SEPARATOR), SEPARATOR);
		return StringUtils.isBlank(prefix) ? path : prefix + SEPARATOR + path;
	}

}
