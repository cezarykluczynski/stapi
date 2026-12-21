package com.cezarykluczynski.stapi.etl.mediawiki.util.constant;

public class ApiParams {

	public static final String KEY_ACTION = "action";
	public static final String KEY_CATEGORY_TITLE = "cmtitle";
	public static final String KEY_CATEGORY_LIMIT = "cmlimit";
	public static final String KEY_CATEGORY_CONTINIUE = "cmcontinue";
	public static final String KEY_LIST = "list";
	public static final String KEY_PAGE = "page";
	public static final String KEY_TITLES = "titles";
	public static final String KEY_PROP = "prop";
	public static final String KEY_TEXT = "text";

	public static final String KEY_ACTION_VALUE_PARSE = "parse";
	public static final String KEY_ACTION_VALUE_QUERY = "query";
	public static final String KEY_ACTION_VALUE_EXPANDTEMPLATES = "expandtemplates";
	public static final String KEY_CATEGORY_TITLE_VALUE_PREFIX = "Category:";
	public static final String KEY_CATEGORY_LIMIT_VALUE = "500";
	public static final String KEY_LIST_VALUE_CATEGORYMEMBERS = "categorymembers";
	public static final String KEY_PROP_VALUE = "categories|parsetree|wikitext|sections|text";
	// parse tree is only given for wikitext, the whole request fails for other content, like Lua modules
	public static final String KEY_PROP_VALUE_WITHOUT_PARSETREE = "categories|wikitext|sections|text";
	public static final String MODULE_PREFIX = "Module:";
	public static final String KEY_PROP_VALUE_INFO = "info";
	public static final String KEY_PROP_VALUE_WIKITEXT = "wikitext";

}
