/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.preferences;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.eclipse.jface.preference.IPersistentPreferenceStore;
import org.eclipse.jface.preference.IPreferenceStore;

import de.tools400.lpex.irpgformatter.Messages;
import de.tools400.lpex.irpgformatter.menu.MenuExtension;
import de.tools400.lpex.irpgformatter.rules.RpgleSourceConstants;
import de.tools400.lpex.irpgformatter.utils.KeywordUtils;
import de.tools400.lpex.irpgformatter.utils.ResourceUtils;

/**
 * The preferences of iRPGFormatter: the preferences of the workspace
 * ({@link #getInstance()}) or of a project
 * ({@link #forProject(IPreferenceStore)}).
 */
public final class Preferences implements RpgleSourceConstants {

    /**
     * The preferences of the workspace.
     */
    private static Preferences instance;

    /**
     * Preferences of the plugin: of the workspace or of a project.
     */
    private final IPreferenceStore preferenceStore;

    /**
     * Preferences of the IBM formatter, always those of the workspace.
     */
    private final IPreferenceStore ibmPreferenceStore;

    private static final String PARAMETER_SPACING_STYLE = "parameterSpacingStyle";
    private static final String USE_CONST_KEYWORD = "useConstKeyword";
    private static final String DELIMITER_BEFORE_PARAMETER = "delimiterBeforeParameter";
    private static final String ALIGN_SUB_FIELDS = "alignSubFields";
    private static final String BREAK_BETWEEN_CASE_CHANGE = "breakBetweenCaseChange";
    private static final String BREAK_BEFORE_KEYWORD = "breakBeforeKeyword";
    private static final String SORT_CONST_VALUE_TO_END = "sortConstValueToEnd";
    private static final String REPLACE_PI_NAME = "replacePiName";
    private static final String REMOVE_END_PROC_NAME = "removeEndProcName";
    private static final String UNINDENT_COMPILER_DIRECTIVES = "unindentCompilerDirectives";
    private static final String REMOVE_EMPTY_COMMENT_LINES = "removeEmptyCommentLines";
    private static final String REMOVE_EMPTY_LINES_BEFORE_DCL_PI = "removeEmptyLinesBeforeDclPi";
    private static final String CONDITION_PARENTHESES = "conditionParentheses";
    private static final String FORMAT_OPERATION_CODES_AND_BUILT_IN_FUNCTIONS = "formatOperationCodesAndBuiltInFunctions";
    private static final String FORMAT_SPECIAL_WORDS_OF_CALCULATIONS = "formatSpecialWordsOfCalculations";
    private static final String MAX_NAME_LENGTH = "maxNameLength";
    private static final String MIN_NAME_LENGTH = "minNameLength";
    private static final String FORMATTER_PREVIEW_VERTICAL_RULER_COLUMN = "formatterPreviewVertialRulerColumn";

    /**
     * Only in the preferences of a project: the project has settings of its own
     */
    private static final String PROJECT_SPECIFIC_SETTINGS = "projectSpecificSettings";

    /** "Execute IBM formatter", replaced by {@link #CALCULATION_FORMATTER} */
    private static final String EXECUTE_IBM_FORMATTER = "executeIbmFormatter";
    /** "Format declarations", formerly "Execute iRPG formatter" */
    private static final String FORMAT_DECLARATIONS = "executeIrpgFormatter";
    /** "Format calculations" */
    private static final String CALCULATION_FORMATTER = "formatCalculations";
    private static final String FORMAT_ON_SAVE = "formatOnSave";

    private static final String DATA_TYPES = "dataTypes";
    private static final String DECLARATION_TYPES = "declarationTypes";
    private static final String KEYWORDS = "keywords";
    private static final String SPECIAL_WORDS = "keywordParameters";
    private static final String OPERATION_CODES = "operationCodes";
    private static final String BUILT_IN_FUNCTIONS = "builtInFunctions";
    private static final String USER_KEY_ACTIONS = "userKeyActions";

    /*
     * Only in the preferences of a project: the changes of the default word
     * lists, see WordListChanges. The names differ from those of the workspace,
     * because their values are no complete lists.
     */
    private static final String DATA_TYPE_CHANGES = "dataTypeChanges";
    private static final String DECLARATION_TYPE_CHANGES = "declarationTypeChanges";
    private static final String KEYWORD_CHANGES = "keywordChanges";
    private static final String SPECIAL_WORD_CHANGES = "specialWordChanges";
    private static final String OPERATION_CODE_CHANGES = "operationCodeChanges";
    private static final String BUILT_IN_FUNCTION_CHANGES = "builtInFunctionChanges";

    private static final String DEFAULT_FORMATTER_SOURCE = "pluginFormatterSource";
    private static final String CUSTOM_FORMATTER_SOURCE = "customFormatterSource";
    private static final String CUSTOM_PREVIEW_CONTENT = "customPreviewContent";

    private static final KeywordCasingStyle DEFAULT_KEYWORD_CASING_STYLE = KeywordCasingStyle.LOWERCASE;
    private static final ParameterSpacingStyle DEFAULT_PARAMETER_SPACING_STYLE = ParameterSpacingStyle.BEFORE;
    private static final boolean DEFAULT_USE_CONST_KEYWORD = false;
    private static final boolean DEFAULT_DELIMITER_BEFORE_PARAMETER = false;
    private static final boolean DEFAULT_ALIGN_SUB_FIELDS = true;
    private static final boolean DEFAULT_BREAK_BETWEEN_CASE_CHANGE = false;
    private static final boolean DEFAULT_BREAK_BEFORE_KEYWORD = false;
    private static final boolean DEFAULT_SORT_CONST_VALUE_TO_END = false;
    private static final boolean DEFAULT_REPLACE_PI_NAME = true;
    private static final boolean DEFAULT_REMOVE_END_PROC_NAME = true;
    private static final boolean DEFAULT_UNINDENT_COMPILER_DIRECTIVES = true;
    private static final boolean DEFAULT_REMOVE_EMPTY_COMMENT_LINES = false;
    private static final boolean DEFAULT_REMOVE_EMPTY_LINES_BEFORE_DCL_PI = false;
    private static final ConditionParentheses DEFAULT_CONDITION_PARENTHESES = ConditionParentheses.OFF;
    private static final boolean DEFAULT_FORMAT_OPERATION_CODES_AND_BUILT_IN_FUNCTIONS = false;
    private static final boolean DEFAULT_FORMAT_SPECIAL_WORDS_OF_CALCULATIONS = false;
    private static final int DEFAULT_MAX_NAME_LENGTH = 60;
    private static final int DEFAULT_MIN_NAME_LENGTH = 10;
    private static final int DEFAULT_FORMATTER_PREVIEW_VERTICAL_RULER_COLUMN = 35;
    private static final String DEFAULT_PLUGIN_FORMATTER_SOURCE = "/default_preview_source.rpgle";
    private static final String DEFAULT_CUSTOM_FORMATTER_SOURCE = "";
    private static final boolean DEFAULT_CUSTOM_PREVIEW_CONTENT = false;

    private static final boolean DEFAULT_FORMAT_DECLARATIONS = true;
    private static final CalculationFormatter DEFAULT_CALCULATION_FORMATTER = CalculationFormatter.IRPG_FORMATTER;
    private static final boolean DEFAULT_FORMAT_ON_SAVE = false;

    /*
     * The settings of IBM, that iRPGFormatter uses, and the other settings of
     * the same preference pages, that only RDi uses, so that a profile contains
     * all of them. Their names are the keys of the preferences of IBM, also in
     * the file of a project and in a profile. They are persisted: never rename
     * them.
     */
    public static final String IBM_START_COLUMN = "RPGLE.FORMATTING.start";
    public static final String IBM_END_COLUMN = "RPGLE.FORMATTING.end";
    public static final String IBM_INDENT = "RPGLE.FORMATTING.length";
    public static final String IBM_SELECT_INDENT = "RPGLE.FORMATTING.select";
    public static final String IBM_PRESERVE_RELATIVE_INDENT = "RPGLE.FORMATTING.multiple";
    public static final String IBM_SQL_FORMATTING = "SQLRPGLE.FORMATTING.base";
    public static final String IBM_SQL_INDENT = "SQLRPGLE.INDENT.S1_Blanks";
    public static final String IBM_SQL_BREAK_ON_COMMA = "SQLRPGLE.FORMATTING.onComma";
    public static final String IBM_SQL_BREAK_ON_AND_OR = "SQLRPGLE.FORMATTING.onAndOr";
    /** Only RDi uses it. It has no default value in RDi. */
    public static final String IBM_SQL_COLUMN_80 = "SQLRPGLE.FORMATTING.column80";
    /** Only RDi uses it: iRPGFormatter always uses the enhanced formatter. */
    public static final String IBM_SQL_ENHANCED_FORMATTER = "SQLRPGLE.FORMATTING.AcsSQLFormatter";
    public static final String IBM_SQL_UPPERCASING = "SQLRPGLE.UPPERCASING.base";
    public static final String IBM_SQL_CASING_STYLE = "SQLRPGLE.UPPERCASING.base.value";
    public static final String IBM_SQL_KEYWORD_CASING = "SQLRPGLE.UPPERCASING.keywords";
    public static final String IBM_SQL_IDENTIFIER_CASING = "SQLRPGLE.UPPERCASING.identifiers";
    public static final String IBM_KEYWORD_CASING_STYLE = "com.ibm.etools.iseries.edit.preferences.parser.ilerpg.enter.autoclosecontrol.autoclosecontrolvalue";

