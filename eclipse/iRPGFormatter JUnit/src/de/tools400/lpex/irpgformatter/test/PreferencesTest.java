/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import org.junit.Test;

import de.tools400.lpex.irpgformatter.preferences.CalculationFormatter;
import de.tools400.lpex.irpgformatter.preferences.ConditionParentheses;
import de.tools400.lpex.irpgformatter.preferences.KeywordCasingStyle;
import de.tools400.lpex.irpgformatter.preferences.ParameterSpacingStyle;
import de.tools400.lpex.irpgformatter.preferences.PreferenceStoreProvider;
import de.tools400.lpex.irpgformatter.preferences.Preferences;
import de.tools400.lpex.irpgformatter.utils.KeywordUtils;

public class PreferencesTest extends AbstractTestCase {

    // --- Singleton ---

    @Test
    public void getInstance_returnsSameInstance() {
        Preferences a = Preferences.getInstance();
        Preferences b = Preferences.getInstance();
        assertSame(a, b);
    }

    @Test
    public void resetInstance_createsFreshInstance() {
        Preferences before = Preferences.getInstance();
        Preferences.resetInstance();
        Preferences after = Preferences.getInstance();
        assertNotSame(before, after);
    }

    // --- Default values ---

    @Test
    public void getDefaultKeywordCasingStyle_isLowercase() {
        assertEquals(KeywordCasingStyle.LOWERCASE, Preferences.getInstance().getDefaultKeywordCasingStyle());
    }

    @Test
    public void getDefaultParameterSpacingStyle_isBefore() {
        assertEquals(ParameterSpacingStyle.BEFORE, Preferences.getInstance().getDefaultParameterSpacingStyle());
    }

    @Test
    public void getDefaultUseConstKeyword_isFalse() {
        assertFalse(Preferences.getInstance().getDefaultUseConstKeyword());
    }

    @Test
    public void getDefaultDelimiterBeforeParameter_isFalse() {
        assertFalse(Preferences.getInstance().getDefaultDelimiterBeforeParameter());
    }

    @Test
    public void getDefaultAlignSubFields_isTrue() {
        assertTrue(Preferences.getInstance().getDefaultAlignSubFields());
    }

    @Test
    public void getDefaultBreakBetweenCaseChange_isFalse() {
        assertFalse(Preferences.getInstance().getDefaultBreakBetweenCaseChange());
    }

    @Test
    public void getDefaultBreakBeforeKeyword_isFalse() {
        assertFalse(Preferences.getInstance().getDefaultBreakBeforeKeyword());
    }

    @Test
    public void getDefaultSortConstValueToEnd_isFalse() {
        assertFalse(Preferences.getInstance().getDefaultSortConstValueToEnd());
    }

    @Test
    public void getDefaultMaxNameLength_is60() {
        assertEquals(60, Preferences.getInstance().getDefaultMaxNameLength());
    }

    @Test
    public void getDefaultMinLiteralLength_is10() {
        assertEquals(10, Preferences.getInstance().getDefaultMinLiteralLength());
    }

    @Test
    public void getDefaultCalculationFormatter_isIrpgFormatter() {
        assertEquals(CalculationFormatter.IRPG_FORMATTER, Preferences.getInstance().getDefaultCalculationFormatter());
    }

    @Test
    public void getDefaultFormatDeclarations_isTrue() {
        assertTrue(Preferences.getInstance().getDefaultFormatDeclarations());
    }

    @Test
    public void getDefaultFormatOnSave_isFalse() {
        assertFalse(Preferences.getInstance().getDefaultFormatOnSave());
    }

    @Test
    public void getDefaultFormatterPreviewVerticalRulerColumn_is35() {
        assertEquals(35, Preferences.getInstance().getDefaultFormatterPreviewVerticalRulerColumn());
    }

    // --- Keyword casing style of the IBM preferences ---

    @Test
    public void getKeywordCasingStyle_ENDXX_isUppercase() {
        assertEquals(KeywordCasingStyle.UPPERCASE, getKeywordCasingStyle("ENDXX"));
    }

