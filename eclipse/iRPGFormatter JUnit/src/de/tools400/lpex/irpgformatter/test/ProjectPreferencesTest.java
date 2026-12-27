/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

import org.junit.Before;
import org.junit.Test;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatter;
import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.input.TextLinesInput;
import de.tools400.lpex.irpgformatter.preferences.CalculationFormatter;
import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;
import de.tools400.lpex.irpgformatter.preferences.KeywordCasingStyle;
import de.tools400.lpex.irpgformatter.preferences.PreferenceStoreProvider;
import de.tools400.lpex.irpgformatter.preferences.Preferences;
import de.tools400.lpex.irpgformatter.preferences.SqlBreakStyle;
import de.tools400.lpex.irpgformatter.preferences.SqlCasingStyle;

/**
 * Unit tests for the project specific settings: the preferences of a project
 * are independent of the preferences of the workspace, and the formatter uses
 * the preferences, it is created with.
 */
public class ProjectPreferencesTest extends AbstractTestCase {

    /*
     * The IBM settings by their keys in the preferences of IBM.
     */
    private static final String START_COLUMN = "RPGLE.FORMATTING.start";
    private static final String END_COLUMN = "RPGLE.FORMATTING.end";
    private static final String INDENT = "RPGLE.FORMATTING.length";
    private static final String SELECT_INDENT = "RPGLE.FORMATTING.select";
    private static final String PRESERVE_RELATIVE_INDENT = "RPGLE.FORMATTING.multiple";
    private static final String SQL_FORMATTING = "SQLRPGLE.FORMATTING.base";
    private static final String SQL_INDENT = "SQLRPGLE.INDENT.S1_Blanks";
    private static final String SQL_BREAK_ON_COMMA = "SQLRPGLE.FORMATTING.onComma";
    private static final String SQL_BREAK_ON_AND_OR = "SQLRPGLE.FORMATTING.onAndOr";
    private static final String SQL_COLUMN_80 = "SQLRPGLE.FORMATTING.column80";
    private static final String SQL_ENHANCED_FORMATTER = "SQLRPGLE.FORMATTING.AcsSQLFormatter";
    private static final String SQL_UPPERCASING = "SQLRPGLE.UPPERCASING.base";
    private static final String SQL_CASING_STYLE = "SQLRPGLE.UPPERCASING.base.value";
    private static final String SQL_KEYWORD_CASING = "SQLRPGLE.UPPERCASING.keywords";
    private static final String SQL_IDENTIFIER_CASING = "SQLRPGLE.UPPERCASING.identifiers";
    private static final String KEYWORD_CASING_STYLE = "com.ibm.etools.iseries.edit.preferences.parser.ilerpg.enter.autoclosecontrol.autoclosecontrolvalue";

    /**
     * The setters of the settings, that only the workspace has: a project uses
     * the preview of the workspace. Every other setter must write a setting of
     * <code>PROJECT_SETTINGS</code> of {@link Preferences}, see
     * {@link #removeProjectSpecificSettings_removesEverySetting()}.
     */
    private static final Set<String> SETTERS_OF_WORKSPACE = new HashSet<>(
        Arrays.asList("setDefaultFormatterSource", "setCustomFormatterSource", "setCustomPreviewContent", "setFormatterPreviewVerticalRulerColumn"));

    private Preferences workspace;
    private Preferences project;

    @Override
    @Before
    public void setUp() {
        super.setUp();

        workspace = Preferences.getInstance();
        project = PreferenceStoreProvider.createTestProjectPreferences();
    }

    // --- Switch ---

    @Test
    public void project_withoutSettings_isNotProjectSpecific() {
        assertFalse(project.isProjectSpecificSettings());
    }

    @Test
    public void workspace_isNotProjectSpecific() {
        assertFalse(workspace.isProjectSpecificSettings());
    }

    @Test
    public void setProjectSpecificSettings_makesProjectSpecific() {

        project.setProjectSpecificSettings();

        assertTrue(project.isProjectSpecificSettings());
        assertFalse(workspace.isProjectSpecificSettings());
    }

    @Test
    public void removeProjectSpecificSettings_restoresDefaults() {

        project.setProjectSpecificSettings();
        project.setUseConstKeyword(true);
        project.setMaxNameLength(80);
        project.setCalculationFormatter(CalculationFormatter.OFF);

        project.removeProjectSpecificSettings();

        assertFalse(project.isProjectSpecificSettings());
        assertEquals(project.getDefaultUseConstKeyword(), project.isUseConstKeyword());
        assertEquals(project.getDefaultMaxNameLength(), project.getMaxNameLength());
        assertEquals(project.getDefaultCalculationFormatter(), project.getCalculationFormatter());
    }

    /**
     * Calls every setter of the preferences of a project: after
     * <code>removeProjectSpecificSettings()</code> every getter returns the
     * value of a project without settings again. A setting, that is missing in
     * <code>PROJECT_SETTINGS</code> of {@link Preferences}, would stay in the
     * file of the project.
     */
    @Test
    public void removeProjectSpecificSettings_removesEverySetting() throws Exception {

        Map<String, Object> withoutSettings = getValues(PreferenceStoreProvider.createTestProjectPreferences());

        int count = 0;
        for (Method setter : Preferences.class.getMethods()) {
            if (!isSetter(setter) || SETTERS_OF_WORKSPACE.contains(setter.getName())) {
                continue;
            }

            Preferences preferences = PreferenceStoreProvider.createTestProjectPreferences();
            preferences.setProjectSpecificSettings();
            setOtherValue(preferences, setter);

            preferences.removeProjectSpecificSettings();

            assertEquals(setter.getName(), Collections.emptyMap(), getDifferences(withoutSettings, getValues(preferences)));
            count++;
        }

        assertTrue("Only " + count + " setters tested", count >= 26);
    }

    // --- Independent values ---

    @Test
    public void project_hasDefaultValues() {

        assertEquals(workspace.getDefaultMaxNameLength(), project.getMaxNameLength());
        assertEquals(workspace.getDefaultCalculationFormatter(), project.getCalculationFormatter());
        assertEquals(workspace.getDefaultKeywords(), project.getKeywords());
    }