    /** Value of {@link #IBM_END_COLUMN} without an end column */
    private static final String IBM_END_COLUMN_MAX = "*MAX";

    /** The values of {@link #IBM_KEYWORD_CASING_STYLE}, that RDi writes */
    private static final List<String> IBM_KEYWORD_CASING_STYLES = Collections
        .unmodifiableList(Arrays.asList("ENDXX", "EndXx", "Endxx", "endXx", "endxx"));

    /**
     * The settings of IBM in the order of the group <i>IBM Settings</i> of the
     * preference page.
     */
    private static final List<String> IBM_SETTINGS = Collections
        .unmodifiableList(Arrays.asList(IBM_START_COLUMN, IBM_END_COLUMN, IBM_INDENT, IBM_SELECT_INDENT, IBM_PRESERVE_RELATIVE_INDENT,
            IBM_SQL_FORMATTING, IBM_SQL_INDENT, IBM_SQL_BREAK_ON_COMMA, IBM_SQL_BREAK_ON_AND_OR, IBM_SQL_COLUMN_80, IBM_SQL_ENHANCED_FORMATTER,
            IBM_SQL_UPPERCASING, IBM_SQL_CASING_STYLE, IBM_SQL_KEYWORD_CASING, IBM_SQL_IDENTIFIER_CASING, IBM_KEYWORD_CASING_STYLE));

    /**
     * The IBM settings, that iRPGFormatter uses and that a project must have:
     * the IBM settings without those, that only RDi uses. If a later version
     * uses another IBM setting, it needs a default value instead of being added
     * here, because no existing project has it.
     */
    private static final List<String> IBM_SETTINGS_OF_PROJECT;

    static {
        List<String> ibmSettings = new ArrayList<>(IBM_SETTINGS);
        ibmSettings.remove(IBM_SQL_COLUMN_80);
        ibmSettings.remove(IBM_SQL_ENHANCED_FORMATTER);
        IBM_SETTINGS_OF_PROJECT = Collections.unmodifiableList(ibmSettings);
    }

    /**
     * The settings, that a project can have of its own: the settings of the
     * formatter, the changes of the word lists and the IBM settings. The
     * settings of the preview and the shortcut stay those of the workspace. The
     * IBM settings, that only RDi uses, are removed from the file of a project
     * of a former version.
     */
    private static final List<String> PROJECT_SETTINGS;

    static {
        List<String> projectSettings = new ArrayList<>(Arrays.asList(PROJECT_SPECIFIC_SETTINGS, PARAMETER_SPACING_STYLE, USE_CONST_KEYWORD,
            DELIMITER_BEFORE_PARAMETER, ALIGN_SUB_FIELDS, BREAK_BETWEEN_CASE_CHANGE, BREAK_BEFORE_KEYWORD, SORT_CONST_VALUE_TO_END, REPLACE_PI_NAME,
            REMOVE_END_PROC_NAME, UNINDENT_COMPILER_DIRECTIVES, REMOVE_EMPTY_COMMENT_LINES, REMOVE_EMPTY_LINES_BEFORE_DCL_PI, CONDITION_PARENTHESES,
            FORMAT_OPERATION_CODES_AND_BUILT_IN_FUNCTIONS, FORMAT_SPECIAL_WORDS_OF_CALCULATIONS, MAX_NAME_LENGTH, MIN_NAME_LENGTH,
            EXECUTE_IBM_FORMATTER, FORMAT_DECLARATIONS, CALCULATION_FORMATTER, FORMAT_ON_SAVE, DATA_TYPE_CHANGES, DECLARATION_TYPE_CHANGES,
            KEYWORD_CHANGES, SPECIAL_WORD_CHANGES, OPERATION_CODE_CHANGES, BUILT_IN_FUNCTION_CHANGES));
        projectSettings.addAll(IBM_SETTINGS);
        PROJECT_SETTINGS = Collections.unmodifiableList(projectSettings);
    }

    /**
     * The settings of the formatter, whose values are <code>true</code> or
     * <code>false</code>
     */
    private static final List<String> BOOLEAN_SETTINGS = Collections
        .unmodifiableList(Arrays.asList(PROJECT_SPECIFIC_SETTINGS, USE_CONST_KEYWORD, DELIMITER_BEFORE_PARAMETER, ALIGN_SUB_FIELDS,
            BREAK_BETWEEN_CASE_CHANGE, BREAK_BEFORE_KEYWORD, SORT_CONST_VALUE_TO_END, REPLACE_PI_NAME, REMOVE_END_PROC_NAME,
            UNINDENT_COMPILER_DIRECTIVES, REMOVE_EMPTY_COMMENT_LINES, REMOVE_EMPTY_LINES_BEFORE_DCL_PI, FORMAT_OPERATION_CODES_AND_BUILT_IN_FUNCTIONS,
            FORMAT_SPECIAL_WORDS_OF_CALCULATIONS, EXECUTE_IBM_FORMATTER, FORMAT_DECLARATIONS, FORMAT_ON_SAVE));

    /** The limits of the maximum and of the minimum name length */
    public static final int SMALLEST_MAX_NAME_LENGTH = 51;
    public static final int LARGEST_MAX_NAME_LENGTH = 100;
    public static final int SMALLEST_MIN_NAME_LENGTH = 1;
    public static final int LARGEST_MIN_NAME_LENGTH = 50;

    /**
     * The minimum and the maximum of the IBM settings, whose values are
     * numbers, like on the preference pages of RDi. The other IBM settings are
     * the end column, the booleans and the style of the keyword casing.
     */
    private static final Map<String, int[]> IBM_NUMBER_RANGES;

    static {
        Map<String, int[]> ranges = new HashMap<>();
        ranges.put(IBM_START_COLUMN, new int[] { 1, 80 });
        ranges.put(IBM_INDENT, new int[] { 0, 20 });
        ranges.put(IBM_SELECT_INDENT, new int[] { 0, 20 });
        ranges.put(IBM_SQL_INDENT, new int[] { 1, 20 });
        ranges.put(IBM_SQL_BREAK_ON_COMMA, new int[] { 0, SqlBreakStyle.values().length - 1 });
        ranges.put(IBM_SQL_BREAK_ON_AND_OR, new int[] { 0, SqlBreakStyle.values().length - 1 });
        ranges.put(IBM_SQL_CASING_STYLE, new int[] { 0, 2 });
        ranges.put(IBM_SQL_KEYWORD_CASING, new int[] { 0, SqlCasingStyle.values().length - 1 });
        ranges.put(IBM_SQL_IDENTIFIER_CASING, new int[] { 0, SqlCasingStyle.values().length - 1 });
        IBM_NUMBER_RANGES = Collections.unmodifiableMap(ranges);
    }

    /**
     * The value of {@link #IBM_SQL_CASING_STYLE}, with which RDi uses the
     * casing of the keywords and of the identifiers
     */
    public static final String IBM_SQL_CASING_CUSTOM = "2";

    /**
     * The IBM settings, whose values are a list, with the value, that replaces
     * an unknown one. Together they have the same result as the getters, e.g.
     * {@link #getSqlBreakOnComma()}, for an unknown value.
     */
    private static final Map<String, String> IBM_LIST_REPLACEMENTS;

    static {
        Map<String, String> replacements = new HashMap<>();
        replacements.put(IBM_SQL_BREAK_ON_COMMA, Integer.toString(SqlBreakStyle.NONE.ordinal()));
        replacements.put(IBM_SQL_BREAK_ON_AND_OR, Integer.toString(SqlBreakStyle.NONE.ordinal()));
        replacements.put(IBM_SQL_CASING_STYLE, IBM_SQL_CASING_CUSTOM);
        replacements.put(IBM_SQL_KEYWORD_CASING, Integer.toString(SqlCasingStyle.IGNORE.ordinal()));
        replacements.put(IBM_SQL_IDENTIFIER_CASING, Integer.toString(SqlCasingStyle.IGNORE.ordinal()));
        replacements.put(IBM_KEYWORD_CASING_STYLE, getIbmValue(KeywordCasingStyle.LOWERCASE));
        IBM_LIST_REPLACEMENTS = Collections.unmodifiableMap(replacements);
    }