    @Test
    public void getKeywordCasingStyle_EndXx_isUpperCamel() {
        assertEquals(KeywordCasingStyle.UPPER_CAMEL, getKeywordCasingStyle("EndXx"));
    }

    @Test
    public void getKeywordCasingStyle_Endxx_isFirstUpper() {
        assertEquals(KeywordCasingStyle.FIRST_UPPER, getKeywordCasingStyle("Endxx"));
    }

    @Test
    public void getKeywordCasingStyle_endXx_isLowerCamel() {
        assertEquals(KeywordCasingStyle.LOWER_CAMEL, getKeywordCasingStyle("endXx"));
    }

    @Test
    public void getKeywordCasingStyle_endxx_isLowercase() {
        assertEquals(KeywordCasingStyle.LOWERCASE, getKeywordCasingStyle("endxx"));
    }

    @Test
    public void getKeywordCasingStyle_unknownValue_isLowercase() {
        assertEquals(KeywordCasingStyle.LOWERCASE, getKeywordCasingStyle("unknown"));
    }

    private KeywordCasingStyle getKeywordCasingStyle(String ibmValue) {
        PreferenceStoreProvider.setIbmTestValue("com.ibm.etools.iseries.edit.preferences.parser.ilerpg.enter.autoclosecontrol.autoclosecontrolvalue",
            ibmValue);
        return Preferences.getInstance().getKeywordCasingStyle();
    }

    // --- Getters / Setters ---

    @Test
    public void setAndGetParameterSpacingStyle() {
        Preferences prefs = Preferences.getInstance();
        prefs.setParameterSpacingStyle(ParameterSpacingStyle.BOTH);
        assertEquals(ParameterSpacingStyle.BOTH, prefs.getParameterSpacingStyle());
    }

    @Test
    public void setAndGetUseConstKeyword() {
        Preferences prefs = Preferences.getInstance();
        prefs.setUseConstKeyword(true);
        assertTrue(prefs.isUseConstKeyword());
    }

    @Test
    public void setAndGetDelimiterBeforeParameter() {
        Preferences prefs = Preferences.getInstance();
        prefs.setDelimiterBeforeParameter(true);
        assertTrue(prefs.isDelimiterBeforeParameter());
    }

    @Test
    public void setAndGetAlignSubFields() {
        Preferences prefs = Preferences.getInstance();
        prefs.setAlignSubFields(false);
        assertFalse(prefs.isAlignSubFields());
    }

    @Test
    public void setAndGetBreakBetweenCaseChange() {
        Preferences prefs = Preferences.getInstance();
        prefs.setBreakBetweenCaseChange(true);
        assertTrue(prefs.isBreakBetweenCaseChange());
    }

    @Test
    public void setAndGetBreakBeforeKeyword() {
        Preferences prefs = Preferences.getInstance();
        prefs.setBreakBeforeKeyword(true);
        assertTrue(prefs.isBreakBeforeKeyword());
    }

    @Test
    public void setAndGetSortConstValueToEnd() {
        Preferences prefs = Preferences.getInstance();
        prefs.setSortConstValueToEnd(true);
        assertTrue(prefs.isSortConstValueToEnd());
    }

    @Test
    public void setAndGetMaxNameLength() {
        Preferences prefs = Preferences.getInstance();
        prefs.setMaxNameLength(80);
        assertEquals(80, prefs.getMaxNameLength());
    }

    @Test
    public void setAndGetMinLiteralLength() {
        Preferences prefs = Preferences.getInstance();
        prefs.setMinLiteralLength(30);
        assertEquals(30, prefs.getMinNameLength());
    }

    @Test
    public void setAndGetCalculationFormatter() {
        Preferences prefs = Preferences.getInstance();
        prefs.setCalculationFormatter(CalculationFormatter.IBM_FORMATTER);
        assertEquals(CalculationFormatter.IBM_FORMATTER, prefs.getCalculationFormatter());
    }