    @Test
    public void projectValue_doesNotChangeWorkspace() {

        project.setUseConstKeyword(true);
        project.setMaxNameLength(80);

        assertTrue(project.isUseConstKeyword());
        assertEquals(80, project.getMaxNameLength());
        assertFalse(workspace.isUseConstKeyword());
        assertEquals(workspace.getDefaultMaxNameLength(), workspace.getMaxNameLength());
    }

    @Test
    public void workspaceValue_doesNotChangeProject() {

        workspace.setRemoveEndProcName(false);

        assertFalse(workspace.isRemoveEndProcName());
        assertTrue(project.isRemoveEndProcName());
    }

    // --- Word lists ---

    @Test
    public void isProject() {
        assertTrue(project.isProject());
        assertFalse(workspace.isProject());
    }

    @Test
    public void project_withoutChanges_hasDefaultWordLists() {

        project.getKeywords();
        project.getDataTypes();

        workspace.setDataTypes(singleKeyword("CHAR", "CHAR"));
        workspace.setDeclarationTypes(singleKeyword("DCL-S", "Dcl-S"));
        workspace.setKeywords(singleKeyword("INZ", "InZ"));
        workspace.setSpecialWords(singleKeyword("*NOPASS", "*NoPass"));
        workspace.setOperationCodes(singleKeyword("SETLL", "SetLL"));
        workspace.setBuiltInFunctions(singleKeyword("%SUBDT", "%SubDt"));

        assertEquals(project.getDefaultDataTypes(), project.getDataTypes());
        assertEquals(project.getDefaultDeclarationTypes(), project.getDeclarationTypes());
        assertEquals(project.getDefaultKeywords(), project.getKeywords());
        assertEquals(project.getDefaultSpecialWords(), project.getSpecialWords());
        assertEquals(project.getDefaultOperationCodes(), project.getOperationCodes());
        assertEquals(project.getDefaultBuiltInFunctions(), project.getBuiltInFunctions());
    }

    /**
     * The file of the project contains only the changes of a word list, with
     * the same line separator on every system. An original, that is missing in
     * the list, cannot be removed: it keeps its default spelling.
     */
    @Test
    public void setKeywords_ofProject_storesOnlyChanges() {

        Map<String, String> keywords = new LinkedHashMap<>(project.getKeywords());
        keywords.put("LIKEDS", "lIkEdS");
        keywords.put("MYWORD", "MyWord");
        keywords.remove("OPDESC");

        project.setKeywords(keywords);

        keywords.put("OPDESC", project.getDefaultKeywords().get("OPDESC"));
        assertEquals(keywords, project.getKeywords());
        assertEquals("LIKEDS=lIkEdS\nMYWORD=MyWord\n", project.getProjectSettingValues().get("keywordChanges"));
        assertEquals(workspace.getDefaultKeywords(), workspace.getKeywords());
    }

    @Test
    public void setKeywords_ofProject_withDefaultList_removesChanges() {

        project.setKeywords(withDefaults(project.getDefaultKeywords(), "INZ", "InZ"));
        project.setKeywords(project.getDefaultKeywords());

        assertNull(project.getProjectSettingValues().get("keywordChanges"));
        assertEquals(project.getDefaultKeywords(), project.getKeywords());
    }

    /**
     * "Use Default List" empties the changes completely: also the removal of an
     * original by version 2.3 or 2.4 and a spelling, that is the default
     * spelling of this version.
     */
    @Test
    public void setKeywords_ofProject_withDefaultList_removesChangesOfFormerVersion() {

        Map<String, String> file = new LinkedHashMap<>();
        file.put("keywordChanges", "LIKEDS=\nNOMAIN=NoMain\n");
        Preferences former = PreferenceStoreProvider.createTestProjectPreferences(file);

        former.setKeywords(former.getDefaultKeywords());

        assertNull(former.getProjectSettingValues().get("keywordChanges"));
    }

    /**
     * Every word list has its own changes.
     */
    @Test
    public void setWordLists_ofProject_storesEveryList() {

        project.setDataTypes(singleKeyword("CHAR", "CHAR"));
        project.setDeclarationTypes(singleKeyword("DCL-S", "dcl-S"));
        project.setKeywords(singleKeyword("INZ", "inZ"));
        project.setSpecialWords(singleKeyword("*NOPASS", "*NOPASS"));
        project.setOperationCodes(singleKeyword("SETLL", "SETLL"));
        project.setBuiltInFunctions(singleKeyword("%SUBDT", "%SUBDT"));

        assertEquals(withDefaults(project.getDefaultDataTypes(), "CHAR", "CHAR"), project.getDataTypes());
        assertEquals(withDefaults(project.getDefaultDeclarationTypes(), "DCL-S", "dcl-S"), project.getDeclarationTypes());
        assertEquals(withDefaults(project.getDefaultKeywords(), "INZ", "inZ"), project.getKeywords());
        assertEquals(withDefaults(project.getDefaultSpecialWords(), "*NOPASS", "*NOPASS"), project.getSpecialWords());
        assertEquals(withDefaults(project.getDefaultOperationCodes(), "SETLL", "SETLL"), project.getOperationCodes());
        assertEquals(withDefaults(project.getDefaultBuiltInFunctions(), "%SUBDT", "%SUBDT"), project.getBuiltInFunctions());
    }

    // --- File of the project ---

    /**
     * The file contains every setting, also with its default value: otherwise
     * the result would change, when a later version has another default value.
     */
    @Test
    public void setters_ofProject_storeDefaultValues() {

        project.setProjectSpecificSettings();
        project.setMaxNameLength(project.getDefaultMaxNameLength());
        project.setUseConstKeyword(project.getDefaultUseConstKeyword());
        project.setCalculationFormatter(project.getDefaultCalculationFormatter());

        assertDefaultValuesStored(project.getProjectSettingValues());
    }

    /**
     * The settings are restored completely, if the file could not be saved.
     */
    @Test
    public void setProjectSettingValues_storesDefaultValues() {

        project.setMaxNameLength(project.getDefaultMaxNameLength());
        project.setUseConstKeyword(project.getDefaultUseConstKeyword());
        project.setCalculationFormatter(project.getDefaultCalculationFormatter());
        Map<String, String> values = project.getProjectSettingValues();

        project.removeProjectSpecificSettings();
        project.setProjectSettingValues(values);

        assertDefaultValuesStored(project.getProjectSettingValues());
    }