    /**
     * The IBM settings, whose values are <code>true</code> or
     * <code>false</code>
     */
    private static final List<String> IBM_BOOLEAN_SETTINGS = Collections.unmodifiableList(
        Arrays.asList(IBM_PRESERVE_RELATIVE_INDENT, IBM_SQL_FORMATTING, IBM_SQL_COLUMN_80, IBM_SQL_ENHANCED_FORMATTER, IBM_SQL_UPPERCASING));

    /**
     * <code>true</code> for the preferences of a project. They never return a
     * setting of the workspace or of RDi.
     */
    private final boolean project;

    /** The names of the IBM settings, that the preferences have */
    private final List<String> ibmSettingNames;

    private final WordListCache cachedDataTypes = new WordListCache(DATA_TYPES, DATA_TYPE_CHANGES, KeywordUtils::getDefaultDataTypes);
    private final WordListCache cachedDeclarationTypes = new WordListCache(DECLARATION_TYPES, DECLARATION_TYPE_CHANGES,
        KeywordUtils::getDefaultDeclarationTypes);
    private final WordListCache cachedKeywords = new WordListCache(KEYWORDS, KEYWORD_CHANGES, KeywordUtils::getDefaultKeywords);
    private final WordListCache cachedKeywordParameters = new WordListCache(SPECIAL_WORDS, SPECIAL_WORD_CHANGES,
        KeywordUtils::getDefaultSpecialWords);
    private final WordListCache cachedOperationCodes = new WordListCache(OPERATION_CODES, OPERATION_CODE_CHANGES,
        KeywordUtils::getDefaultOperationCodes);
    private final WordListCache cachedBuiltInFunctions = new WordListCache(BUILT_IN_FUNCTIONS, BUILT_IN_FUNCTION_CHANGES,
        KeywordUtils::getDefaultBuiltInFunctions);

    private Preferences(IPreferenceStore preferenceStore, IPreferenceStore ibmPreferenceStore, boolean project, List<String> ibmSettingNames) {
        this.preferenceStore = preferenceStore;
        this.ibmPreferenceStore = ibmPreferenceStore;
        this.project = project;
        this.ibmSettingNames = ibmSettingNames;
    }

    /**
     * Thread-safe method that returns the preferences of the workspace.
     */
    public synchronized static Preferences getInstance() {
        if (instance == null) {
            instance = new Preferences(PreferenceStoreProvider.getPreferenceStore(), PreferenceStoreProvider.getIbmPreferenceStore(), false,
                IBM_SETTINGS);
        }
        return instance;
    }

    /**
     * Returns the preferences of a project, that are kept in the given
     * preference store of the project.
     * <p>
     * The preferences of a project apply only, if
     * {@link #isProjectSpecificSettings()} returns <code>true</code>. Then all
     * settings come from the project, never from the workspace or from RDi, so
     * that a source is formatted the same way in every RDi. A setting of the
     * formatter, that the project does not contain, has the default value. The
     * word lists are the default lists with the changes of the project. The IBM
     * settings have no default values: without them the sources of the project
     * are not formatted, see {@link #getInvalidIbmSetting()}.
     * </p>
     *
     * @param projectPreferenceStore - the preference store of the project
     * @return the preferences of the project
     */
    public static Preferences forProject(IPreferenceStore projectPreferenceStore) {
        return new Preferences(projectPreferenceStore, PreferenceStoreProvider.getIbmPreferenceStore(), true, IBM_SETTINGS_OF_PROJECT);
    }

    /**
     * Returns preferences, whose IBM settings have the given values, e.g. the
     * values of the preference page, that are not saved yet. Only the getters
     * of the IBM settings return meaningful values, the other settings have no
     * values.
     *
     * @param ibmSettingValues - the values by the names of the IBM settings,
     *        see {@link #getIbmSettingValues()}
     * @return the preferences with the IBM settings
     */
    public static Preferences forIbmSettingValues(Map<String, String> ibmSettingValues) {

        IPreferenceStore store = new MapPreferenceStore();
        List<String> names = new ArrayList<>();
        for (String name : IBM_SETTINGS) {
            if (ibmSettingValues.containsKey(name)) {
                store.putValue(name, ibmSettingValues.get(name));
                names.add(name);
            }
        }

        return new Preferences(store, PreferenceStoreProvider.getIbmPreferenceStore(), true, names);
    }

    /**
     * Returns <code>true</code> for the preferences of a project.
     */
    public boolean isProject() {
        return project;
    }

    /**
     * Resets the singleton instance. Call this when switching between test mode
     * and normal mode.
     */
    public static synchronized void resetInstance() {
        instance = null;
    }

    /**
     * Returns <code>true</code>, if the project of the preferences has settings
     * of its own. The preferences of the workspace never have. An invalid value
     * does not disable the settings of the project, see {@link #validate()}:
     * otherwise the settings of the workspace would apply without a message.
     */
    public boolean isProjectSpecificSettings() {
        return !preferenceStore.isDefault(PROJECT_SPECIFIC_SETTINGS)
            && !Boolean.FALSE.toString().equals(preferenceStore.getString(PROJECT_SPECIFIC_SETTINGS));
    }

    /**
     * Switches the settings of the project on, that are stored with the
     * setters. Use {@link #removeProjectSpecificSettings()} to switch them off.
     */
    public void setProjectSpecificSettings() {
        setValue(PROJECT_SPECIFIC_SETTINGS, true);
    }

    /**
     * Returns the value of a setting of the formatter. An invalid value would
     * be read as <code>false</code>: the default value is returned instead.
     */
    private boolean getBoolean(String name) {

        if (!isBoolean(preferenceStore.getString(name))) {
            return preferenceStore.getDefaultBoolean(name);
        }

        return preferenceStore.getBoolean(name);
    }

    /**
     * Returns the value of a setting of the formatter. An invalid value would
     * be read as 0: the default value is returned instead.
     */
    private int getInt(String name) {

        if (!isNumber(preferenceStore.getString(name))) {
            return preferenceStore.getDefaultInt(name);
        }

        return preferenceStore.getInt(name);
    }

    /**
     * Sets a value. A project also stores a value, that equals the default
     * value: Eclipse would remove it, and the result would change, when a later
     * version has another default value.
     */
    private void setValue(String name, String value) {

        if (project) {
            preferenceStore.putValue(name, value);
        } else {
            preferenceStore.setValue(name, value);
        }
    }

    private void setValue(String name, boolean value) {

        if (project) {
            preferenceStore.putValue(name, Boolean.toString(value));
        } else {
            preferenceStore.setValue(name, value);
        }
    }

    private void setValue(String name, int value) {

        if (project) {
            preferenceStore.putValue(name, Integer.toString(value));
        } else {
            preferenceStore.setValue(name, value);
        }
    }

    /**
     * Removes the settings of the project, so that the settings of the
     * workspace apply again.
     */
    public void removeProjectSpecificSettings() {

        for (String name : PROJECT_SETTINGS) {
            preferenceStore.setToDefault(name);
        }
    }

    /**
     * Returns the values of the settings of the project, so that
     * {@link #setProjectSettingValues(Map)} can restore them, e.g. when the
     * file of the project could not be saved. A setting, that has its default
     * value, has the value <code>null</code>.
     *
     * @return the values by the names of the settings
     */
    public Map<String, String> getProjectSettingValues() {

        Map<String, String> values = new HashMap<>();
        for (String name : PROJECT_SETTINGS) {
            values.put(name, preferenceStore.isDefault(name) ? null : preferenceStore.getString(name));
        }

        return values;
    }

    /**
     * Restores the settings of the project, that
     * {@link #getProjectSettingValues()} returned.
     *
     * @param values - the values by the names of the settings
     */
    public void setProjectSettingValues(Map<String, String> values) {

        for (String name : PROJECT_SETTINGS) {
            String value = values.get(name);
            if (value == null) {
                preferenceStore.setToDefault(name);
            } else {
                setValue(name, value);
            }
        }
    }

