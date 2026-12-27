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
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.junit.Before;
import org.junit.Test;

import de.tools400.lpex.irpgformatter.formatter.RpgleFormatter;
import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.input.TextLinesInput;
import de.tools400.lpex.irpgformatter.preferences.CalculationFormatter;
import de.tools400.lpex.irpgformatter.preferences.ConditionParentheses;
import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;
import de.tools400.lpex.irpgformatter.preferences.ParameterSpacingStyle;
import de.tools400.lpex.irpgformatter.preferences.PreferenceStoreProvider;
import de.tools400.lpex.irpgformatter.preferences.Preferences;
import de.tools400.lpex.irpgformatter.utils.KeywordUtils;

/**
 * The result of a source of a project with settings of its own depends on the
 * source, the file of the project and the version of iRPGFormatter only. It
 * must not depend on the settings of RDi, the settings and the word lists of
 * the workspace and the language of the computer.
 * <p>
 * The tests format with the same file of the project in two environments, whose
 * settings all differ.
 * </p>
 */
public class ProjectIsolationTest extends AbstractTestCase {

    private static final String KEYWORD_CASING_STYLE = "com.ibm.etools.iseries.edit.preferences.parser.ilerpg.enter.autoclosecontrol.autoclosecontrolvalue";

    // @formatter:off
    private static final String[] SOURCE = {
        "**FREE",
        "CTL-OPT DFTACTGRP(*NO) INDENT('| ');",
        "/IF DEFINED(DEBUG)",
        "/SET CCSID(*CHAR:37)",
        "/ENDIF",
        "DCL-DS info LIKEDS(info_t) INZ(*LIKEDS);",
        "DCL-S limit VARCHAR(10) INZ('A');",
        "DCL-PROC doIt;",
        "DCL-PI *N IND;",
        "i_id INT(10) CONST OPTIONS(*NOPASS:*OMIT);",
        "END-PI;",
        "EXEC SQL SELECT ID, NAME INTO :id, :name FROM ITEMS WHERE ID = :i_id AND NAME IS NOT NULL;",
        "SELECT;",
        "WHEN %SCAN('I':%TRIM(limit)) > 0 AND i_id = 1;",
        "CLEAR limit;",
        "OTHER;",
        "RETURN *OFF;",
        "ENDSL;",
        "END-PROC doIt;"
    };
    // @formatter:on

    private Map<String, String> projectFile;

    @Override
    @Before
    public void setUp() {
        super.setUp();

        projectFile = createProjectFile();
    }

    // --- All settings ---

    /**
     * Compares all fields of the configuration, so that a new setting is tested
     * without a change of this test.
     */
    @Test
    public void config_ofProject_isIndependentOfEnvironment() throws Exception {

        Map<String, Object> expected = getFields(createConfig());

        changeEnvironment();

        assertEquals(expected, getFields(createConfig()));
    }

    /**
     * Checks {@link #changeEnvironment()}: every setting of the workspace must
     * differ, otherwise the other tests would not notice, that it is used.
     */
    @Test
    public void config_ofWorkspace_changesWithEnvironment() throws Exception {

        Map<String, Object> before = getFields(FormatterConfig.fromPreferences(Preferences.getInstance()));

        changeEnvironment();

        Map<String, Object> after = getFields(FormatterConfig.fromPreferences(Preferences.getInstance()));
        for (String name : before.keySet()) {
            assertNotEquals(name, before.get(name), after.get(name));
        }
    }

    @Test
    public void format_isIndependentOfEnvironment() throws RpgleFormatterException {

        String[] expected = format(SOURCE);

        changeEnvironment();

        assertArrayEquals(expected, format(SOURCE));
    }

    // --- Language of the computer ---

    /**
     * In Turkish, the upper case of "i" is not "I": the formatter would write
     * invalid keywords and would not find the end of the declarations.
     * <p>
     * Without the formatting of SQL: the SQL formatter belongs to RDi and does
     * not format in Turkish.
     * </p>
     */
    @Test
    public void format_isIndependentOfLocale() throws RpgleFormatterException {

        projectFile.put("SQLRPGLE.FORMATTING.base", "false");
        projectFile.put("SQLRPGLE.UPPERCASING.base", "false");

        String[] expected = format(SOURCE);

        // AbstractTestCase restores the locale.
        Locale.setDefault(new Locale("tr", "TR"));

        assertArrayEquals(expected, format(SOURCE));
    }

    // --- Word lists ---

    /**
     * An original cannot be missing in the workspace: the whole list of a
     * former version without LIKEDS gets it back. The project is not affected.
     */
    @Test
    public void format_likedsMissingInWholeListOfWorkspace_formatsSource() throws RpgleFormatterException {

        PreferenceStoreProvider.setTestValue("keywords", KeywordUtils.keywordsToString(without(Preferences.getInstance().getKeywords(), "LIKEDS")));

        assertTrue(Preferences.getInstance().getKeywords().containsKey("LIKEDS"));
        assertArrayEquals(new String[] { "dcl-ds a likeds(b);", "dcl-s x char(1);" }, format("DCL-DS a LIKEDS(b);", "DCL-S x CHAR(1);"));
    }