    private static void assertDefaultValuesStored(Map<String, String> values) {
        assertEquals("60", values.get("maxNameLength"));
        assertEquals("false", values.get("useConstKeyword"));
        assertEquals("IRPG_FORMATTER", values.get("formatCalculations"));
    }

    @Test
    public void getCalculationFormatters_ofProject_hasNoIbmFormatter() {

        assertEquals(3, workspace.getCalculationFormatters().length);
        assertEquals(Arrays.asList(CalculationFormatter.OFF.getDisplayName(), CalculationFormatter.IRPG_FORMATTER.getDisplayName()),
            Arrays.asList(project.getCalculationFormatters()));
    }

    // --- Formatter ---

    @Test
    public void formatterConfig_ofProject_hasValuesOfProject() {

        project.setUseConstKeyword(true);
        project.setRemoveEndProcName(false);

        FormatterConfig projectConfig = FormatterConfig.fromPreferences(project);
        FormatterConfig workspaceConfig = FormatterConfig.fromPreferences(workspace);

        assertTrue(projectConfig.isUseConstKeyword());
        assertFalse(projectConfig.isRemoveEndProcName());
        assertFalse(workspaceConfig.isUseConstKeyword());
        assertTrue(workspaceConfig.isRemoveEndProcName());
    }

    @Test
    public void formatterConfig_ofProjectWithIbmSettings_hasIbmSettingsOfProject() {

        project.setIbmSettingValues(createIbmSettingsOfProject());

        FormatterConfig config = FormatterConfig.fromPreferences(project);

        assertEquals(8, config.getStartColumn());
        assertEquals(100, config.getMaxLineWidth());
        assertEquals(4, config.getIndent());
        assertEquals(3, config.getSelectIndent());
        assertFalse(config.isPreserveRelativeIndentOfContinuedLines());
        assertTrue(config.isFormatEmbeddedSql());
        assertEquals(5, config.getSqlIndent());
        assertEquals(SqlBreakStyle.BEFORE, config.getSqlBreakOnComma());
        assertEquals(SqlBreakStyle.NONE, config.getSqlBreakOnAndOr());
        assertEquals(SqlCasingStyle.INITIAL, config.getSqlKeywordCasingStyle());
        assertEquals(SqlCasingStyle.LOWER, config.getSqlIdentifierCasingStyle());
        assertEquals(KeywordCasingStyle.UPPER_CAMEL, config.getKeywordCasingStyle());
    }

    @Test
    public void formatterConfig_hasStartColumn() {

        PreferenceStoreProvider.setIbmTestValue(START_COLUMN, "8");

        assertEquals(8, FormatterConfig.fromPreferences(workspace).getStartColumn());
    }

    /**
     * The preview of the preference page shows the IBM settings of the page,
     * e.g. those of a project, that are not saved yet.
     */
    @Test
    public void formatterConfig_setIbmSettings_replacesOnlyIbmSettings() {

        workspace.setUseConstKeyword(true);
        FormatterConfig config = FormatterConfig.fromPreferences(workspace);

        config.setIbmSettings(Preferences.forIbmSettingValues(createIbmSettingsOfProject()));

        assertEquals(8, config.getStartColumn());
        assertEquals(100, config.getMaxLineWidth());
        assertEquals(4, config.getIndent());
        assertEquals(SqlCasingStyle.INITIAL, config.getSqlKeywordCasingStyle());
        assertEquals(KeywordCasingStyle.UPPER_CAMEL, config.getKeywordCasingStyle());
        assertTrue(config.isUseConstKeyword());
    }

    @Test
    public void format_withProjectPreferences_usesProjectSettings() throws RpgleFormatterException {

        project.setRemoveEndProcName(false);

        String[] source = { "dcl-proc Foo;", "end-proc Foo;" };

        String[] projectResult = format(project, source);
        String[] workspaceResult = format(workspace, source);

        assertEquals("end-proc Foo;", projectResult[1].trim());
        assertEquals("end-proc;", workspaceResult[1].trim());
    }

    /**
     * The indentation, the start column and the keyword casing style of a
     * project apply, when its sources are formatted.
     */
    @Test
    public void format_withIbmSettingsOfProject_usesIbmSettingsOfProject() throws RpgleFormatterException {

        project.setIbmSettingValues(workspace.getIbmSettingValues());
        project.setIbmSettingValues(settings(INDENT, "4", START_COLUMN, "3", KEYWORD_CASING_STYLE, "ENDXX"));

        String[] source = { "dcl-proc Foo;", "dcl-s x int(10);", "end-proc;" };

        String[] projectResult = formatAtStartColumn(project, source);
        String[] workspaceResult = formatAtStartColumn(workspace, source);

        assertEquals("  DCL-PROC Foo;", projectResult[0]);
        assertEquals("      DCL-S x INT(10);", projectResult[1]);
        assertEquals("dcl-proc Foo;", workspaceResult[0]);
        assertEquals("  dcl-s x int(10);", workspaceResult[1]);
    }

    // --- IBM settings ---

    @Test
    public void getIbmSettingNames_returnsTheIbmSettingsInTheOrderOfThePage() {

        assertEquals(Arrays.asList(START_COLUMN, END_COLUMN, INDENT, SELECT_INDENT, PRESERVE_RELATIVE_INDENT, SQL_FORMATTING, SQL_INDENT,
            SQL_BREAK_ON_COMMA, SQL_BREAK_ON_AND_OR, SQL_COLUMN_80, SQL_ENHANCED_FORMATTER, SQL_UPPERCASING, SQL_CASING_STYLE, SQL_KEYWORD_CASING,
            SQL_IDENTIFIER_CASING, KEYWORD_CASING_STYLE), Preferences.getIbmSettingNames());
    }

    @Test
    public void getIbmSettingValues_returnsAllIbmSettingsAsText() {

        Map<String, String> values = workspace.getIbmSettingValues();

        assertEquals(Preferences.getIbmSettingNames(), new ArrayList<>(values.keySet()));
        assertEquals("1", values.get(START_COLUMN));
        assertEquals("*MAX", values.get(END_COLUMN));
        assertEquals("2", values.get(INDENT));
        assertEquals("true", values.get(PRESERVE_RELATIVE_INDENT));
        assertEquals("true", values.get(SQL_ENHANCED_FORMATTER));
        assertEquals("endxx", values.get(KEYWORD_CASING_STYLE));
    }