    /**
     * Writes the preferences into their file, e.g. the file of the project in
     * its folder <code>.settings</code>. The workspace also writes the IBM
     * settings of RDi, that {@link #setIbmSettingValues(Map)} changed.
     *
     * @throws IOException - the file could not be written
     */
    public void save() throws IOException {

        save(preferenceStore);

        if (!project) {
            save(ibmPreferenceStore);
        }
    }

    private static void save(IPreferenceStore store) throws IOException {

        if (store instanceof IPersistentPreferenceStore) {
            ((IPersistentPreferenceStore)store).save();
        }
    }

    /**
     * Returns the names of the IBM settings in the order of the group <i>IBM
     * Settings</i> of the preference page. The names are the keys of the
     * preferences of IBM.
     */
    public static List<String> getIbmSettingNames() {
        return IBM_SETTINGS;
    }

    /**
     * Checks the value of an IBM setting, e.g. of a profile, that is imported.
     * The value is written into the settings of RDi as it is, so that it must
     * be a value, that RDi writes itself.
     *
     * @param name - the name of the IBM setting
     * @param value - the value as text
     * @throws IllegalArgumentException - the value is invalid; the message
     *         names the value and the setting
     */
    public static void checkIbmSettingValue(String name, String value) {

        if (!isValidIbmSettingValue(name, value)) {
            throw new IllegalArgumentException(Messages.bind(Messages.Error_Invalid_value_A_of_IBM_setting_B, value, name));
        }
    }

    /**
     * Returns <code>true</code>, if RDi allows the value of the IBM setting on
     * its preference page.
     *
     * @param name - the name of the IBM setting
     * @param value - the value as text
     */
    public static boolean isValidIbmSettingValue(String name, String value) {

        if (IBM_NUMBER_RANGES.containsKey(name)) {
            return isNumber(value, getIbmSettingMinimum(name), getIbmSettingMaximum(name));
        } else if (IBM_END_COLUMN.equals(name)) {
            return IBM_END_COLUMN_MAX.equalsIgnoreCase(value) || isNumber(value, 1, Integer.MAX_VALUE);
        } else if (IBM_BOOLEAN_SETTINGS.contains(name)) {
            return isBoolean(value);
        } else if (IBM_KEYWORD_CASING_STYLE.equals(name)) {
            return IBM_KEYWORD_CASING_STYLES.contains(value);
        }

        return true;
    }

    /**
     * Returns the IBM settings, whose values are invalid. RDi can have a value,
     * that its preference pages do not offer, e.g. of an imported preference
     * file.
     *
     * @param values - the values as text by the names of the IBM settings
     * @return the invalid values by the names of the settings
     */
    public static Map<String, String> getInvalidIbmSettingValues(Map<String, String> values) {

        Map<String, String> invalidValues = new LinkedHashMap<>(values);
        invalidValues.entrySet().removeIf(setting -> isValidIbmSettingValue(setting.getKey(), setting.getValue()));

        return invalidValues;
    }

    /**
     * Returns the IBM settings, that a project takes over from RDi. A project
     * would not be formatted with an invalid value: a number is replaced by the
     * nearest valid one and an end column by <code>*MAX</code>. For a value,
     * that is missing in its list, there is no nearest one: it is replaced by
     * the value, that iRPGFormatter uses for it without the settings of a
     * project. A text instead of a number counts as 0, like in the preference
     * store.
     *
     * @param values - the values of RDi as text by the names of the IBM
     *        settings
     * @return the valid values by the names of the settings
     */
    public static Map<String, String> toValidIbmSettingValues(Map<String, String> values) {

        Map<String, String> validValues = new LinkedHashMap<>(values);
        validValues.replaceAll((name, value) -> IBM_NUMBER_RANGES.containsKey(name) && !isNumber(value) ? "0" : value);

        boolean isUnknownCasingStyle = getInvalidIbmSettingValues(validValues).containsKey(IBM_SQL_CASING_STYLE);
        validValues.replaceAll(Preferences::toValidIbmSettingValue);

        if (isUnknownCasingStyle) {
            // The style "Custom" would use the two casings, that did not apply.
            validValues.put(IBM_SQL_KEYWORD_CASING, IBM_LIST_REPLACEMENTS.get(IBM_SQL_KEYWORD_CASING));
            validValues.put(IBM_SQL_IDENTIFIER_CASING, IBM_LIST_REPLACEMENTS.get(IBM_SQL_IDENTIFIER_CASING));
        }

        return validValues;
    }

    private static String toValidIbmSettingValue(String name, String value) {

        if (isValidIbmSettingValue(name, value)) {
            return value;
        } else if (IBM_LIST_REPLACEMENTS.containsKey(name)) {
            return IBM_LIST_REPLACEMENTS.get(name);
        } else if (IBM_END_COLUMN.equals(name)) {
            return IBM_END_COLUMN_MAX;
        } else if (IBM_NUMBER_RANGES.containsKey(name)) {
            return Integer.toString(Math.max(getIbmSettingMinimum(name), Math.min(getIbmSettingMaximum(name), Integer.parseInt(value))));
        }

        return value;
    }

    private static boolean isBoolean(String value) {
        return Boolean.TRUE.toString().equals(value) || Boolean.FALSE.toString().equals(value);
    }

    private static <E extends Enum<E>> boolean isConstant(Class<E> type, String value) {

        for (E constant : type.getEnumConstants()) {
            if (constant.name().equals(value)) {
                return true;
            }
        }

        return false;
    }

    private static boolean isNumber(String value) {
        return isNumber(value, Integer.MIN_VALUE, Integer.MAX_VALUE);
    }