    /**
     * "Execute IBM formatter" switched off becomes "Off", because the
     * calculations stayed unchanged.
     */
    @Test
    public void getCalculationFormatter_executeIbmFormatterSwitchedOff_isOff() {
        PreferenceStoreProvider.setTestValue("executeIbmFormatter", false);
        assertEquals(CalculationFormatter.OFF, Preferences.getInstance().getCalculationFormatter());
    }

    @Test
    public void getCalculationFormatter_executeIbmFormatterSwitchedOn_isDefault() {
        PreferenceStoreProvider.setTestValue("executeIbmFormatter", true);
        assertEquals(CalculationFormatter.IRPG_FORMATTER, Preferences.getInstance().getCalculationFormatter());
    }

    /**
     * Once set, the new preference wins, even if it is set to its default
     * value.
     */
    @Test
    public void setCalculationFormatter_replacesExecuteIbmFormatter() {
        Preferences prefs = Preferences.getInstance();
        PreferenceStoreProvider.setTestValue("executeIbmFormatter", false);
        prefs.setCalculationFormatter(CalculationFormatter.IRPG_FORMATTER);
        PreferenceStoreProvider.setTestValueToDefault("formatCalculations");
        assertEquals(CalculationFormatter.IRPG_FORMATTER, prefs.getCalculationFormatter());
    }

    @Test
    public void setAndGetFormatDeclarations() {
        Preferences prefs = Preferences.getInstance();
        prefs.setFormatDeclarations(false);
        assertFalse(prefs.isFormatDeclarations());
    }

    @Test
    public void getOperationCodesAndBuiltInFunctions_areTheDefaultsInitially() {
        Preferences prefs = Preferences.getInstance();
        assertEquals("SetLL", prefs.getOperationCodes().get("SETLL"));
        assertEquals("%SubDt", prefs.getBuiltInFunctions().get("%SUBDT"));
        assertEquals(prefs.getDefaultOperationCodes(), prefs.getOperationCodes());
        assertEquals(prefs.getDefaultBuiltInFunctions(), prefs.getBuiltInFunctions());
    }

    @Test
    public void setAndGetOperationCodesAndBuiltInFunctions() {
        Preferences prefs = Preferences.getInstance();

        Map<String, String> operationCodes = new LinkedHashMap<>(prefs.getOperationCodes());
        operationCodes.put("SETLL", "SetLl");
        prefs.setOperationCodes(operationCodes);

        Map<String, String> builtInFunctions = new LinkedHashMap<>(prefs.getBuiltInFunctions());
        builtInFunctions.put("%SUBST", "%SubSt");
        prefs.setBuiltInFunctions(builtInFunctions);

        assertEquals("SetLl", prefs.getOperationCodes().get("SETLL"));
        assertEquals("%SubSt", prefs.getBuiltInFunctions().get("%SUBST"));
    }

    @Test
    public void setAndGetFormatOnSave() {
        Preferences prefs = Preferences.getInstance();
        prefs.setFormatOnSave(true);
        assertTrue(prefs.isFormatOnSave());
    }

    @Test
    public void setAndGetFormatterPreviewVerticalRulerColumn() {
        Preferences prefs = Preferences.getInstance();
        prefs.setFormatterPreviewVerticalRulerColumn(80);
        assertEquals(80, prefs.getFormatterPreviewVerticalRulerColumn());
    }

    @Test
    public void setAndGetCustomPreviewContent() {
        Preferences prefs = Preferences.getInstance();
        prefs.setCustomPreviewContent(true);
        assertTrue(prefs.isCustomPreviewContent());
    }

    @Test
    public void setAndGetCustomFormatterSource() {
        Preferences prefs = Preferences.getInstance();
        prefs.setCustomFormatterSource("custom source");
        assertEquals("custom source", prefs.getCustomFormatterSource());
    }

    // --- Keyword maps ---

    @Test
    public void getDataTypes_notEmpty() {
        Map<String, String> dataTypes = Preferences.getInstance().getDataTypes();
        assertNotNull(dataTypes);
        assertFalse(dataTypes.isEmpty());
    }