    /**
     * RDi has no default value for the text beyond column 80. The value must
     * not be empty, because the import of a profile rejects an empty value.
     */
    @Test
    public void getIbmSettingValues_returnsFalseForBooleanWithoutDefaultValue() {

        assertEquals("false", workspace.getIbmSettingValues().get(SQL_COLUMN_80));

        PreferenceStoreProvider.setIbmTestValue(SQL_COLUMN_80, "true");

        assertEquals("true", workspace.getIbmSettingValues().get(SQL_COLUMN_80));
    }

    /**
     * The settings of RDi are always complete.
     */
    @Test
    public void getInvalidIbmSetting_ofWorkspace_isNull() {
        assertNull(workspace.getInvalidIbmSetting());
    }

    /**
     * The file of a project of version 2.2.0 has no IBM settings. They must not
     * be taken from RDi, because the result would depend on the RDi.
     */
    @Test
    public void getInvalidIbmSetting_ofFormerProject_returnsFirstSetting() {

        Preferences former = PreferenceStoreProvider
            .createTestProjectPreferences(settings("projectSpecificSettings", "true", "removeEndProcName", "false"));

        assertTrue(former.isProjectSpecificSettings());
        assertFalse(former.isRemoveEndProcName());
        assertEquals(START_COLUMN, former.getInvalidIbmSetting());
        assertEquals(Collections.emptyMap(), former.getValidIbmSettingValues());
    }

    @Test
    public void getInvalidIbmSetting_ofCompleteProject_isNull() {

        project.setIbmSettingValues(createIbmSettingsOfProject());

        assertNull(project.getInvalidIbmSetting());
    }

    /**
     * The page of the project creates a configuration for the preview: it must
     * open with an invalid end column, because the user repairs it there.
     */
    @Test
    public void formatterConfig_ofProjectWithInvalidEndColumn_isCreated() {

        Map<String, String> file = createIbmSettingsOfProject();
        file.put(END_COLUMN, "10x");
        Preferences invalid = PreferenceStoreProvider.createTestProjectPreferences(file);

        FormatterConfig.fromPreferences(invalid);

        assertEquals(END_COLUMN, invalid.getInvalidIbmSetting());
    }

    /**
     * An invalid value of a setting of iRPGFormatter would be read as 0 or
     * <code>false</code>: the sources are not formatted, and the page shows the
     * default value.
     */
    @Test
    public void validate_findsInvalidSettingOfFormatter() {

        assertInvalid("maxNameLength", "6x");
        assertInvalid("alignSubFields", "tru");
        assertInvalid("conditionParentheses", "YES");
        assertInvalid("parameterSpacingStyle", "");
        assertInvalid("formatCalculations", "IBM");
    }

    /**
     * The fields of the page would show another number.
     */
    @Test
    public void validate_findsNumberOutOfRange() {

        String[][] numbers = { { "maxNameLength", "50" }, { "maxNameLength", "101" }, { "minNameLength", "0" }, { "minNameLength", "51" } };

        for (String[] number : numbers) {
            Map<String, String> file = createIbmSettingsOfProject();
            file.put(number[0], number[1]);
            String message = PreferenceStoreProvider.createTestProjectPreferences(file).validate();
            assertNotNull(number[0] + "=" + number[1], message);
            assertTrue(message, message.contains(number[0]));
        }
    }

    /**
     * An invalid switch, e.g. with a blank at the end of the line, must not
     * disable the settings of the project: the settings of the workspace would
     * apply without a message.
     */
    @Test
    public void validate_findsInvalidSwitch() {

        assertInvalid("projectSpecificSettings", "true ");
        assertInvalid("projectSpecificSettings", "tru");

        Preferences invalid = PreferenceStoreProvider.createTestProjectPreferences(settings("projectSpecificSettings", "true "));
        assertTrue(invalid.isProjectSpecificSettings());

        Preferences disabled = PreferenceStoreProvider.createTestProjectPreferences(settings("projectSpecificSettings", "false"));
        assertFalse(disabled.isProjectSpecificSettings());
    }

    private void assertInvalid(String name, String value) {

        Map<String, String> file = createIbmSettingsOfProject();
        file.put(name, value);
        Preferences invalid = PreferenceStoreProvider.createTestProjectPreferences(file);

        assertNotNull(name, invalid.validate());
        assertTrue(invalid.validate(), invalid.validate().contains(name));
        assertEquals(workspace.getDefaultMaxNameLength(), invalid.getMaxNameLength());
        assertEquals(workspace.getDefaultAlignSubFields(), invalid.isAlignSubFields());
        assertEquals(workspace.getDefaultConditionParentheses(), invalid.getConditionParentheses());
        assertEquals(workspace.getDefaultParameterSpacingStyle(), invalid.getParameterSpacingStyle());
        assertEquals(workspace.getDefaultCalculationFormatter(), invalid.getCalculationFormatter());
    }

    /**
     * Every setting, that the page of a project stores, is valid.
     */
    @Test
    public void validate_ofStoredSettings_isNull() throws Exception {

        project.setIbmSettingValues(createIbmSettingsOfProject());
        for (Method setter : Preferences.class.getMethods()) {
            if (isSetter(setter) && !SETTERS_OF_WORKSPACE.contains(setter.getName())) {
                setOtherValue(project, setter);
                assertNull(setter.getName(), project.validate());
            }
        }
    }

    @Test
    public void validate_returnsMessageWithNameOfSetting() {

        assertTrue(project.validate(), project.validate().contains(START_COLUMN));
        assertNull(workspace.validate());

        project.setIbmSettingValues(createIbmSettingsOfProject());

        assertNull(project.validate());
    }

    /**
     * Every IBM setting, that iRPGFormatter uses, is required.
     */
    @Test
    public void getInvalidIbmSetting_findsEveryMissingSetting() {

        for (String name : Preferences.getIbmSettingNamesOfProject()) {
            Map<String, String> file = createIbmSettingsOfProject();
            file.remove(name);
            assertEquals(name, PreferenceStoreProvider.createTestProjectPreferences(file).getInvalidIbmSetting());
        }
    }

