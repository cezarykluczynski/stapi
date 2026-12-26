package com.cezarykluczynski.stapi.etl.common.service.step.fix.sandbox;

/**
 * @param problems what Claude needs to correct the code, empty when the build was successful
 */
public record BuildResult(boolean successful, String problems) {
}