    /**
     * Versions 2.3 and 2.4 could remove a word from the list of a project. An
     * original cannot be removed any more: the removal is ignored.
     */
    @Test
    public void format_likedsRemovedByFormerVersion_isFormatted() throws RpgleFormatterException {

        projectFile.put("keywordChanges", "LIKEDS=\n");

        assertArrayEquals(new String[] { "dcl-ds a likeds(b);", "dcl-s x char(1);" }, format("DCL-DS a LikeDS(b);", "DCL-S x CHAR(1);"));
    }

    @Test
    public void format_spellingOfWorkspace_isIgnored() throws RpgleFormatterException {

        projectFile.put(KEYWORD_CASING_STYLE, "EndXx");
        projectFile.remove("keywordChanges");
        Preferences.getInstance().setKeywords(with(Preferences.getInstance().getKeywords(), "LIKEDS", "lIkEdS"));

        assertArrayEquals(new String[] { "Dcl-Ds a LikeDs(b);" }, format("dcl-ds a likeds(b);"));
    }

    @Test
    public void format_spellingOfProject_isUsed() throws RpgleFormatterException {

        projectFile.put(KEYWORD_CASING_STYLE, "EndXx");
        projectFile.put("keywordChanges", "LIKEDS=lIkEdS\n");

        assertArrayEquals(new String[] { "Dcl-Ds a lIkEdS(b);" }, format("dcl-ds a likeds(b);"));
    }

    // --- Calculation formatter ---

    /**
     * The IBM formatter always uses the settings of RDi, so that a project
     * cannot use it.
     */
    @Test
    public void calculationFormatter_ofProject_isNeverIbmFormatter() {

        projectFile.put("formatCalculations", "IBM_FORMATTER");

        assertEquals(CalculationFormatter.IRPG_FORMATTER, createProject().getCalculationFormatter());
    }

    // --- Helpers ---

    /**
     * Returns the file of a project with values of all settings, that differ
     * from the default values, and with all kinds of changes of a word list:
     * another spelling, an added word and the removal of an original by version
     * 2.3 or 2.4, which is ignored.
     */
    private static Map<String, String> createProjectFile() {

        Map<String, String> file = new LinkedHashMap<>();
        file.put("projectSpecificSettings", "true");
        file.put("maxNameLength", "70");
        file.put("formatSpecialWordsOfCalculations", "true");
        file.put("formatOperationCodesAndBuiltInFunctions", "true");
        file.put("keywordChanges", "LIKEDS=likeDS\nMYKEYWORD=MyKeyword\nOPDESC=\n");

        file.put("RPGLE.FORMATTING.start", "1");
        file.put("RPGLE.FORMATTING.end", "100");
        file.put("RPGLE.FORMATTING.length", "2");
        file.put("RPGLE.FORMATTING.select", "0");
        file.put("RPGLE.FORMATTING.multiple", "true");
        file.put("SQLRPGLE.FORMATTING.base", "true");
        file.put("SQLRPGLE.INDENT.S1_Blanks", "2");
        file.put("SQLRPGLE.FORMATTING.onComma", "0");
        file.put("SQLRPGLE.FORMATTING.onAndOr", "0");
        file.put("SQLRPGLE.UPPERCASING.base", "true");
        file.put("SQLRPGLE.UPPERCASING.base.value", "2");
        file.put("SQLRPGLE.UPPERCASING.keywords", "0");
        file.put("SQLRPGLE.UPPERCASING.identifiers", "1");
        file.put(KEYWORD_CASING_STYLE, "endxx");

        return file;
    }