    /**
     * An invalid number would be read as 0, e.g. after a merge of the file.
     */
    @Test
    public void getInvalidIbmSetting_findsInvalidValue() {

        Map<String, String> file = createIbmSettingsOfProject();
        file.put(INDENT, "2x");
        Preferences invalid = PreferenceStoreProvider.createTestProjectPreferences(file);

        assertEquals(INDENT, invalid.getInvalidIbmSetting());
        assertFalse(invalid.getValidIbmSettingValues().containsKey(INDENT));
        assertEquals("100", invalid.getValidIbmSettingValues().get(END_COLUMN));
    }

    @Test
    public void project_withIbmSettings_hasIbmSettingsOfProject() {

        project.setIbmSettingValues(createIbmSettingsOfProject());

        assertEquals(ofProject(createIbmSettingsOfProject()), project.getIbmSettingValues());
        assertEquals(8, project.getStartColumn());
        assertEquals(100, project.getEndColumn());
        assertEquals("100", project.getEndColumnAsText());
        assertEquals(4, project.getIndent());
        assertEquals(3, project.getSelectIndent());
        assertFalse(project.isPreserveRelativeIndentOfContinuedLines());
        assertTrue(project.isFormatEmbeddedSql());
        assertEquals(5, project.getSqlIndent());
        assertEquals(SqlBreakStyle.BEFORE, project.getSqlBreakOnComma());
        assertEquals(SqlBreakStyle.NONE, project.getSqlBreakOnAndOr());
        assertTrue(project.isSqlUppercasing());
        assertEquals(SqlCasingStyle.INITIAL, project.getSqlKeywordCasingStyle());
        assertEquals(SqlCasingStyle.LOWER, project.getSqlIdentifierCasingStyle());
        assertEquals(KeywordCasingStyle.UPPER_CAMEL, project.getKeywordCasingStyle());
    }

    /**
     * A project does not have the settings, that only RDi uses: a profile of
     * the project must not change them in RDi. They are removed from the file.
     */
    @Test
    public void project_hasNoIbmSettingsUsedByRdiOnly() {

        Preferences former = PreferenceStoreProvider.createTestProjectPreferences(createIbmSettingsOfProject());

        assertFalse(former.getIbmSettingValues().containsKey(SQL_COLUMN_80));
        assertFalse(former.getIbmSettingValues().containsKey(SQL_ENHANCED_FORMATTER));

        former.setIbmSettingValues(former.getIbmSettingValues());

        assertNull(former.getProjectSettingValues().get(SQL_COLUMN_80));
        assertNull(former.getProjectSettingValues().get(SQL_ENHANCED_FORMATTER));
        assertEquals("100", former.getProjectSettingValues().get(END_COLUMN));
    }

    @Test
    public void project_withIbmSettings_doesNotChangeRdi() {

        project.setIbmSettingValues(createIbmSettingsOfProject());

        assertEquals(1, workspace.getStartColumn());
        assertEquals(Integer.MAX_VALUE, workspace.getEndColumn());
        assertEquals(2, workspace.getIndent());
        assertEquals(KeywordCasingStyle.LOWERCASE, workspace.getKeywordCasingStyle());
    }

    @Test
    public void project_withIbmSettings_ignoresChangesOfRdi() {

        project.setIbmSettingValues(createIbmSettingsOfProject());

        PreferenceStoreProvider.setIbmTestValue(INDENT, "6");

        assertEquals(4, project.getIndent());
    }

    /**
     * A value, that equals the default value of its type, stays in the file of
     * the project. The preferences of Eclipse would remove it, if it were
     * stored as a number or as a boolean, because the project has no default
     * values of the IBM settings, and then the project would be incomplete.
     */
    @Test
    public void project_keepsIbmSettingWithDefaultValueOfItsType() {

        PreferenceStoreProvider.setIbmTestValue(SELECT_INDENT, "2");
        PreferenceStoreProvider.setIbmTestValue(SQL_FORMATTING, "true");

        project.setIbmSettingValues(settings(SELECT_INDENT, "0", SQL_FORMATTING, "false"));

        assertEquals(0, project.getSelectIndent());
        assertFalse(project.isFormatEmbeddedSql());
        assertEquals("0", project.getProjectSettingValues().get(SELECT_INDENT));
        assertEquals("false", project.getProjectSettingValues().get(SQL_FORMATTING));
    }

    @Test
    public void setIbmSettingValues_keepsMissingIbmSettings() {

        project.setIbmSettingValues(createIbmSettingsOfProject());
        project.setIbmSettingValues(settings(INDENT, "6"));

        assertEquals(6, project.getIndent());
        assertEquals(100, project.getEndColumn());
    }

    /**
     * The IBM settings of the workspace are the settings of RDi.
     */
    @Test
    public void setIbmSettingValues_ofWorkspace_changesSettingsOfRdi() {

        workspace.setIbmSettingValues(settings(INDENT, "5", KEYWORD_CASING_STYLE, "ENDXX"));

        assertEquals(5, workspace.getIndent());
        assertEquals(KeywordCasingStyle.UPPERCASE, workspace.getKeywordCasingStyle());
    }

    @Test
    public void removeProjectSpecificSettings_removesIbmSettings() {

        project.setProjectSpecificSettings();
        project.setIbmSettingValues(createIbmSettingsOfProject());

        project.removeProjectSpecificSettings();

        assertEquals(Collections.emptyMap(), project.getValidIbmSettingValues());
    }

    /**
     * The settings of the project are restored, if its file could not be saved.
     */
    @Test
    public void setProjectSettingValues_restoresIbmSettings() {

        project.setProjectSpecificSettings();
        project.setIbmSettingValues(createIbmSettingsOfProject());
        Map<String, String> values = project.getProjectSettingValues();

        project.removeProjectSpecificSettings();
        project.setProjectSettingValues(values);

        assertEquals(ofProject(createIbmSettingsOfProject()), project.getIbmSettingValues());
    }

    @Test
    public void forIbmSettingValues_hasTheGivenIbmSettings() {

        Preferences values = Preferences.forIbmSettingValues(createIbmSettingsOfProject());

        assertEquals(createIbmSettingsOfProject(), values.getIbmSettingValues());
        assertEquals(4, values.getIndent());
        assertEquals(KeywordCasingStyle.UPPER_CAMEL, values.getKeywordCasingStyle());
        assertEquals(2, workspace.getIndent());
    }

