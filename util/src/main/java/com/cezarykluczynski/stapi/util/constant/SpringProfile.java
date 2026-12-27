package com.cezarykluczynski.stapi.util.constant;

public class SpringProfile {

	public static final String GENDERIZE = "genderize";
	public static final String DOCKER = "docker";
	public static final String REPEAT = "repeat";
	private static final String NOT = "!";
	public static final String GENDERIZE_NOT = NOT + GENDERIZE;
	public static final String GENDERIZE_AND_REPEAT_NOT = GENDERIZE_NOT + " & " + NOT + REPEAT;
	public static final String DOCKER_NOT = NOT + DOCKER;

}