    private static boolean isNumber(String value, int minimum, int maximum) {

        try {
            int number = Integer.parseInt(value);
            return number >= minimum && number <= maximum;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * Returns the smallest valid value of an IBM setting, that is a number,
     * e.g. {@link #IBM_INDENT}.
     */
    public static int getIbmSettingMinimum(String name) {
        return IBM_NUMBER_RANGES.get(name)[0];
    }

    /**
     * Returns the largest valid value of an IBM setting, that is a number, e.g.
     * {@link #IBM_INDENT}.
     */
    public static int getIbmSettingMaximum(String name) {
        return IBM_NUMBER_RANGES.get(name)[1];
    }

    /**
     * Returns the names of the IBM settings, that a project has.
     */
    public static List<String> getIbmSettingNamesOfProject() {
        return IBM_SETTINGS_OF_PROJECT;
    }

    /**
     * Returns the first IBM setting, that is missing in the project or has an
     * invalid value, e.g. in the file of a project of version 2.2.0 or after a
     * merge. The sources of such a project are not formatted: with the value of
     * RDi the result would depend on the RDi.
     *
     * @return the name of the setting or <code>null</code>, if all are valid.
     *         The workspace always returns <code>null</code>.
     */
    public String getInvalidIbmSetting() {

        if (!project) {
            return null;
        }

        for (String name : IBM_SETTINGS_OF_PROJECT) {
            if (preferenceStore.isDefault(name) || !isValidIbmSettingValue(name, preferenceStore.getString(name))) {
                return name;
            }
        }

        return null;
    }

    /**
     * Checks, whether sources can be formatted with the preferences. A project
     * must have all IBM settings, and its settings must be valid.
     *
     * @return the error message or <code>null</code>
     */
    public String validate() {

        String invalidSetting = getInvalidIbmSetting();
        if (invalidSetting == null) {
            invalidSetting = getInvalidFormatterSetting();
        }

        if (invalidSetting == null) {
            return null;
        }

        return Messages.bind(Messages.Error_Project_settings_incomplete_A, invalidSetting);
    }

    /**
     * Returns the first setting of the formatter, that has an invalid value in
     * the project, e.g. after a merge of the file. A missing setting is valid,
     * because it has the default value.
     *
     * @return the name of the setting or <code>null</code>
     */
    private String getInvalidFormatterSetting() {

        if (!project) {
            return null;
        }

        for (String name : PROJECT_SETTINGS) {
            if (!preferenceStore.isDefault(name) && !isValidFormatterSettingValue(name, preferenceStore.getString(name))) {
                return name;
            }
        }

        return null;
    }

    /**
     * Checks the value of a setting of the formatter, e.g. of a profile, that
     * is imported.
     *
     * @param name - the name of the setting
     * @param value - the value as text
     * @throws IllegalArgumentException - the value is invalid; the message
     *         names the value and the setting
     */
    public static void checkFormatterSettingValue(String name, String value) {

        if (!isValidFormatterSettingValue(name, value)) {
            throw new IllegalArgumentException(Messages.bind(Messages.Error_Invalid_value_A_of_setting_B, value, name));
        }
    }

    private static boolean isValidFormatterSettingValue(String name, String value) {

        if (BOOLEAN_SETTINGS.contains(name)) {
            return isBoolean(value);
        } else if (MAX_NAME_LENGTH.equals(name)) {
            return isNumber(value, SMALLEST_MAX_NAME_LENGTH, LARGEST_MAX_NAME_LENGTH);
        } else if (MIN_NAME_LENGTH.equals(name)) {
            return isNumber(value, SMALLEST_MIN_NAME_LENGTH, LARGEST_MIN_NAME_LENGTH);
        } else if (PARAMETER_SPACING_STYLE.equals(name)) {
            return isConstant(ParameterSpacingStyle.class, value);
        } else if (CONDITION_PARENTHESES.equals(name)) {
            return isConstant(ConditionParentheses.class, value);
        } else if (CALCULATION_FORMATTER.equals(name)) {
            return isConstant(CalculationFormatter.class, value);
        }

        return true;
    }

    /**
     * Returns the IBM settings, that the project contains with a valid value.
     *
     * @return the values as text by the names of the IBM settings
     */
    public Map<String, String> getValidIbmSettingValues() {

        Map<String, String> values = new LinkedHashMap<>();
        for (String name : ibmSettingNames) {
            IPreferenceStore store = getIbmStore();
            if (!store.isDefault(name) && isValidIbmSettingValue(name, store.getString(name))) {
                values.put(name, getIbmSettingValue(name));
            }
        }

        return values;
    }

    /**
     * Returns the values of the IBM settings: those of the project or of RDi. A
     * boolean is always <code>true</code> or <code>false</code>, also if RDi
     * has neither a value nor a default value, like for
     * {@link #IBM_SQL_COLUMN_80}. Its text would be empty, which the import of
     * a profile rejects. A project does not have the settings, that only RDi
     * uses: they would be written into RDi, when a profile of the project is
     * imported.
     *
     * @return the values as text by the names of the IBM settings, in the order
     *         of {@link #getIbmSettingNames()}
     */
    public Map<String, String> getIbmSettingValues() {

        Map<String, String> values = new LinkedHashMap<>();
        for (String name : ibmSettingNames) {
            values.put(name, getIbmSettingValue(name));
        }

        return values;
    }

    /**
     * Returns the text of an IBM setting. RDi stores <code>*MAX</code> in the
     * casing, in which it was typed.
     */
    private String getIbmSettingValue(String name) {

        IPreferenceStore store = getIbmStore();
        if (IBM_BOOLEAN_SETTINGS.contains(name)) {
            return Boolean.toString(store.getBoolean(name));
        }

        return normalizeIbmSettingValue(name, store.getString(name));
    }

    private static String normalizeIbmSettingValue(String name, String value) {

        if (IBM_END_COLUMN.equals(name) && IBM_END_COLUMN_MAX.equalsIgnoreCase(value)) {
            return IBM_END_COLUMN_MAX;
        }

        return value;
    }

    /**
     * Returns the names of the IBM settings, whose values differ from those of
     * the given preferences, e.g. of RDi. The values are compared, as the
     * formatter applies them: the end column as a number, the casing of SQL as
     * the casing of the keywords and of the identifiers, which is ignored
     * without automatic uppercasing. The setting
     * <code>SQLRPGLE.UPPERCASING.base.value</code> is part of the casing and
     * never returned.
     *
     * @param other - the preferences to compare with
     * @return the names in the order of {@link #getIbmSettingNames()}
     */
    public List<String> getIbmSettingDifferences(Preferences other) {

        Map<String, Object> values = getAppliedIbmSettings();
        Map<String, Object> otherValues = other.getAppliedIbmSettings();

        List<String> names = new ArrayList<>();
        for (Map.Entry<String, Object> value : values.entrySet()) {
            if (!Objects.equals(value.getValue(), otherValues.get(value.getKey()))) {
                names.add(value.getKey());
            }
        }

        return names;
    }

    /**
     * Returns the IBM settings, as the formatter or RDi applies them, by their
     * names.
     */
    private Map<String, Object> getAppliedIbmSettings() {

        Map<String, Object> values = new LinkedHashMap<>();
        values.put(IBM_START_COLUMN, getStartColumn());
        values.put(IBM_END_COLUMN, getEndColumn());
        values.put(IBM_INDENT, getIndent());
        values.put(IBM_SELECT_INDENT, getSelectIndent());
        values.put(IBM_PRESERVE_RELATIVE_INDENT, isPreserveRelativeIndentOfContinuedLines());
        values.put(IBM_SQL_FORMATTING, isFormatEmbeddedSql());
        values.put(IBM_SQL_INDENT, getSqlIndent());
        values.put(IBM_SQL_BREAK_ON_COMMA, getSqlBreakOnComma());
        values.put(IBM_SQL_BREAK_ON_AND_OR, getSqlBreakOnAndOr());
        values.put(IBM_SQL_COLUMN_80, isSqlBeyondColumn80());
        values.put(IBM_SQL_ENHANCED_FORMATTER, isUseEnhancedSqlFormatter());
        values.put(IBM_SQL_UPPERCASING, isSqlUppercasing());
        values.put(IBM_SQL_KEYWORD_CASING, getSqlKeywordCasingStyle());
        values.put(IBM_SQL_IDENTIFIER_CASING, getSqlIdentifierCasingStyle());
        values.put(IBM_KEYWORD_CASING_STYLE, getKeywordCasingStyle());

        return values;
    }

    /**
     * Sets the IBM settings. A project stores them in its file, without those,
     * that only RDi uses. The workspace writes them into the settings of RDi.
     * An IBM setting, that is missing in the map, keeps its value.
     *
     * @param values - the values as text by the names of the IBM settings, see
     *        {@link #getIbmSettingValues()}
     */
    public void setIbmSettingValues(Map<String, String> values) {

        for (String name : IBM_SETTINGS) {
            String value = values.get(name);
            if (!ibmSettingNames.contains(name)) {
                preferenceStore.setToDefault(name);
            } else if (value != null) {
                if (project) {
                    preferenceStore.putValue(name, normalizeIbmSettingValue(name, value));
                } else {
                    ibmPreferenceStore.setValue(name, value);
                }
            }
        }
    }

    /**
     * Returns the store of the IBM settings: the store of the project or the
     * store of RDi.
     */
    private IPreferenceStore getIbmStore() {
        return project ? preferenceStore : ibmPreferenceStore;
    }

    public int getStartColumn() {

        int startColumn = getIbmStore().getInt(IBM_START_COLUMN);

        return startColumn;
    }

    public String getEndColumnAsText() {

        if (isEndColumnMax()) {
            return IBM_END_COLUMN_MAX;
        }

        return Integer.toString(getIbmStore().getInt(IBM_END_COLUMN));
    }

    public int getEndColumn() {

        if (isEndColumnMax()) {
            return Integer.MAX_VALUE;
        }

        // Returns 0 for an invalid value, see validate().
        return getIbmStore().getInt(IBM_END_COLUMN);
    }

    private boolean isEndColumnMax() {
        return IBM_END_COLUMN_MAX.equals(getIbmSettingValue(IBM_END_COLUMN));
    }

    public int getIndent() {
        return getIbmStore().getInt(IBM_INDENT);
    }

    /**
     * Returns the extra blanks of WHEN and OTHER within a SELECT statement, see
     * IBM preference "Indent WHEN/OTHER within SELECT statement".
     */
    public int getSelectIndent() {
        return getIbmStore().getInt(IBM_SELECT_INDENT);
    }

    /**
     * Returns <code>true</code>, if continued lines keep their indent relative
     * to the first line of the statement, see IBM preference "Preserve relative
     * indentation of continued lines". Otherwise continued lines are lined up.
     */
    public boolean isPreserveRelativeIndentOfContinuedLines() {
        return getIbmStore().getBoolean(IBM_PRESERVE_RELATIVE_INDENT);
    }

    /**
     * Returns <code>true</code>, if embedded SQL statements are formatted, see
     * IBM preference "Formatting" of the ILE RPG SQL formatting. Otherwise only
     * their casing is changed.
     */
    public boolean isFormatEmbeddedSql() {
        return getIbmStore().getBoolean(IBM_SQL_FORMATTING);
    }

    /**
     * Returns <code>true</code>, if RDi formats the text beyond column 80 as
     * SQL code, see IBM preference "Treat text beyond column 80 as SQL code to
     * be formatted" of the ILE RPG SQL formatting. iRPGFormatter does not use
     * it.
     */
    public boolean isSqlBeyondColumn80() {
        return getIbmStore().getBoolean(IBM_SQL_COLUMN_80);
    }

    /**
     * Returns <code>true</code>, if RDi formats embedded SQL statements with
     * the SQL formatter of IBM i Access Client Solutions, see IBM preference
     * "Use the Enhanced SQL Formatter" of the ILE RPG SQL formatting.
     * iRPGFormatter always uses that formatter.
     */
    public boolean isUseEnhancedSqlFormatter() {
        return getIbmStore().getBoolean(IBM_SQL_ENHANCED_FORMATTER);
    }

    /**
     * Returns <code>true</code>, if the casing of embedded SQL statements is
     * changed, see IBM preference "Automatic uppercasing" of the ILE RPG SQL
     * formatting.
     */
    public boolean isSqlUppercasing() {
        return getIbmStore().getBoolean(IBM_SQL_UPPERCASING);
    }

    /**
     * Returns the number of blanks of each indent level of an embedded SQL
     * statement, see IBM preference "Indent" of the ILE RPG SQL formatting.
     */
    public int getSqlIndent() {
        return getIbmStore().getInt(IBM_SQL_INDENT);
    }

    /**
     * Returns the line break at the commas of an embedded SQL statement, see
     * IBM preference "New line: On comma" of the ILE RPG SQL formatting.
     */
    public SqlBreakStyle getSqlBreakOnComma() {
        return SqlBreakStyle.fromIbmValue(getIbmStore().getInt(IBM_SQL_BREAK_ON_COMMA));
    }

    /**
     * Returns the line break at AND/OR of an embedded SQL statement, see IBM
     * preference "On AND/OR keywords" of the ILE RPG SQL formatting.
     */
    public SqlBreakStyle getSqlBreakOnAndOr() {
        return SqlBreakStyle.fromIbmValue(getIbmStore().getInt(IBM_SQL_BREAK_ON_AND_OR));
    }

    /**
     * Returns the casing of the keywords of an embedded SQL statement, see IBM
     * preference "Automatic uppercasing" of the ILE RPG SQL formatting.
     */
    public SqlCasingStyle getSqlKeywordCasingStyle() {
        return getSqlCasingStyle(IBM_SQL_KEYWORD_CASING);
    }

    /**
     * Returns the casing of the identifiers of an embedded SQL statement, see
     * IBM preference "Automatic uppercasing" of the ILE RPG SQL formatting.
     */
    public SqlCasingStyle getSqlIdentifierCasingStyle() {
        return getSqlCasingStyle(IBM_SQL_IDENTIFIER_CASING);
    }

    /**
     * Returns the casing of an embedded SQL statement like RDi: the style "All
     * uppercase" or "All lowercase" applies to the keywords and to the
     * identifiers, the style "Custom" uses the value of the given preference.
     */
    private SqlCasingStyle getSqlCasingStyle(String customKey) {

        if (!isSqlUppercasing()) {
            return SqlCasingStyle.IGNORE;
        }

        switch (getIbmStore().getInt(IBM_SQL_CASING_STYLE)) {
        case 0:
            return SqlCasingStyle.UPPER;
        case 1:
            return SqlCasingStyle.LOWER;
        case 2:
            return SqlCasingStyle.fromIbmValue(getIbmStore().getInt(customKey));
        default:
            return SqlCasingStyle.IGNORE;
        }
    }

    public KeywordCasingStyle getKeywordCasingStyle() {

        int index = IBM_KEYWORD_CASING_STYLES.indexOf(getIbmStore().getString(IBM_KEYWORD_CASING_STYLE));
        if (index < 0) {
            return KeywordCasingStyle.LOWERCASE;
        }

        return KeywordCasingStyle.values()[index];
    }

    /**
     * Returns the value of the IBM setting {@link #IBM_KEYWORD_CASING_STYLE}
     * for the given style.
     */
    public static String getIbmValue(KeywordCasingStyle style) {
        return IBM_KEYWORD_CASING_STYLES.get(style.ordinal());
    }

    public ParameterSpacingStyle getParameterSpacingStyle() {
        try {
            String parameterSpacingStyle = preferenceStore.getString(PARAMETER_SPACING_STYLE);
            return ParameterSpacingStyle.valueOf(parameterSpacingStyle);
        } catch (Exception e) {
            return getDefaultParameterSpacingStyle();
        }
    }

    public String[] getParameterSpacingStyles() {
        List<String> parameterSpacingStyles = new LinkedList<>();
        ParameterSpacingStyle[] spacingStyles = ParameterSpacingStyle.values();
        for (int i = 0; i < spacingStyles.length; i++) {
            parameterSpacingStyles.add(spacingStyles[i].getDisplayName());
        }
        return parameterSpacingStyles.toArray(new String[0]);
    }

    public void setParameterSpacingStyle(ParameterSpacingStyle style) {
        setValue(PARAMETER_SPACING_STYLE, style.name());
    }

    public boolean isUseConstKeyword() {
        return getBoolean(USE_CONST_KEYWORD);
    }

    public void setUseConstKeyword(boolean useConstKeyword) {
        setValue(USE_CONST_KEYWORD, useConstKeyword);
    }

    public boolean isDelimiterBeforeParameter() {
        return getBoolean(DELIMITER_BEFORE_PARAMETER);
    }

    public void setDelimiterBeforeParameter(boolean delimiterBeforeParameter) {
        setValue(DELIMITER_BEFORE_PARAMETER, delimiterBeforeParameter);
    }

    public boolean isAlignSubFields() {
        return getBoolean(ALIGN_SUB_FIELDS);
    }

    public void setAlignSubFields(boolean enabled) {
        setValue(ALIGN_SUB_FIELDS, enabled);
    }

    public boolean isBreakBetweenCaseChange() {
        return getBoolean(BREAK_BETWEEN_CASE_CHANGE);
    }

    public void setBreakBetweenCaseChange(boolean enabled) {
        setValue(BREAK_BETWEEN_CASE_CHANGE, enabled);
    }

    public boolean isBreakBeforeKeyword() {
        return getBoolean(BREAK_BEFORE_KEYWORD);
    }

    public void setBreakBeforeKeyword(boolean enabled) {
        setValue(BREAK_BEFORE_KEYWORD, enabled);
    }

    public boolean isSortConstValueToEnd() {
        return getBoolean(SORT_CONST_VALUE_TO_END);
    }

    public void setSortConstValueToEnd(boolean enabled) {
        setValue(SORT_CONST_VALUE_TO_END, enabled);
    }

    public boolean isReplacePiName() {
        return getBoolean(REPLACE_PI_NAME);
    }

    public void setReplacePiName(boolean enabled) {
        setValue(REPLACE_PI_NAME, enabled);
    }

    public boolean isRemoveEndProcName() {
        return getBoolean(REMOVE_END_PROC_NAME);
    }

    public void setRemoveEndProcName(boolean enabled) {
        setValue(REMOVE_END_PROC_NAME, enabled);
    }

    public boolean isUnindentCompilerDirectives() {
        return getBoolean(UNINDENT_COMPILER_DIRECTIVES);
    }

    public void setUnindentCompilerDirectives(boolean enabled) {
        setValue(UNINDENT_COMPILER_DIRECTIVES, enabled);
    }

    public boolean isRemoveEmptyCommentLines() {
        return getBoolean(REMOVE_EMPTY_COMMENT_LINES);
    }

    public void setRemoveEmptyCommentLines(boolean enabled) {
        setValue(REMOVE_EMPTY_COMMENT_LINES, enabled);
    }

    public boolean isRemoveEmptyLinesBeforeDclPi() {
        return getBoolean(REMOVE_EMPTY_LINES_BEFORE_DCL_PI);
    }

    public void setRemoveEmptyLinesBeforeDclPi(boolean enabled) {
        setValue(REMOVE_EMPTY_LINES_BEFORE_DCL_PI, enabled);
    }

    public boolean getDefaultRemoveEmptyLinesBeforeDclPi() {
        return DEFAULT_REMOVE_EMPTY_LINES_BEFORE_DCL_PI;
    }

    /**
     * Returns whether the condition of an IF, ELSEIF, WHEN, DOW or DOU
     * statement is enclosed in parentheses.
     */
    public ConditionParentheses getConditionParentheses() {
        try {
            return ConditionParentheses.valueOf(preferenceStore.getString(CONDITION_PARENTHESES));
        } catch (Exception e) {
            return getDefaultConditionParentheses();
        }
    }

    public void setConditionParentheses(ConditionParentheses style) {
        setValue(CONDITION_PARENTHESES, style.name());
    }

    public String[] getConditionParenthesesStyles() {
        List<String> styles = new LinkedList<>();
        for (ConditionParentheses style : ConditionParentheses.values()) {
            styles.add(style.getDisplayName());
        }
        return styles.toArray(new String[0]);
    }

    public ConditionParentheses getDefaultConditionParentheses() {
        return DEFAULT_CONDITION_PARENTHESES;
    }

    /**
     * Returns <code>true</code>, if the operation codes and the built-in
     * functions of the calculations are formatted in the keyword casing style.
     */
    public boolean isFormatOperationCodesAndBuiltInFunctions() {
        return getBoolean(FORMAT_OPERATION_CODES_AND_BUILT_IN_FUNCTIONS);
    }

    public void setFormatOperationCodesAndBuiltInFunctions(boolean enabled) {
        setValue(FORMAT_OPERATION_CODES_AND_BUILT_IN_FUNCTIONS, enabled);
    }

    public boolean getDefaultFormatOperationCodesAndBuiltInFunctions() {
        return DEFAULT_FORMAT_OPERATION_CODES_AND_BUILT_IN_FUNCTIONS;
    }

    public boolean isFormatSpecialWordsOfCalculations() {
        return getBoolean(FORMAT_SPECIAL_WORDS_OF_CALCULATIONS);
    }

    public void setFormatSpecialWordsOfCalculations(boolean enabled) {
        setValue(FORMAT_SPECIAL_WORDS_OF_CALCULATIONS, enabled);
    }

    public boolean getDefaultFormatSpecialWordsOfCalculations() {
        return DEFAULT_FORMAT_SPECIAL_WORDS_OF_CALCULATIONS;
    }

    /**
     * Returns the canonical spellings of the operation codes by the operation
     * code in upper case.
     */
    public Map<String, String> getOperationCodes() {
        return cachedOperationCodes.get(preferenceStore, project);
    }

    public void setOperationCodes(Map<String, String> operationCodes) {
        cachedOperationCodes.set(preferenceStore, project, operationCodes);
    }

    public Map<String, String> getDefaultOperationCodes() {
        return KeywordUtils.getDefaultOperationCodes();
    }

    /**
     * Returns the canonical spellings of the built-in functions by the built-in
     * function in upper case.
     */
    public Map<String, String> getBuiltInFunctions() {
        return cachedBuiltInFunctions.get(preferenceStore, project);
    }

    public void setBuiltInFunctions(Map<String, String> builtInFunctions) {
        cachedBuiltInFunctions.set(preferenceStore, project, builtInFunctions);
    }

    public Map<String, String> getDefaultBuiltInFunctions() {
        return KeywordUtils.getDefaultBuiltInFunctions();
    }

    /**
     * Returns <code>true</code>, if iRPGFormatter formats everything except the
     * calculations: the control options, the declarations and the compiler
     * directives.
     */
    public boolean isFormatDeclarations() {
        return getBoolean(FORMAT_DECLARATIONS);
    }

    public void setFormatDeclarations(boolean enabled) {
        setValue(FORMAT_DECLARATIONS, enabled);
    }

    /**
     * Returns the formatter of the calculations.
     * <p>
     * The preference replaces "Execute IBM formatter". If that one was switched
     * off, the calculations stay unchanged.
     * </p>
     * <p>
     * A project never uses the IBM formatter, because that one always formats
     * with the settings of RDi: iRPGFormatter formats the calculations instead.
     * </p>
     */
    public CalculationFormatter getCalculationFormatter() {

        if (preferenceStore.isDefault(CALCULATION_FORMATTER) && !preferenceStore.isDefault(EXECUTE_IBM_FORMATTER)
            && !preferenceStore.getBoolean(EXECUTE_IBM_FORMATTER)) {
            return CalculationFormatter.OFF;
        }

        CalculationFormatter formatter;
        try {
            formatter = CalculationFormatter.valueOf(preferenceStore.getString(CALCULATION_FORMATTER));
        } catch (Exception e) {
            formatter = getDefaultCalculationFormatter();
        }

        if (project && formatter == CalculationFormatter.IBM_FORMATTER) {
            return CalculationFormatter.IRPG_FORMATTER;
        }

        return formatter;
    }

    public void setCalculationFormatter(CalculationFormatter formatter) {
        setValue(CALCULATION_FORMATTER, formatter.name());
        // The replaced preference must not override the new one, when it
        // becomes the default value.
        preferenceStore.setToDefault(EXECUTE_IBM_FORMATTER);
    }

    /**
     * Returns the labels of the formatters of the calculations, that can be
     * selected. A project cannot use the IBM formatter.
     */
    public String[] getCalculationFormatters() {
        List<String> calculationFormatters = new LinkedList<>();
        for (CalculationFormatter formatter : CalculationFormatter.values()) {
            if (!project || formatter != CalculationFormatter.IBM_FORMATTER) {
                calculationFormatters.add(formatter.getDisplayName());
            }
        }
        return calculationFormatters.toArray(new String[0]);
    }

    public boolean isFormatOnSave() {
        return getBoolean(FORMAT_ON_SAVE);
    }

    public void setFormatOnSave(boolean enabled) {
        setValue(FORMAT_ON_SAVE, enabled);
    }

    public int getMaxNameLength() {
        return getInt(MAX_NAME_LENGTH);
    }

    public void setMaxNameLength(int maxNameLength) {
        setValue(MAX_NAME_LENGTH, maxNameLength);
    }

    public int getMinNameLength() {
        return getInt(MIN_NAME_LENGTH);
    }

    public void setMinLiteralLength(int minLiteralLength) {
        setValue(MIN_NAME_LENGTH, minLiteralLength);
    }

    public String getDefaultFormatterSource() {
        return preferenceStore.getString(DEFAULT_FORMATTER_SOURCE);
    }

    public void setDefaultFormatterSource(String source) {
        setValue(DEFAULT_FORMATTER_SOURCE, source);
    }

    public String getCustomFormatterSource() {
        return preferenceStore.getString(CUSTOM_FORMATTER_SOURCE);
    }

    public void setCustomFormatterSource(String source) {
        setValue(CUSTOM_FORMATTER_SOURCE, source);
    }

    public boolean isCustomPreviewContent() {
        return preferenceStore.getBoolean(CUSTOM_PREVIEW_CONTENT);
    }

    public void setCustomPreviewContent(boolean customPreviewContent) {
        setValue(CUSTOM_PREVIEW_CONTENT, customPreviewContent);
    }

    public int getFormatterPreviewVerticalRulerColumn() {
        return preferenceStore.getInt(FORMATTER_PREVIEW_VERTICAL_RULER_COLUMN);
    }

    public void setFormatterPreviewVerticalRulerColumn(int column) {
        setValue(FORMATTER_PREVIEW_VERTICAL_RULER_COLUMN, column);
    }

    public String getUserKeyActions() {
        return preferenceStore.getString(USER_KEY_ACTIONS);
    }

    public Map<String, String> getDataTypes() {
        return cachedDataTypes.get(preferenceStore, project);
    }

    public Map<String, String> getDeclarationTypes() {
        return cachedDeclarationTypes.get(preferenceStore, project);
    }

    public void setDataTypes(Map<String, String> dataTypes) {
        cachedDataTypes.set(preferenceStore, project, dataTypes);
    }

    public void setDeclarationTypes(Map<String, String> declarationTypes) {
        cachedDeclarationTypes.set(preferenceStore, project, declarationTypes);
    }

    public Map<String, String> getKeywords() {
        return cachedKeywords.get(preferenceStore, project);
    }

    public void setKeywords(Map<String, String> keywords) {
        cachedKeywords.set(preferenceStore, project, keywords);
    }

    public Map<String, String> getSpecialWords() {
        return cachedKeywordParameters.get(preferenceStore, project);
    }

    public void setSpecialWords(Map<String, String> keywordParameters) {
        cachedKeywordParameters.set(preferenceStore, project, keywordParameters);
    }

    public void initializeDefaultPreferences() {

        preferenceStore.setDefault(PARAMETER_SPACING_STYLE, getDefaultParameterSpacingStyle().name());
        preferenceStore.setDefault(USE_CONST_KEYWORD, getDefaultUseConstKeyword());
        preferenceStore.setDefault(DELIMITER_BEFORE_PARAMETER, getDefaultDelimiterBeforeParameter());
        preferenceStore.setDefault(ALIGN_SUB_FIELDS, getDefaultAlignSubFields());
        preferenceStore.setDefault(BREAK_BETWEEN_CASE_CHANGE, getDefaultBreakBetweenCaseChange());
        preferenceStore.setDefault(BREAK_BEFORE_KEYWORD, getDefaultBreakBeforeKeyword());
        preferenceStore.setDefault(SORT_CONST_VALUE_TO_END, getDefaultSortConstValueToEnd());
        preferenceStore.setDefault(REPLACE_PI_NAME, getDefaultReplacePiName());
        preferenceStore.setDefault(REMOVE_END_PROC_NAME, getDefaultRemoveEndProcName());
        preferenceStore.setDefault(UNINDENT_COMPILER_DIRECTIVES, getDefaultUnindentCompilerDirectives());
        preferenceStore.setDefault(REMOVE_EMPTY_COMMENT_LINES, getDefaultRemoveEmptyCommentLines());
        preferenceStore.setDefault(REMOVE_EMPTY_LINES_BEFORE_DCL_PI, getDefaultRemoveEmptyLinesBeforeDclPi());
        preferenceStore.setDefault(CONDITION_PARENTHESES, getDefaultConditionParentheses().name());
        preferenceStore.setDefault(FORMAT_OPERATION_CODES_AND_BUILT_IN_FUNCTIONS, getDefaultFormatOperationCodesAndBuiltInFunctions());
        preferenceStore.setDefault(FORMAT_SPECIAL_WORDS_OF_CALCULATIONS, getDefaultFormatSpecialWordsOfCalculations());
        preferenceStore.setDefault(EXECUTE_IBM_FORMATTER, true);
        preferenceStore.setDefault(FORMAT_DECLARATIONS, getDefaultFormatDeclarations());
        preferenceStore.setDefault(CALCULATION_FORMATTER, getDefaultCalculationFormatter().name());
        preferenceStore.setDefault(FORMAT_ON_SAVE, getDefaultFormatOnSave());
        preferenceStore.setDefault(USER_KEY_ACTIONS, getDefaultUserKeyActions());
        preferenceStore.setDefault(DATA_TYPES, getDefaultDataTypesAsString());
        preferenceStore.setDefault(DECLARATION_TYPES, getDefaultDeclarationTypesAsString());
        preferenceStore.setDefault(KEYWORDS, getDefaultKeywordsAsString());
        preferenceStore.setDefault(SPECIAL_WORDS, getDefaultSpecialWordsAsString());
        preferenceStore.setDefault(OPERATION_CODES, KeywordUtils.keywordsToString(getDefaultOperationCodes()));
        preferenceStore.setDefault(BUILT_IN_FUNCTIONS, KeywordUtils.keywordsToString(getDefaultBuiltInFunctions()));
        preferenceStore.setDefault(MAX_NAME_LENGTH, getDefaultMaxNameLength());
        preferenceStore.setDefault(MIN_NAME_LENGTH, getDefaultMinLiteralLength());
        preferenceStore.setDefault(DEFAULT_FORMATTER_SOURCE, getDefaultPluginFormatterSource());
        preferenceStore.setDefault(CUSTOM_FORMATTER_SOURCE, getDefaultCustomFormatterSource());
        preferenceStore.setDefault(CUSTOM_PREVIEW_CONTENT, getDefaultCustomPreviewContent());
        preferenceStore.setDefault(FORMATTER_PREVIEW_VERTICAL_RULER_COLUMN, getDefaultFormatterPreviewVerticalRulerColumn());

        if (PreferenceStoreProvider.isTestMode()) {
            ibmPreferenceStore.setDefault(IBM_INDENT, 2);
            ibmPreferenceStore.setDefault(IBM_START_COLUMN, 1);
            ibmPreferenceStore.setDefault(IBM_END_COLUMN, IBM_END_COLUMN_MAX);
            ibmPreferenceStore.setDefault(IBM_SELECT_INDENT, 0);
            ibmPreferenceStore.setDefault(IBM_PRESERVE_RELATIVE_INDENT, true);

            ibmPreferenceStore.setDefault(IBM_SQL_FORMATTING, false);
            ibmPreferenceStore.setDefault(IBM_SQL_INDENT, 2);
            ibmPreferenceStore.setDefault(IBM_SQL_BREAK_ON_COMMA, 0);
            ibmPreferenceStore.setDefault(IBM_SQL_BREAK_ON_AND_OR, 0);
            // Like RDi: IBM_SQL_COLUMN_80 has no default value.
            ibmPreferenceStore.setDefault(IBM_SQL_ENHANCED_FORMATTER, true);
            ibmPreferenceStore.setDefault(IBM_SQL_UPPERCASING, false);
            ibmPreferenceStore.setDefault(IBM_SQL_CASING_STYLE, 0);
            ibmPreferenceStore.setDefault(IBM_SQL_KEYWORD_CASING, 0);
            ibmPreferenceStore.setDefault(IBM_SQL_IDENTIFIER_CASING, 0);

            ibmPreferenceStore.setDefault(IBM_KEYWORD_CASING_STYLE, "endxx");
        }
    }

    public KeywordCasingStyle getDefaultKeywordCasingStyle() {
        return DEFAULT_KEYWORD_CASING_STYLE;
    }

    public ParameterSpacingStyle getDefaultParameterSpacingStyle() {
        return DEFAULT_PARAMETER_SPACING_STYLE;
    }

    public boolean getDefaultUseConstKeyword() {
        return DEFAULT_USE_CONST_KEYWORD;
    }

    public boolean getDefaultDelimiterBeforeParameter() {
        return DEFAULT_DELIMITER_BEFORE_PARAMETER;
    }

    public boolean getDefaultAlignSubFields() {
        return DEFAULT_ALIGN_SUB_FIELDS;
    }

    public boolean getDefaultBreakBetweenCaseChange() {
        return DEFAULT_BREAK_BETWEEN_CASE_CHANGE;
    }

    public boolean getDefaultBreakBeforeKeyword() {
        return DEFAULT_BREAK_BEFORE_KEYWORD;
    }

    public boolean getDefaultSortConstValueToEnd() {
        return DEFAULT_SORT_CONST_VALUE_TO_END;
    }

    public boolean getDefaultReplacePiName() {
        return DEFAULT_REPLACE_PI_NAME;
    }

    public boolean getDefaultRemoveEndProcName() {
        return DEFAULT_REMOVE_END_PROC_NAME;
    }

    public boolean getDefaultUnindentCompilerDirectives() {
        return DEFAULT_UNINDENT_COMPILER_DIRECTIVES;
    }

    public boolean getDefaultRemoveEmptyCommentLines() {
        return DEFAULT_REMOVE_EMPTY_COMMENT_LINES;
    }

    public boolean getDefaultFormatDeclarations() {
        return DEFAULT_FORMAT_DECLARATIONS;
    }

    public CalculationFormatter getDefaultCalculationFormatter() {
        return DEFAULT_CALCULATION_FORMATTER;
    }

    public boolean getDefaultFormatOnSave() {
        return DEFAULT_FORMAT_ON_SAVE;
    }

    public int getDefaultMaxNameLength() {
        return DEFAULT_MAX_NAME_LENGTH;
    }

    public int getDefaultMinLiteralLength() {
        return DEFAULT_MIN_NAME_LENGTH;
    }

    public String getDefaultPluginFormatterSource() {
        String defaultPreviewSource = ResourceUtils.loadFromStringResource(DEFAULT_PLUGIN_FORMATTER_SOURCE);
        return defaultPreviewSource;
    }

    public String getDefaultCustomFormatterSource() {
        return DEFAULT_CUSTOM_FORMATTER_SOURCE;
    }

    public boolean getDefaultCustomPreviewContent() {
        return DEFAULT_CUSTOM_PREVIEW_CONTENT;
    }

    public int getDefaultFormatterPreviewVerticalRulerColumn() {
        return DEFAULT_FORMATTER_PREVIEW_VERTICAL_RULER_COLUMN;
    }

    public String getDefaultUserKeyActions() {
        return MenuExtension.getInitialUserKeyActions();
    }

    public Map<String, String> getDefaultDataTypes() {
        return KeywordUtils.getDefaultDataTypes();
    }

    public Map<String, String> getDefaultDeclarationTypes() {
        return KeywordUtils.getDefaultDeclarationTypes();
    }

    public Map<String, String> getDefaultKeywords() {
        return KeywordUtils.getDefaultKeywords();
    }

    public Map<String, String> getDefaultSpecialWords() {
        return KeywordUtils.getDefaultSpecialWords();
    }

    private String getDefaultDataTypesAsString() {
        return KeywordUtils.dataTypesToString(getDefaultDataTypes());
    }

    private String getDefaultDeclarationTypesAsString() {
        return KeywordUtils.declarationTypesToString(getDefaultDeclarationTypes());
    }

    private String getDefaultKeywordsAsString() {
        return KeywordUtils.keywordsToString(getDefaultKeywords());
    }

    private String getDefaultSpecialWordsAsString() {
        return KeywordUtils.keywordsToString(getDefaultSpecialWords());
    }
}