    @Test
    public void getDeclarationTypes_notEmpty() {
        Map<String, String> declTypes = Preferences.getInstance().getDeclarationTypes();
        assertNotNull(declTypes);
        assertFalse(declTypes.isEmpty());
    }

    @Test
    public void getKeywords_notEmpty() {
        Map<String, String> keywords = Preferences.getInstance().getKeywords();
        assertNotNull(keywords);
        assertFalse(keywords.isEmpty());
    }

    @Test
    public void getSpecialWords_notEmpty() {
        Map<String, String> specialWords = Preferences.getInstance().getSpecialWords();
        assertNotNull(specialWords);
        assertFalse(specialWords.isEmpty());
    }

    // --- Word lists of the workspace: only the changes are stored ---

    @Test
    public void setKeywords_ofWorkspace_storesOnlyChanges() {

        Preferences preferences = Preferences.getInstance();
        Map<String, String> keywords = new LinkedHashMap<>(preferences.getKeywords());
        keywords.put("LIKEDS", "lIkEdS");
        keywords.put("MYWORD", "MyWord");

        preferences.setKeywords(keywords);

        assertEquals(keywords, preferences.getKeywords());
        assertEquals(changes("LIKEDS", "lIkEdS", "MYWORD", "MyWord"), getStoredChanges("keywordChanges"));
    }

    /**
     * An original cannot be removed: a word, that is missing in the list, keeps
     * its default spelling.
     */
    @Test
    public void setKeywords_ofWorkspace_withoutOriginal_keepsOriginal() {

        Preferences preferences = Preferences.getInstance();
        Map<String, String> keywords = new LinkedHashMap<>(preferences.getKeywords());
        keywords.remove("OPDESC");

        preferences.setKeywords(keywords);

        assertEquals(preferences.getDefaultKeywords(), preferences.getKeywords());
        assertNull(PreferenceStoreProvider.getTestValue("keywordChanges"));
    }

    /**
     * The whole list of a former version applies: its changed and added words,
     * and the originals, that it does not contain, e.g. the new words of this
     * version.
     */
    @Test
    public void getKeywords_withWholeListOfFormerVersion_returnsItsChanges() {

        Preferences preferences = Preferences.getInstance();
        PreferenceStoreProvider.setTestValue("keywords", KeywordUtils.keywordsToString(formerWholeList(preferences)));

        Map<String, String> expected = new LinkedHashMap<>(preferences.getDefaultKeywords());
        expected.put("INZ", "INZ");
        expected.put("MYWORD", "MyWord");
        assertEquals(expected, preferences.getKeywords());
    }

    /**
     * The import of an .epf file of this version adds the changes and keeps
     * the whole list of a former version: the changes apply.
     */
    @Test
    public void getKeywords_withWholeListOfFormerVersionAndChanges_returnsChanges() {

        Preferences preferences = Preferences.getInstance();
        PreferenceStoreProvider.setTestValue("keywords", KeywordUtils.keywordsToString(formerWholeList(preferences)));
        PreferenceStoreProvider.setTestValue("keywordChanges", "OPDESC=OpDeSc\n");

        Map<String, String> expected = new LinkedHashMap<>(preferences.getDefaultKeywords());
        expected.put("OPDESC", "OpDeSc");
        assertEquals(expected, preferences.getKeywords());
    }

    /**
     * Saving the list stores the changes of the whole list of a former version
     * and removes the whole list.
     */
    @Test
    public void setKeywords_withWholeListOfFormerVersion_removesIt() {

        Preferences preferences = Preferences.getInstance();
        PreferenceStoreProvider.setTestValue("keywords", KeywordUtils.keywordsToString(formerWholeList(preferences)));

        preferences.setKeywords(preferences.getKeywords());

        assertNull(PreferenceStoreProvider.getTestValue("keywords"));
        assertEquals(changes("INZ", "INZ", "MYWORD", "MyWord"), getStoredChanges("keywordChanges"));
    }