    @Test
    public void checkIbmSettingValue_acceptsValidValues() {

        Preferences.checkIbmSettingValue(END_COLUMN, "*MAX");
        Preferences.checkIbmSettingValue(END_COLUMN, "100");
        Preferences.checkIbmSettingValue(INDENT, "2");
        Preferences.checkIbmSettingValue(SQL_BREAK_ON_COMMA, "1");
        Preferences.checkIbmSettingValue(PRESERVE_RELATIVE_INDENT, "true");
        Preferences.checkIbmSettingValue(SQL_FORMATTING, "false");
        for (String style : Arrays.asList("ENDXX", "EndXx", "Endxx", "endXx", "endxx")) {
            Preferences.checkIbmSettingValue(KEYWORD_CASING_STYLE, style);
        }
    }

    /**
     * An invalid value is reported with the name of the setting, e.g. when a
     * profile is imported, and is never written into the settings of RDi.
     */
    @Test
    public void checkIbmSettingValue_rejectsTextOfNumber() {
        assertRejected(SQL_INDENT, "two");
    }

    @Test
    public void checkIbmSettingValue_rejectsTextOfEndColumn() {
        assertRejected(END_COLUMN, "MAX");
    }

    @Test
    public void checkIbmSettingValue_rejectsBooleanOtherThanTrueOrFalse() {
        assertRejected(PRESERVE_RELATIVE_INDENT, "yes");
        assertRejected(SQL_UPPERCASING, "TRUE");
    }

    @Test
    public void checkIbmSettingValue_rejectsUnknownKeywordCasingStyle() {
        assertRejected(KEYWORD_CASING_STYLE, "EnDxX");
    }

    /**
     * The limits are those of the preference pages of RDi.
     */
    @Test
    public void checkIbmSettingValue_acceptsLimits() {

        assertAccepted(START_COLUMN, "1", "80");
        assertAccepted(END_COLUMN, "1", "32767", "*MAX", "*max");
        assertAccepted(INDENT, "0", "20");
        assertAccepted(SELECT_INDENT, "0", "20");
        assertAccepted(SQL_INDENT, "1", "20");
        assertAccepted(SQL_BREAK_ON_COMMA, "0", "2");
        assertAccepted(SQL_BREAK_ON_AND_OR, "0", "2");
        assertAccepted(SQL_CASING_STYLE, "0", "2");
        assertAccepted(SQL_KEYWORD_CASING, "0", "3");
        assertAccepted(SQL_IDENTIFIER_CASING, "0", "3");
    }

    @Test
    public void checkIbmSettingValue_rejectsNumbersOutOfRange() {

        assertRejected(START_COLUMN, "0");
        assertRejected(START_COLUMN, "81");
        assertRejected(END_COLUMN, "0");
        assertRejected(END_COLUMN, "-1");
        assertRejected(INDENT, "-1");
        assertRejected(INDENT, "21");
        assertRejected(SELECT_INDENT, "-1");
        assertRejected(SELECT_INDENT, "21");
        assertRejected(SQL_INDENT, "0");
        assertRejected(SQL_INDENT, "21");
        assertRejected(SQL_BREAK_ON_COMMA, "3");
        assertRejected(SQL_BREAK_ON_AND_OR, "3");
        assertRejected(SQL_CASING_STYLE, "3");
        assertRejected(SQL_KEYWORD_CASING, "4");
        assertRejected(SQL_IDENTIFIER_CASING, "4");
    }

    private static void assertAccepted(String name, String... values) {
        for (String value : values) {
            Preferences.checkIbmSettingValue(name, value);
        }
    }

    /**
     * The spinners of the page have the same limits. They would change a value
     * out of range, when the page is loaded.
     */
    @Test
    public void getIbmSettingRange_returnsLimitsOfSpinners() {

        assertEquals(1, Preferences.getIbmSettingMinimum(START_COLUMN));
        assertEquals(80, Preferences.getIbmSettingMaximum(START_COLUMN));
        assertEquals(1, Preferences.getIbmSettingMinimum(SQL_INDENT));
        assertEquals(20, Preferences.getIbmSettingMaximum(SQL_INDENT));
    }

    /**
     * The property page of a project stores the style, that the user selects.
     */
    @Test
    public void getIbmValue_isInverseOfKeywordCasingStyle() {

        for (KeywordCasingStyle style : KeywordCasingStyle.values()) {
            project.setIbmSettingValues(settings(KEYWORD_CASING_STYLE, Preferences.getIbmValue(style)));
            assertEquals(style, project.getKeywordCasingStyle());
        }

        assertEquals("ENDXX", Preferences.getIbmValue(KeywordCasingStyle.UPPERCASE));
        assertEquals("EndXx", Preferences.getIbmValue(KeywordCasingStyle.UPPER_CAMEL));
        assertEquals("Endxx", Preferences.getIbmValue(KeywordCasingStyle.FIRST_UPPER));
        assertEquals("endXx", Preferences.getIbmValue(KeywordCasingStyle.LOWER_CAMEL));
        assertEquals("endxx", Preferences.getIbmValue(KeywordCasingStyle.LOWERCASE));
    }

    /**
     * The order of the styles matches the values of the IBM settings, which the
     * property page of a project stores.
     */
    @Test
    public void sqlStyles_haveOrderOfIbmValues() {

        assertArrayEquals(new SqlBreakStyle[] { SqlBreakStyle.AFTER, SqlBreakStyle.BEFORE, SqlBreakStyle.NONE }, SqlBreakStyle.values());
        assertArrayEquals(new SqlCasingStyle[] { SqlCasingStyle.UPPER, SqlCasingStyle.LOWER, SqlCasingStyle.INITIAL, SqlCasingStyle.IGNORE },
            SqlCasingStyle.values());
    }

    /**
     * RDi may have a number out of range, e.g. of an imported preference file.
     */
    @Test
    public void toValidIbmSettingValues_replacesNumberByNearestOne() {

        assertEquals("20", toValidIbmSettingValue(INDENT, "25"));
        assertEquals("0", toValidIbmSettingValue(INDENT, "-1"));
        assertEquals("0", toValidIbmSettingValue(INDENT, "x"));
        assertEquals("1", toValidIbmSettingValue(START_COLUMN, "0"));
        assertEquals("80", toValidIbmSettingValue(START_COLUMN, "81"));
        assertEquals("*MAX", toValidIbmSettingValue(END_COLUMN, "0"));
        assertEquals("*MAX", toValidIbmSettingValue(END_COLUMN, "x"));
    }