    /**
     * Changes every setting of RDi and of the workspace and every word list:
     * one word has another spelling and one is new. An original cannot be
     * removed.
     */
    private static void changeEnvironment() {

        PreferenceStoreProvider.setIbmTestValue("RPGLE.FORMATTING.start", "8");
        PreferenceStoreProvider.setIbmTestValue("RPGLE.FORMATTING.end", "60");
        PreferenceStoreProvider.setIbmTestValue("RPGLE.FORMATTING.length", "4");
        PreferenceStoreProvider.setIbmTestValue("RPGLE.FORMATTING.select", "3");
        PreferenceStoreProvider.setIbmTestValue("RPGLE.FORMATTING.multiple", "false");
        PreferenceStoreProvider.setIbmTestValue("SQLRPGLE.FORMATTING.base", "true");
        PreferenceStoreProvider.setIbmTestValue("SQLRPGLE.INDENT.S1_Blanks", "5");
        PreferenceStoreProvider.setIbmTestValue("SQLRPGLE.FORMATTING.onComma", "1");
        PreferenceStoreProvider.setIbmTestValue("SQLRPGLE.FORMATTING.onAndOr", "2");
        PreferenceStoreProvider.setIbmTestValue("SQLRPGLE.UPPERCASING.base", "true");
        PreferenceStoreProvider.setIbmTestValue("SQLRPGLE.UPPERCASING.base.value", "1");
        PreferenceStoreProvider.setIbmTestValue(KEYWORD_CASING_STYLE, "EndXx");

        Preferences workspace = Preferences.getInstance();
        workspace.setParameterSpacingStyle(ParameterSpacingStyle.AFTER);
        workspace.setUseConstKeyword(!workspace.isUseConstKeyword());
        workspace.setDelimiterBeforeParameter(!workspace.isDelimiterBeforeParameter());
        workspace.setAlignSubFields(!workspace.isAlignSubFields());
        workspace.setBreakBetweenCaseChange(!workspace.isBreakBetweenCaseChange());
        workspace.setBreakBeforeKeyword(!workspace.isBreakBeforeKeyword());
        workspace.setSortConstValueToEnd(!workspace.isSortConstValueToEnd());
        workspace.setReplacePiName(!workspace.isReplacePiName());
        workspace.setRemoveEndProcName(!workspace.isRemoveEndProcName());
        workspace.setUnindentCompilerDirectives(!workspace.isUnindentCompilerDirectives());
        workspace.setRemoveEmptyCommentLines(!workspace.isRemoveEmptyCommentLines());
        workspace.setRemoveEmptyLinesBeforeDclPi(!workspace.isRemoveEmptyLinesBeforeDclPi());
        workspace.setConditionParentheses(ConditionParentheses.WITH_PARENTHESES);
        workspace.setFormatOperationCodesAndBuiltInFunctions(!workspace.isFormatOperationCodesAndBuiltInFunctions());
        workspace.setFormatSpecialWordsOfCalculations(!workspace.isFormatSpecialWordsOfCalculations());
        workspace.setMaxNameLength(80);
        workspace.setMinLiteralLength(20);
        workspace.setFormatDeclarations(!workspace.isFormatDeclarations());
        workspace.setCalculationFormatter(CalculationFormatter.OFF);

        workspace.setDataTypes(changeWordList(workspace.getDataTypes(), "VARCHAR"));
        workspace.setDeclarationTypes(changeWordList(workspace.getDeclarationTypes(), "DCL-S"));
        workspace.setKeywords(changeWordList(workspace.getKeywords(), "INZ"));
        workspace.setSpecialWords(changeWordList(workspace.getSpecialWords(), "*NOPASS"));
        workspace.setOperationCodes(changeWordList(workspace.getOperationCodes(), "RETURN"));
        workspace.setBuiltInFunctions(changeWordList(workspace.getBuiltInFunctions(), "%TRIM"));
    }

    private static Map<String, String> changeWordList(Map<String, String> wordList, String changedWord) {

        assertTrue(changedWord, wordList.containsKey(changedWord));

        Map<String, String> changed = with(wordList, changedWord, changedWord.toUpperCase(Locale.ROOT));
        assertFalse(changed.containsKey("NEWWORD"));
        changed.put("NEWWORD", "NewWord");

        return changed;
    }

    private static Map<String, String> without(Map<String, String> wordList, String word) {

        Map<String, String> changed = new HashMap<>(wordList);
        changed.remove(word);

        return changed;
    }

    private static Map<String, String> with(Map<String, String> wordList, String word, String spelling) {

        Map<String, String> changed = new HashMap<>(wordList);
        changed.put(word, spelling);

        return changed;
    }

    private Preferences createProject() {
        return PreferenceStoreProvider.createTestProjectPreferences(projectFile);
    }

    private FormatterConfig createConfig() {
        return FormatterConfig.fromPreferences(createProject());
    }

    /**
     * Formats the source like the jobs: the first level starts at the start
     * column.
     */
    private String[] format(String... source) throws RpgleFormatterException {

        FormatterConfig config = createConfig();
        RpgleFormatter formatter = new RpgleFormatter(config);
        formatter.setSourceLength(Integer.MAX_VALUE);

        return formatter.format(new TextLinesInput(source), config.getStartColumn() - 1).toLines();
    }

    private static Map<String, Object> getFields(FormatterConfig config) throws IllegalAccessException {

        List<Field> fields = Arrays.asList(FormatterConfig.class.getDeclaredFields());
        Map<String, Object> values = new TreeMap<>();
        for (Field field : fields) {
            if (!Modifier.isStatic(field.getModifiers()) && !field.isSynthetic()) {
                field.setAccessible(true);
                values.put(field.getName(), field.get(config));
            }
        }

        return values;
    }
}