    /**
     * "Use Default List" and "Restore Defaults" save the default list: the
     * whole list of a former version and the changes are removed.
     */
    @Test
    public void setKeywords_withDefaultList_removesWholeListAndChanges() {

        Preferences preferences = Preferences.getInstance();
        PreferenceStoreProvider.setTestValue("keywords", KeywordUtils.keywordsToString(formerWholeList(preferences)));
        PreferenceStoreProvider.setTestValue("keywordChanges", "INZ=InZ\n");

        preferences.setKeywords(preferences.getDefaultKeywords());

        assertNull(PreferenceStoreProvider.getTestValue("keywords"));
        assertNull(PreferenceStoreProvider.getTestValue("keywordChanges"));
        assertEquals(preferences.getDefaultKeywords(), preferences.getKeywords());
    }

    /**
     * A word, that the user added before a later version added it to the
     * default list with the same spelling, is removed, too.
     */
    @Test
    public void setKeywords_withDefaultList_removesChangeWithDefaultSpelling() {

        Preferences preferences = Preferences.getInstance();
        PreferenceStoreProvider.setTestValue("keywordChanges", "OPDESC=OpDesc\n");

        preferences.setKeywords(preferences.getDefaultKeywords());

        assertNull(PreferenceStoreProvider.getTestValue("keywordChanges"));
    }

    @Test
    public void defaultListLevel_isSet() {

        assertEquals("IBM i 7.6 TR3 / 7.5 TR9", KeywordUtils.getDefaultListLevel());
        assertNotNull(KeywordUtils.getDefaultListDate());
    }

    /**
     * Returns the whole list of a former version: one word has another
     * spelling, one is added and one original is missing.
     */
    private static Map<String, String> formerWholeList(Preferences preferences) {

        Map<String, String> wordList = new LinkedHashMap<>(preferences.getDefaultKeywords());
        wordList.put("INZ", "INZ");
        wordList.put("MYWORD", "MyWord");
        wordList.remove("LIKEDS");

        return wordList;
    }

    private static Map<String, String> getStoredChanges(String name) {
        return KeywordUtils.stringToKeywords(PreferenceStoreProvider.getTestValue(name));
    }

    private static Map<String, String> changes(String... wordsAndSpellings) {

        Map<String, String> changes = new LinkedHashMap<>();
        for (int i = 0; i < wordsAndSpellings.length; i += 2) {
            changes.put(wordsAndSpellings[i], wordsAndSpellings[i + 1]);
        }

        return changes;
    }

    // --- Word lists changed past the setters, e.g. by an .epf import ---

    @Test
    public void wordLists_changedInPreferenceStore_areReadAgain() {

        Preferences preferences = Preferences.getInstance();

        assertReadAgain("dataTypeChanges", "CHAR", () -> preferences.getDataTypes());
        assertReadAgain("declarationTypeChanges", "DCL-S", () -> preferences.getDeclarationTypes());
        assertReadAgain("keywordChanges", "INZ", () -> preferences.getKeywords());
        assertReadAgain("specialWordChanges", "*NOPASS", () -> preferences.getSpecialWords());
        assertReadAgain("operationCodeChanges", "IF", () -> preferences.getOperationCodes());
        assertReadAgain("builtInFunctionChanges", "%SUBST", () -> preferences.getBuiltInFunctions());
    }

    /**
     * The whole lists of a former version are read again, too, e.g. after the
     * import of an .epf file of a former version, as long as there are no
     * changes.
     */
    @Test
    public void wordLists_ofFormerVersion_changedInPreferenceStore_areReadAgain() {

        Preferences preferences = Preferences.getInstance();

        assertReadAgain("dataTypes", "CHAR", () -> preferences.getDataTypes());
        assertReadAgain("declarationTypes", "DCL-S", () -> preferences.getDeclarationTypes());
        assertReadAgain("keywords", "INZ", () -> preferences.getKeywords());
        assertReadAgain("keywordParameters", "*NOPASS", () -> preferences.getSpecialWords());
        assertReadAgain("operationCodes", "IF", () -> preferences.getOperationCodes());
        assertReadAgain("builtInFunctions", "%SUBST", () -> preferences.getBuiltInFunctions());
    }