    @Test
    public void toValidIbmSettingValues_keepsValidValues() {

        Map<String, String> settings = createIbmSettingsOfProject();

        assertEquals(settings, Preferences.toValidIbmSettingValues(settings));
        assertEquals(Collections.emptyMap(), Preferences.getInvalidIbmSettingValues(settings));
    }

    /**
     * A list has no nearest value. The project must format the sources like
     * RDi, before the project got settings of its own. A text, that is no
     * number, counts as 0.
     */
    @Test
    public void toValidIbmSettingValues_replacesUnknownValueOfListWithSameResult() {

        for (String name : Arrays.asList(SQL_BREAK_ON_COMMA, SQL_BREAK_ON_AND_OR, SQL_CASING_STYLE, SQL_KEYWORD_CASING, SQL_IDENTIFIER_CASING)) {
            for (String value : Arrays.asList("9", "-1", "x", "")) {
                assertSameResultOfValidValue(name, value);
            }
        }
        assertSameResultOfValidValue(KEYWORD_CASING_STYLE, "EnDxX");
    }

    private void assertSameResultOfValidValue(String name, String value) {

        Map<String, String> settings = workspace.getIbmSettingValues();
        settings.putAll(settings(SQL_UPPERCASING, "true", SQL_CASING_STYLE, "2", SQL_KEYWORD_CASING, "1", SQL_IDENTIFIER_CASING, "1"));
        settings.put(name, value);

        Map<String, String> validSettings = Preferences.toValidIbmSettingValues(settings);

        String message = name + "=" + value;
        assertEquals(message, settings(name, value), Preferences.getInvalidIbmSettingValues(settings));
        assertEquals(message, Collections.emptyMap(), Preferences.getInvalidIbmSettingValues(validSettings));
        assertEquals(message, Collections.emptyList(),
            Preferences.forIbmSettingValues(validSettings).getIbmSettingDifferences(Preferences.forIbmSettingValues(settings)));
    }

    private static String toValidIbmSettingValue(String name, String value) {
        return Preferences.toValidIbmSettingValues(settings(name, value)).get(name);
    }

    @Test
    public void setIbmSettingValues_ofProject_normalizesMax() {

        project.setIbmSettingValues(settings(END_COLUMN, "*Max"));

        assertEquals("*MAX", project.getProjectSettingValues().get(END_COLUMN));
    }

    @Test
    public void getInvalidIbmSetting_findsNumberOutOfRange() {

        Map<String, String> file = createIbmSettingsOfProject();
        file.put(INDENT, "200");

        assertEquals(INDENT, PreferenceStoreProvider.createTestProjectPreferences(file).getInvalidIbmSetting());
    }

    /**
     * RDi accepts *MAX in any casing and stores it, as it was typed.
     */
    @Test
    public void endColumn_ignoresCasingOfMax() {

        PreferenceStoreProvider.setIbmTestValue(END_COLUMN, "*max");

        assertEquals(Integer.MAX_VALUE, workspace.getEndColumn());
        assertEquals("*MAX", workspace.getEndColumnAsText());
        assertEquals("*MAX", workspace.getIbmSettingValues().get(END_COLUMN));

        project.setIbmSettingValues(workspace.getIbmSettingValues());

        assertNull(project.getInvalidIbmSetting());
        assertEquals("*MAX", project.getProjectSettingValues().get(END_COLUMN));
    }

    private static void assertRejected(String name, String value) {

        try {
            Preferences.checkIbmSettingValue(name, value);
            fail("IllegalArgumentException expected for " + name + "=" + value);
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains(name));
            assertTrue(e.getMessage(), e.getMessage().contains(value));
        }
    }

    // --- Differences to RDi ---

    @Test
    public void getIbmSettingDifferences_returnsNamesOfDifferentSettings() {

        Preferences page = createPage(INDENT, "4", SQL_INDENT, "5", KEYWORD_CASING_STYLE, "ENDXX");

        assertEquals(Arrays.asList(INDENT, SQL_INDENT, KEYWORD_CASING_STYLE), page.getIbmSettingDifferences(workspace));
    }

    /**
     * Settings, that only RDi uses, are differences, too: otherwise the page
     * would not offer to write them into the settings of RDi.
     */
    @Test
    public void getIbmSettingDifferences_returnsSettingsUsedByRdiOnly() {

        Preferences page = createPage(SQL_COLUMN_80, "true", SQL_ENHANCED_FORMATTER, "false");

        assertEquals(Arrays.asList(SQL_COLUMN_80, SQL_ENHANCED_FORMATTER), page.getIbmSettingDifferences(workspace));
    }

    @Test
    public void getIbmSettingDifferences_withSameValues_isEmpty() {

        Preferences page = createPage();

        assertEquals(Collections.emptyList(), page.getIbmSettingDifferences(workspace));
    }

    /**
     * A value, that does not change the formatted source, is no difference: the
     * casing of SQL is ignored without automatic uppercasing.
     */
    @Test
    public void getIbmSettingDifferences_ignoresCasingOfSqlWithoutUppercasing() {

        Preferences page = createPage(SQL_CASING_STYLE, "2", SQL_KEYWORD_CASING, "2");

        assertEquals(Collections.emptyList(), page.getIbmSettingDifferences(workspace));
    }

    /**
     * The casing of SQL is compared, as it is applied: "All lowercase" changes
     * the casing of the keywords and of the identifiers.
     */
    @Test
    public void getIbmSettingDifferences_comparesAppliedCasingOfSql() {

        Preferences page = createPage(SQL_UPPERCASING, "true", SQL_CASING_STYLE, "1");

        assertEquals(Arrays.asList(SQL_UPPERCASING, SQL_KEYWORD_CASING, SQL_IDENTIFIER_CASING), page.getIbmSettingDifferences(workspace));
    }

    @Test
    public void getIbmSettingDifferences_comparesEndColumnAsNumber() {

        PreferenceStoreProvider.setIbmTestValue(END_COLUMN, "100");
        Preferences page = createPage(END_COLUMN, "0100");

        assertEquals(Collections.emptyList(), page.getIbmSettingDifferences(workspace));
    }

    /**
     * Returns the IBM settings of RDi with the given changes, like the
     * preference page after the import of a profile.
     */
    private Preferences createPage(String... namesAndValues) {

        Map<String, String> values = new LinkedHashMap<>(workspace.getIbmSettingValues());
        values.putAll(settings(namesAndValues));

        return Preferences.forIbmSettingValues(values);
    }

    /**
     * Returns the given IBM settings without those, that only RDi uses.
     */
    private static Map<String, String> ofProject(Map<String, String> ibmSettings) {

        Map<String, String> values = new LinkedHashMap<>(ibmSettings);
        values.remove(SQL_COLUMN_80);
        values.remove(SQL_ENHANCED_FORMATTER);

        return values;
    }

    /**
     * Returns IBM settings, that differ from the IBM settings of the tests.
     */
    private static Map<String, String> createIbmSettingsOfProject() {

        return settings(START_COLUMN, "8", END_COLUMN, "100", INDENT, "4", SELECT_INDENT, "3", PRESERVE_RELATIVE_INDENT, "false", SQL_FORMATTING,
            "true", SQL_INDENT, "5", SQL_BREAK_ON_COMMA, "1", SQL_BREAK_ON_AND_OR, "2", SQL_COLUMN_80, "true", SQL_ENHANCED_FORMATTER, "false",
            SQL_UPPERCASING, "true", SQL_CASING_STYLE, "2", SQL_KEYWORD_CASING, "2", SQL_IDENTIFIER_CASING, "1", KEYWORD_CASING_STYLE, "EndXx");
    }

    private static Map<String, String> settings(String... namesAndValues) {

        Map<String, String> values = new LinkedHashMap<>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            values.put(namesAndValues[i], namesAndValues[i + 1]);
        }

        return values;
    }

    private String[] format(Preferences preferences, String... source) throws RpgleFormatterException {

        RpgleFormatter formatter = new RpgleFormatter(FormatterConfig.fromPreferences(preferences));
        formatter.setSourceLength(Integer.MAX_VALUE);

        return formatter.format(new TextLinesInput(source), 0).toLines();
    }

    /**
     * Formats the source like the editor: the first level starts at the start
     * column.
     */
    private String[] formatAtStartColumn(Preferences preferences, String... source) throws RpgleFormatterException {

        FormatterConfig config = FormatterConfig.fromPreferences(preferences);
        RpgleFormatter formatter = new RpgleFormatter(config);
        formatter.setSourceLength(Integer.MAX_VALUE);

        return formatter.format(new TextLinesInput(source), config.getStartColumn() - 1).toLines();
    }

    private static Map<String, String> singleKeyword(String key, String value) {

        Map<String, String> keywords = new LinkedHashMap<>();
        keywords.put(key, value);

        return keywords;
    }

    /**
     * Returns the default list with the spelling of one word.
     */
    private static Map<String, String> withDefaults(Map<String, String> defaults, String key, String value) {

        Map<String, String> keywords = new LinkedHashMap<>(defaults);
        keywords.put(key, value);

        return keywords;
    }

    /**
     * Returns <code>true</code> for a setter of a single setting, e.g.
     * <code>setMaxNameLength(int)</code>. The setter of the IBM settings has
     * tests of its own, see
     * {@link #removeProjectSpecificSettings_removesIbmSettings()}.
     */
    private static boolean isSetter(Method method) {
        return method.getName().startsWith("set") && method.getParameterTypes().length == 1 && !Modifier.isStatic(method.getModifiers())
            && method.getReturnType() == void.class && !method.getName().equals("setProjectSettingValues")
            && !method.getName().equals("setIbmSettingValues");
    }

    /**
     * Calls the setter with a value, that changes a getter of the preferences.
     */
    private static void setOtherValue(Preferences preferences, Method setter) throws Exception {

        Map<String, Object> before = getValues(preferences);
        for (Object value : getCandidates(setter)) {
            setter.invoke(preferences, value);
            if (!before.equals(getValues(preferences))) {
                return;
            }
        }

        throw new AssertionError(setter.getName() + " changes no value of the project");
    }

    private static Object[] getCandidates(Method setter) {

        Class<?> type = setter.getParameterTypes()[0];
        if (setter.getName().equals("setMinLiteralLength")) {
            return new Object[] { 27, 28 };
        } else if (type == boolean.class) {
            return new Object[] { true, false };
        } else if (type == int.class) {
            return new Object[] { 77, 78 };
        } else if (type == String.class) {
            return new Object[] { "test", "other" };
        } else if (type.isEnum()) {
            return type.getEnumConstants();
        } else if (type == Map.class) {
            // A word list: an added word changes it, the originals stay.
            return new Object[] { Collections.singletonMap("OWNWORD", "OwnWord") };
        }

        throw new AssertionError("Unexpected parameter type: " + type.getName());
    }

    /**
     * Returns the values of all getters of the preferences by the names of the
     * getters. An array is returned as its text, because the getters return a
     * new array every time.
     */
    private static Map<String, Object> getValues(Preferences preferences) throws Exception {

        Map<String, Object> values = new TreeMap<>();
        for (Method getter : Preferences.class.getMethods()) {
            String name = getter.getName();
            if ((name.startsWith("get") || name.startsWith("is")) && !name.startsWith("getDefault") && !name.equals("getClass")
                && getter.getParameterTypes().length == 0 && !Modifier.isStatic(getter.getModifiers())) {
                Object value = getter.invoke(preferences);
                values.put(name, value instanceof Object[] ? Arrays.deepToString((Object[])value) : value);
            }
        }

        return values;
    }

    /**
     * Returns the getters, whose values differ, with the expected and the
     * actual value.
     */
    private static Map<String, String> getDifferences(Map<String, Object> expected, Map<String, Object> actual) {

        Map<String, String> differences = new TreeMap<>();
        for (String name : expected.keySet()) {
            if (!Objects.equals(expected.get(name), actual.get(name))) {
                differences.put(name, expected.get(name) + " -> " + actual.get(name));
            }
        }

        return differences;
    }
}