    /**
     * Reads a word list, so that the preferences cache it, changes the value of
     * the word in the preference store and checks, that the word list returns
     * the new value. The value is a whole list, which also is a valid value of
     * the changes.
     */
    private void assertReadAgain(String name, String word, Supplier<Map<String, String>> wordList) {

        Map<String, String> before = wordList.get();
        assertNotNull(name, before.get(word));

        String changed = word.equals(before.get(word)) ? word.toLowerCase() : word;
        Map<String, String> imported = new LinkedHashMap<>(before);
        imported.put(word, changed);
        PreferenceStoreProvider.setTestValue(name, KeywordUtils.keywordsToString(imported));

        assertEquals(name, changed, wordList.get().get(word));
    }

    // --- Settings of a project restored, e.g. when saving them failed ---

    @Test
    public void projectSettingValues_restoreTheFormerSettings() {

        Preferences project = PreferenceStoreProvider.createTestProjectPreferences();
        project.setAlignSubFields(false);
        project.setMaxNameLength(50);
        project.setConditionParentheses(ConditionParentheses.WITH_PARENTHESES);
        Map<String, String> former = project.getProjectSettingValues();

        project.setProjectSpecificSettings();
        project.setAlignSubFields(true);
        project.setMaxNameLength(70);
        project.setConditionParentheses(ConditionParentheses.OFF);
        project.setProjectSettingValues(former);

        assertFalse(project.isProjectSpecificSettings());
        assertFalse(project.isAlignSubFields());
        assertEquals(50, project.getMaxNameLength());
        assertEquals(ConditionParentheses.WITH_PARENTHESES, project.getConditionParentheses());
    }

    // --- Parameter spacing styles array ---

    @Test
    public void getParameterSpacingStyles_hasFourEntries() {
        String[] styles = Preferences.getInstance().getParameterSpacingStyles();
        assertEquals(4, styles.length);
    }

    // --- IBM preferences ---

    @Test
    public void getIndent_defaultIs2() {
        assertEquals(2, Preferences.getInstance().getIndent());
    }

    @Test
    public void getStartColumn_defaultIs1() {
        assertEquals(1, Preferences.getInstance().getStartColumn());
    }

    // --- PreferenceStoreProvider ---

    @Test
    public void isTestMode_trueAfterEnable() {
        assertTrue(PreferenceStoreProvider.isTestMode());
    }

    @Test
    public void disableTestMode_setsToFalse() {
        PreferenceStoreProvider.disableTestMode();
        assertFalse(PreferenceStoreProvider.isTestMode());
        // Re-enable for other tests
        PreferenceStoreProvider.enableTestMode();
        Preferences.resetInstance();
        PreferenceStoreProvider.initializeTestDefaults();
        Preferences.getInstance().initializeDefaultPreferences();
    }

    // --- Default keyword maps ---

    @Test
    public void getDefaultDataTypes_notEmpty() {
        Map<String, String> dataTypes = Preferences.getInstance().getDefaultDataTypes();
        assertNotNull(dataTypes);
        assertFalse(dataTypes.isEmpty());
    }

    @Test
    public void getDefaultDeclarationTypes_notEmpty() {
        Map<String, String> declTypes = Preferences.getInstance().getDefaultDeclarationTypes();
        assertNotNull(declTypes);
        assertFalse(declTypes.isEmpty());
    }

    @Test
    public void getDefaultKeywords_notEmpty() {
        Map<String, String> keywords = Preferences.getInstance().getDefaultKeywords();
        assertNotNull(keywords);
        assertFalse(keywords.isEmpty());
    }

    @Test
    public void getDefaultSpecialWords_notEmpty() {
        Map<String, String> specialWords = Preferences.getInstance().getDefaultSpecialWords();
        assertNotNull(specialWords);
        assertFalse(specialWords.isEmpty());
    }
}
