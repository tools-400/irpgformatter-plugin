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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintStream;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXParseException;

import de.tools400.lpex.irpgformatter.Messages;
import de.tools400.lpex.irpgformatter.preferences.CalculationFormatter;
import de.tools400.lpex.irpgformatter.preferences.ConditionParentheses;
import de.tools400.lpex.irpgformatter.preferences.ParameterSpacingStyle;
import de.tools400.lpex.irpgformatter.preferences.PreferenceStoreProvider;
import de.tools400.lpex.irpgformatter.preferences.Preferences;
import de.tools400.lpex.irpgformatter.preferences.PreferencesProfileManager;
import de.tools400.lpex.irpgformatter.preferences.PreferencesProfileManager.ProfileData;

/**
 * Checks the export and import of the preference profiles as XML files.
 */
public class PreferencesProfileManagerTest extends AbstractTestCase {

    /**
     * IDs of the settings, that a complete profile contains. The custom preview
     * source is only exported, if there is one.
     */
    private static final List<String> REQUIRED_SETTING_IDS = Arrays.asList("useConstKeyword", "delimiterBeforeParameter", "parameterSpacingStyle",
        "alignSubFields", "breakBetweenCaseChange", "breakBeforeKeyword", "sortConstValueToEnd", "replacePiName", "removeEndProcName",
        "unindentCompilerDirectives", "maxNameLength", "minNameLength", "executeIrpgFormatter", "formatCalculations", "formatOnSave",
        "removeEmptyCommentLines", "removeEmptyLinesBeforeDclPi", "conditionParentheses", "formatOperationCodesAndBuiltInFunctions",
        "formatSpecialWordsOfCalculations", "dataTypes", "declarationTypes", "keywords", "specialWords", "operationCodes", "builtInFunctions");

    /** The settings, whose values are word lists */
    private static final List<String> MAP_SETTING_IDS = Arrays.asList("dataTypes", "declarationTypes", "keywords", "specialWords", "operationCodes",
        "builtInFunctions");

    /*
     * IBM settings by their keys in the preferences of IBM.
     */
    private static final String IBM_START_COLUMN = "RPGLE.FORMATTING.start";
    private static final String IBM_END_COLUMN = "RPGLE.FORMATTING.end";
    private static final String IBM_INDENT = "RPGLE.FORMATTING.length";
    private static final String IBM_KEYWORD_CASING_STYLE = "com.ibm.etools.iseries.edit.preferences.parser.ilerpg.enter.autoclosecontrol.autoclosecontrolvalue";

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    /**
     * The profile of a project does not contain the settings, that only RDi
     * uses. With a value of its own, its import on the preference page would
     * change them in RDi, e.g. disable the enhanced SQL formatter.
     */
    @Test
    public void exportProfile_ofProject_hasNoSettingsUsedByRdiOnly() throws Exception {

        Preferences project = PreferenceStoreProvider.createTestProjectPreferences();
        project.setIbmSettingValues(Preferences.getInstance().getIbmSettingValues());
        ProfileData data = createData();
        data.setIbmSettings(project.getIbmSettingValues());

        ProfileData imported = new ProfileData();
        PreferencesProfileManager.importProfile(export(data).getPath(), imported);

        assertEquals(new ArrayList<>(Preferences.getIbmSettingNamesOfProject()), new ArrayList<>(imported.getIbmSettings().keySet()));
        assertFalse(imported.getIbmSettings().containsKey("SQLRPGLE.FORMATTING.AcsSQLFormatter"));
        assertFalse(imported.getIbmSettings().containsKey("SQLRPGLE.FORMATTING.column80"));
    }

    @Test
    public void exportProfile_writesProfileHeader() throws Exception {

        Element profiles = parse(export(createData())).getDocumentElement();
        Element profile = (Element)profiles.getElementsByTagName("profile").item(0);

        assertEquals("profiles", profiles.getTagName());
        assertEquals("1", profiles.getAttribute("version"));
        assertEquals("iRPGFormatterProfile", profile.getAttribute("kind"));
        assertEquals("iRPGFormatter", profile.getAttribute("name"));
        assertEquals("1", profile.getAttribute("version"));
    }

    @Test
    public void exportProfile_writesSettingsInOrder() throws Exception {

        List<String> expected = new ArrayList<>(REQUIRED_SETTING_IDS);
        expected.addAll(Arrays.asList(IBM_START_COLUMN, IBM_END_COLUMN, IBM_INDENT, IBM_KEYWORD_CASING_STYLE));
        expected.add("customPreviewSource");

        assertEquals(expected, getSettingIds(export(createData())));
    }

    /**
     * The IBM settings have the keys of the preferences of IBM and their values
     * as text, like the file of a project.
     */
    @Test
    public void exportProfile_writesIbmSettings() throws Exception {

        Map<String, Element> settings = getSettings(export(createData()));

        assertEquals("8", settings.get(IBM_START_COLUMN).getAttribute("value"));
        assertEquals("*MAX", settings.get(IBM_END_COLUMN).getAttribute("value"));
        assertEquals("4", settings.get(IBM_INDENT).getAttribute("value"));
        assertEquals("EndXx", settings.get(IBM_KEYWORD_CASING_STYLE).getAttribute("value"));
    }

    /**
     * Every IBM setting of RDi gets into the profile and back, also the ones,
     * whose value RDi does not have yet.
     */
    @Test
    public void importProfile_returnsAllExportedIbmSettingsOfRdi() throws Exception {

        ProfileData data = createData();
        data.setIbmSettings(Preferences.getInstance().getIbmSettingValues());

        Map<String, String> imported = importProfile(export(data)).getIbmSettings();

        assertEquals(Preferences.getIbmSettingNames(), new ArrayList<>(imported.keySet()));
        assertEquals(Preferences.getInstance().getIbmSettingValues(), imported);
    }

    @Test
    public void exportProfile_withoutIbmSettings_writesNoIbmSettings() throws Exception {

        ProfileData data = createData();
        data.setIbmSettings(null);

        List<String> expected = new ArrayList<>(REQUIRED_SETTING_IDS);
        expected.add("customPreviewSource");

        assertEquals(expected, getSettingIds(export(data)));
    }

    /**
     * After an import the IBM settings of the data are those of the profile
     * only, so that the preference page knows, which IBM settings the profile
     * contains. A profile of a former version has none.
     */
    @Test
    public void importProfile_withoutIbmSettings_returnsNoIbmSettings() throws Exception {

        ProfileData data = createData();

        assertTrue(importProfile(writeProfileWithout(null), data));
        assertTrue(data.getIbmSettings().isEmpty());
    }

    @Test
    public void importProfile_returnsOnlyIbmSettingsOfProfile() throws Exception {

        ProfileData data = createData();

        importProfile(writeProfile("<setting id=\"" + IBM_INDENT + "\" value=\"3\"/>"), data);

        assertEquals("{" + IBM_INDENT + "=3}", data.getIbmSettings().toString());
    }

    /**
     * The IBM settings are not required: a profile without them is complete,
     * like a profile of a former version.
     */
    @Test
    public void importProfile_withSomeIbmSettings_isComplete() throws Exception {
        assertTrue(importProfile(writeProfileWithout(null, "<setting id=\"" + IBM_INDENT + "\" value=\"3\"/>"), new ProfileData()));
    }

    @Test
    public void importProfile_acceptsEndColumnMax() throws Exception {

        ProfileData imported = importProfile(writeProfile("<setting id=\"" + IBM_END_COLUMN + "\" value=\"*MAX\"/>"));

        assertEquals("*MAX", imported.getIbmSettings().get(IBM_END_COLUMN));
    }

    /**
     * The preference page shows the message, which names the setting and the
     * value.
     */
    @Test
    public void importProfile_invalidNumberOfIbmSettingFails() throws Exception {
        assertImportFails(IBM_INDENT, "abc");
    }

    @Test
    public void importProfile_invalidEndColumnFails() throws Exception {
        assertImportFails(IBM_END_COLUMN, "MAX");
    }

    /**
     * An IBM setting is written into the settings of RDi as it is: a boolean
     * must be <code>true</code> or <code>false</code>.
     */
    @Test
    public void importProfile_invalidBooleanOfIbmSettingFails() throws Exception {
        assertImportFails("RPGLE.FORMATTING.multiple", "yes");
    }

    /**
     * Every setting of iRPGFormatter is checked: the page would ignore an
     * unknown value of a list and disable a misspelled boolean.
     */
    @Test
    public void importProfile_invalidValueOfAnySettingFails() throws Exception {

        for (String id : REQUIRED_SETTING_IDS) {
            if (!MAP_SETTING_IDS.contains(id)) {
                assertImportFails(id, "ture");
                assertImportFails(id, "");
            }
        }
        assertImportFails("executeIbmFormatter", "ture");
    }

    @Test
    public void importProfile_acceptsAllValuesOfLists() throws Exception {

        for (ParameterSpacingStyle style : ParameterSpacingStyle.values()) {
            assertEquals(style.name(), importSetting("parameterSpacingStyle", style.name()).getParameterSpacingStyle());
        }
        for (ConditionParentheses style : ConditionParentheses.values()) {
            assertEquals(style.name(), importSetting("conditionParentheses", style.name()).getConditionParentheses());
        }
        for (CalculationFormatter formatter : CalculationFormatter.values()) {
            assertEquals(formatter.name(), importSetting("formatCalculations", formatter.name()).getCalculationFormatter());
        }
    }

    private ProfileData importSetting(String id, String value) throws Exception {
        return importProfile(writeProfile("<setting id=\"" + id + "\" value=\"" + value + "\"/>"));
    }

    private void assertImportFails(String id, String value) throws Exception {

        try {
            importSetting(id, value);
            fail("IllegalArgumentException expected");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains(id));
            assertTrue(e.getMessage(), e.getMessage().contains(value));
        }
    }

    @Test
    public void exportProfile_writesValuesAsText() throws Exception {

        Map<String, Element> settings = getSettings(export(createData()));

        assertEquals("true", settings.get("useConstKeyword").getAttribute("value"));
        assertEquals("false", settings.get("alignSubFields").getAttribute("value"));
        assertEquals("AFTER", settings.get("parameterSpacingStyle").getAttribute("value"));
        assertEquals("63", settings.get("maxNameLength").getAttribute("value"));

        Element entry = (Element)settings.get("dataTypes").getElementsByTagName("entry").item(0);
        assertEquals("CHAR", entry.getAttribute("key"));
        assertEquals("Char", entry.getAttribute("value"));
    }

    @Test
    public void exportProfile_omitsEmptyCustomPreviewSource() throws Exception {

        ProfileData data = createData();
        data.setCustomPreviewSource(null);
        assertFalse(getSettingIds(export(data)).contains("customPreviewSource"));

        data.setCustomPreviewSource("");
        assertFalse(getSettingIds(export(data)).contains("customPreviewSource"));
    }

    /**
     * Exported files are compared line by line with a text compare tool. The
     * layout must be the same with each Java version, so that the test compares
     * the file as it is.
     */
    @Test
    public void exportProfile_writesOneSettingPerLine() throws Exception {

        ProfileData data = createData();
        data.setIbmSettings(createMap(IBM_INDENT, "4"));
        data.setSpecialWords(null);
        data.setCustomPreviewSource("**free\n\n  dcl-s x char(10); // <&>");

        List<String> expected = Arrays.asList( //
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>", //
            "<profiles version=\"1\">", //
            "    <profile kind=\"iRPGFormatterProfile\" name=\"iRPGFormatter\" version=\"1\">", //
            "        <setting id=\"useConstKeyword\" value=\"true\"/>", //
            "        <setting id=\"delimiterBeforeParameter\" value=\"true\"/>", //
            "        <setting id=\"parameterSpacingStyle\" value=\"AFTER\"/>", //
            "        <setting id=\"alignSubFields\" value=\"false\"/>", //
            "        <setting id=\"breakBetweenCaseChange\" value=\"true\"/>", //
            "        <setting id=\"breakBeforeKeyword\" value=\"true\"/>", //
            "        <setting id=\"sortConstValueToEnd\" value=\"true\"/>", //
            "        <setting id=\"replacePiName\" value=\"false\"/>", //
            "        <setting id=\"removeEndProcName\" value=\"false\"/>", //
            "        <setting id=\"unindentCompilerDirectives\" value=\"false\"/>", //
            "        <setting id=\"maxNameLength\" value=\"63\"/>", //
            "        <setting id=\"minNameLength\" value=\"7\"/>", //
            "        <setting id=\"executeIrpgFormatter\" value=\"false\"/>", //
            "        <setting id=\"formatCalculations\" value=\"IBM_FORMATTER\"/>", //
            "        <setting id=\"formatOnSave\" value=\"true\"/>", //
            "        <setting id=\"removeEmptyCommentLines\" value=\"true\"/>", //
            "        <setting id=\"removeEmptyLinesBeforeDclPi\" value=\"true\"/>", //
            "        <setting id=\"conditionParentheses\" value=\"WITHOUT_PARENTHESES\"/>", //
            "        <setting id=\"formatOperationCodesAndBuiltInFunctions\" value=\"true\"/>", //
            "        <setting id=\"formatSpecialWordsOfCalculations\" value=\"true\"/>", //
            "        <setting id=\"dataTypes\">", //
            "            <entry key=\"CHAR\" value=\"Char\"/>", //
            "            <entry key=\"VARCHAR\" value=\"VarChar\"/>", //
            "        </setting>", //
            "        <setting id=\"declarationTypes\">", //
            "            <entry key=\"DCL-S\" value=\"Dcl-S\"/>", //
            "        </setting>", //
            "        <setting id=\"keywords\">", //
            "            <entry key=\"A&amp;B&lt;C&quot;\" value=\"Ä'ß\"/>", //
            "            <entry key=\"LIKEDS\" value=\"LikeDS\"/>", //
            "        </setting>", //
            "        <setting id=\"specialWords\"/>", //
            "        <setting id=\"operationCodes\">", //
            "            <entry key=\"SETLL\" value=\"SetLL\"/>", //
            "        </setting>", //
            "        <setting id=\"builtInFunctions\">", //
            "            <entry key=\"%SUBDT\" value=\"%SubDt\"/>", //
            "        </setting>", //
            "        <setting id=\"RPGLE.FORMATTING.length\" value=\"4\"/>", //
            "        <setting id=\"customPreviewSource\"><![CDATA[**free", //
            "", //
            "  dcl-s x char(10); // <&>]]></setting>", //
            "    </profile>", //
            "</profiles>", //
            "");

        assertEquals(String.join(System.lineSeparator(), expected), read(export(data)));
    }

    /**
     * The property page of a project exports the word lists of the preferences,
     * whose order is not defined.
     */
    @Test
    public void exportProfile_sortsMapEntriesByKey() throws Exception {

        ProfileData data = createData();
        data.setKeywords(createMap("LIKEDS", "LikeDS", "ALIAS", "Alias", "alias", "alias", "EXT_B", "Ext_B", "EXTA", "ExtA"));
        String expected = read(export(data));

        assertEquals(Arrays.asList("ALIAS", "alias", "EXT_B", "EXTA", "LIKEDS"), new ArrayList<>(importProfile(export(data)).getKeywords().keySet()));

        data.setKeywords(createMap("EXTA", "ExtA", "alias", "alias", "EXT_B", "Ext_B", "LIKEDS", "LikeDS", "ALIAS", "Alias"));
        assertEquals(expected, read(export(data)));
    }

    /**
     * Importing a profile and exporting it again returns the same file.
     */
    @Test
    public void exportProfile_ofImportedProfileWritesSameFile() throws Exception {

        String expected = read(export(createData()));

        assertEquals(expected, read(export(importProfile(export(createData())))));
    }

    @Test
    public void exportAndImport_restoreAllSettings() throws Exception {

        ProfileData data = createData();

        assertEquals(dump(data), dump(importProfile(export(data))));
    }

    @Test
    public void exportAndImport_normalizeCustomPreviewSource() throws Exception {

        ProfileData data = createData();
        data.setCustomPreviewSource("  \r\n**free\r\ndcl-s x char(10);\rreturn;\n  ");

        assertEquals("**free\ndcl-s x char(10);\nreturn;", importProfile(export(data)).getCustomPreviewSource());
    }

    @Test
    public void exportAndImport_turnMissingMapIntoEmptyMap() throws Exception {

        ProfileData data = createData();
        data.setDataTypes(null);
        data.setSpecialWords(null);

        ProfileData imported = importProfile(export(data));

        assertTrue(imported.getDataTypes().isEmpty());
        assertTrue(imported.getSpecialWords().isEmpty());
    }

    /**
     * The IBM settings are those of the profile only, see
     * {@link #importProfile_returnsOnlyIbmSettingsOfProfile()}.
     */
    @Test
    public void importProfile_missingSettingsKeepCurrentValues() throws Exception {

        ProfileData data = createData();
        importProfile(writeProfile("<setting id=\"useConstKeyword\" value=\"false\"/>"), data);

        ProfileData expected = createData();
        expected.setUseConstKeyword(false);
        expected.setIbmSettings(new LinkedHashMap<>());
        assertEquals(dump(expected), dump(data));
    }

    @Test
    public void importProfile_completeProfileReturnsTrue() throws Exception {

        assertTrue(importProfile(export(createData()), new ProfileData()));
        assertTrue(importProfile(writeProfileWithout(null), new ProfileData()));
    }

    @Test
    public void importProfile_profileWithoutCustomPreviewSourceReturnsTrue() throws Exception {

        ProfileData data = createData();
        data.setCustomPreviewSource(null);

        assertTrue(importProfile(export(data), new ProfileData()));
    }

    @Test
    public void importProfile_missingSettingReturnsFalse() throws Exception {

        assertFalse(importProfile(writeProfileWithout("minNameLength"), new ProfileData()));
        assertFalse(importProfile(writeProfileWithout("keywords"), new ProfileData()));
    }

    @Test
    public void importProfile_unknownOrNestedSettingDoesNotReplaceMissingOne() throws Exception {

        assertFalse(importProfile(writeProfileWithout("minNameLength", "<setting id=\"unknownSetting\" value=\"1\"/>"), new ProfileData()));
        assertFalse(
            importProfile(writeProfileWithout("minNameLength", "<setting id=\"dataTypes\"><setting id=\"minNameLength\" value=\"1\"/></setting>"),
                new ProfileData()));
    }

    @Test
    public void importProfile_ignoresUnknownAndNestedSettings() throws Exception {

        ProfileData imported = importProfile(writeProfile( //
            "<setting id=\"unknownSetting\" value=\"true\"/>", //
            "<setting id=\"dataTypes\"><entry key=\"CHAR\" value=\"Char\"/><setting id=\"useConstKeyword\" value=\"true\"/></setting>"));

        assertFalse(imported.isUseConstKeyword());
        assertEquals("{CHAR=Char}", imported.getDataTypes().toString());
    }

    @Test
    public void importProfile_lastOfDuplicateSettingsWins() throws Exception {

        ProfileData imported = importProfile(writeProfile( //
            "<setting id=\"maxNameLength\" value=\"70\"/>", //
            "<setting id=\"maxNameLength\" value=\"80\"/>"));

        assertEquals(80, imported.getMaxNameLength());
    }

    /**
     * Profiles of former versions contain "executeIbmFormatter" instead of
     * "formatCalculations".
     */
    @Test
    public void importProfile_executeIbmFormatterBecomesFormatCalculations() throws Exception {

        ProfileData data = new ProfileData();

        importProfile(writeProfile("<setting id=\"executeIbmFormatter\" value=\"false\"/>"), data);
        assertEquals(CalculationFormatter.OFF.name(), data.getCalculationFormatter());

        importProfile(writeProfile("<setting id=\"executeIbmFormatter\" value=\"true\"/>"), data);
        assertEquals(CalculationFormatter.IRPG_FORMATTER.name(), data.getCalculationFormatter());
    }

    @Test
    public void importProfile_completeProfileWithExecuteIbmFormatterReturnsTrue() throws Exception {
        assertTrue(
            importProfile(writeProfileWithout("formatCalculations", "<setting id=\"executeIbmFormatter\" value=\"true\"/>"), new ProfileData()));
    }

    /**
     * A profile of the version before "formatCalculations",
     * "conditionParentheses", "formatOperationCodesAndBuiltInFunctions",
     * "formatSpecialWordsOfCalculations", "operationCodes" and
     * "builtInFunctions", with the settings in the order of its export: all its
     * settings are imported, the missing ones keep their values and the profile
     * is reported as incomplete.
     */
    @Test
    public void importProfile_profileOfFormerVersion() throws Exception {

        ProfileData data = new ProfileData();
        data.setConditionParentheses(ConditionParentheses.WITH_PARENTHESES.name());

        boolean isComplete = importProfile(writeProfile( //
            "<setting id=\"executeIbmFormatter\" value=\"false\"/>", //
            "<setting id=\"useConstKeyword\" value=\"true\"/>", //
            "<setting id=\"delimiterBeforeParameter\" value=\"true\"/>", //
            "<setting id=\"parameterSpacingStyle\" value=\"AFTER\"/>", //
            "<setting id=\"alignSubFields\" value=\"false\"/>", //
            "<setting id=\"breakBetweenCaseChange\" value=\"true\"/>", //
            "<setting id=\"breakBeforeKeyword\" value=\"true\"/>", //
            "<setting id=\"sortConstValueToEnd\" value=\"true\"/>", //
            "<setting id=\"replacePiName\" value=\"false\"/>", //
            "<setting id=\"removeEndProcName\" value=\"false\"/>", //
            "<setting id=\"unindentCompilerDirectives\" value=\"false\"/>", //
            "<setting id=\"maxNameLength\" value=\"63\"/>", //
            "<setting id=\"minNameLength\" value=\"7\"/>", //
            "<setting id=\"executeIrpgFormatter\" value=\"false\"/>", //
            "<setting id=\"formatOnSave\" value=\"true\"/>", //
            "<setting id=\"removeEmptyCommentLines\" value=\"true\"/>", //
            "<setting id=\"removeEmptyLinesBeforeDclPi\" value=\"true\"/>", //
            "<setting id=\"dataTypes\"><entry key=\"CHAR\" value=\"Char\"/><entry key=\"VARCHAR\" value=\"VarChar\"/></setting>", //
            "<setting id=\"declarationTypes\"><entry key=\"DCL-S\" value=\"Dcl-S\"/></setting>", //
            "<setting id=\"keywords\"><entry key=\"LIKEDS\" value=\"LikeDS\"/></setting>", //
            "<setting id=\"specialWords\"><entry key=\"*OMIT\" value=\"*Omit\"/></setting>"), data);

        assertFalse(isComplete);

        ProfileData expected = createData();
        expected.setCalculationFormatter(CalculationFormatter.OFF.name());
        expected.setConditionParentheses(ConditionParentheses.WITH_PARENTHESES.name());
        expected.setFormatOperationCodesAndBuiltInFunctions(false);
        expected.setFormatSpecialWordsOfCalculations(false);
        expected.setKeywords(createMap("LIKEDS", "LikeDS"));
        expected.setOperationCodes(null);
        expected.setBuiltInFunctions(null);
        expected.setIbmSettings(new LinkedHashMap<>());
        expected.setCustomPreviewSource(null);
        assertEquals(dump(expected), dump(data));
    }

    /**
     * The same rule as for the IBM settings and for the file of a project
     */
    @Test
    public void importProfile_booleanOtherThanTrueOrFalseFails() throws Exception {
        assertImportFails("alignSubFields", "yes");
        assertImportFails("formatOnSave", "TRUE");
    }

    @Test
    public void importProfile_keepsOrderOfMapEntries() throws Exception {

        ProfileData imported = importProfile(writeProfile( //
            "<setting id=\"keywords\"><entry key=\"Z\" value=\"z\"/><entry key=\"A\" value=\"a\"/><entry key=\"M\" value=\"m\"/></setting>"));

        assertEquals(Arrays.asList("Z", "A", "M"), new ArrayList<>(imported.getKeywords().keySet()));
    }

    @Test
    public void importProfile_withoutProfileOfKindFails() throws Exception {

        File file = writeFile("<profiles version=\"1\"><profile kind=\"other\" name=\"x\" version=\"1\"/></profiles>");

        try {
            importProfile(file);
            fail("IllegalArgumentException expected");
        } catch (IllegalArgumentException e) {
            // The preference page shows the message to the user.
            assertEquals(Messages.Error_The_file_contains_no_iRPGFormatter_profile, e.getMessage());
        }
    }

    @Test
    public void importProfile_invalidNumberFails() throws Exception {
        assertImportFails("maxNameLength", "abc");
    }

    /**
     * The fields of the page would change the number without a message.
     */
    @Test
    public void importProfile_numberOutOfRangeFails() throws Exception {

        assertImportFails("maxNameLength", "50");
        assertImportFails("maxNameLength", "101");
        assertImportFails("minNameLength", "0");
        assertImportFails("minNameLength", "51");
    }

    @Test
    public void importProfile_acceptsLimitsOfNumbers() throws Exception {

        assertEquals(51, importSetting("maxNameLength", "51").getMaxNameLength());
        assertEquals(100, importSetting("maxNameLength", "100").getMaxNameLength());
        assertEquals(1, importSetting("minNameLength", "1").getMinNameLength());
        assertEquals(50, importSetting("minNameLength", "50").getMinNameLength());
    }

    @Test
    public void importProfile_doesNotResolveExternalEntities() throws Exception {

        File secret = folder.newFile("secret.txt");
        Files.write(secret.toPath(), "SECRET".getBytes(StandardCharsets.UTF_8));
        File file = writeFile("<!DOCTYPE profiles [ <!ENTITY ext SYSTEM \"" + secret.toURI() + "\"> ]>"
            + "<profiles version=\"1\"><profile kind=\"iRPGFormatterProfile\" name=\"iRPGFormatter\" version=\"1\">"
            + "<setting id=\"customPreviewSource\">&ext;</setting></profile></profiles>");

        ProfileData data = new ProfileData();
        try {
            importProfile(file, data);
            fail("SAXParseException expected");
        } catch (SAXParseException e) {
            // A profile must not have a DOCTYPE
        }
        assertNull(data.getCustomPreviewSource());
    }

    @Test
    public void importProfile_reportsInvalidFileOnlyByException() throws Exception {

        File file = writeFile("<profiles version=\"1\"><profile kind=\"iRPGFormatterProfile\">");

        PrintStream originalErr = System.err;
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        System.setErr(new PrintStream(err, true));
        try {
            importProfile(file, new ProfileData());
            fail("SAXParseException expected");
        } catch (SAXParseException e) {
            // The file is not complete
        } finally {
            System.setErr(originalErr);
        }
        assertEquals("", err.toString());
    }

    /**
     * Returns profile data with values that differ from the defaults.
     */
    private ProfileData createData() {

        ProfileData data = new ProfileData();
        data.setParameterSpacingStyle(ParameterSpacingStyle.AFTER.name());
        data.setUseConstKeyword(true);
        data.setDelimiterBeforeParameter(true);
        data.setAlignSubFields(false);
        data.setBreakBetweenCaseChange(true);
        data.setBreakBeforeKeyword(true);
        data.setSortConstValueToEnd(true);
        data.setReplacePiName(false);
        data.setRemoveEndProcName(false);
        data.setUnindentCompilerDirectives(false);
        data.setMaxNameLength(63);
        data.setMinNameLength(7);
        data.setCalculationFormatter(CalculationFormatter.IBM_FORMATTER.name());
        data.setFormatDeclarations(false);
        data.setFormatOnSave(true);
        data.setRemoveEmptyCommentLines(true);
        data.setRemoveEmptyLinesBeforeDclPi(true);
        data.setConditionParentheses(ConditionParentheses.WITHOUT_PARENTHESES.name());
        data.setFormatOperationCodesAndBuiltInFunctions(true);
        data.setFormatSpecialWordsOfCalculations(true);
        data.setDataTypes(createMap("CHAR", "Char", "VARCHAR", "VarChar"));
        data.setDeclarationTypes(createMap("DCL-S", "Dcl-S"));
        data.setKeywords(createMap("A&B<C\"", "Ä'ß", "LIKEDS", "LikeDS"));
        data.setSpecialWords(createMap("*OMIT", "*Omit"));
        data.setOperationCodes(createMap("SETLL", "SetLL"));
        data.setBuiltInFunctions(createMap("%SUBDT", "%SubDt"));
        data.setIbmSettings(createMap(IBM_START_COLUMN, "8", IBM_END_COLUMN, "*MAX", IBM_INDENT, "4", IBM_KEYWORD_CASING_STYLE, "EndXx"));
        data.setCustomPreviewSource("**free\ndcl-s x char(10);");
        return data;
    }

    private Map<String, String> createMap(String... keysAndValues) {

        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            map.put(keysAndValues[i], keysAndValues[i + 1]);
        }
        return map;
    }

    private String dump(ProfileData data) {

        return data.getParameterSpacingStyle() + "|" + data.isUseConstKeyword() + "|" + data.isDelimiterBeforeParameter() + "|"
            + data.isAlignSubFields() + "|" + data.isBreakBetweenCaseChange() + "|" + data.isBreakBeforeKeyword() + "|" + data.isSortConstValueToEnd()
            + "|" + data.isReplacePiName() + "|" + data.isRemoveEndProcName() + "|" + data.isUnindentCompilerDirectives() + "|"
            + data.getMaxNameLength() + "|" + data.getMinNameLength() + "|" + data.getCalculationFormatter() + "|" + data.isFormatDeclarations() + "|"
            + data.isFormatOnSave() + "|" + data.isRemoveEmptyCommentLines() + "|" + data.isRemoveEmptyLinesBeforeDclPi() + "|"
            + data.getConditionParentheses() + "|" + data.isFormatOperationCodesAndBuiltInFunctions() + "|"
            + data.isFormatSpecialWordsOfCalculations() + "|" + data.getDataTypes() + "|" + data.getDeclarationTypes() + "|" + data.getKeywords()
            + "|" + data.getSpecialWords() + "|" + data.getOperationCodes() + "|" + data.getBuiltInFunctions() + "|" + data.getIbmSettings() + "|"
            + data.getCustomPreviewSource();
    }

    private File export(ProfileData data) throws Exception {

        File file = new File(folder.getRoot(), "export.xml");
        PreferencesProfileManager.exportProfile(file.getPath(), data);
        return file;
    }

    private String read(File file) throws Exception {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    private ProfileData importProfile(File file) throws Exception {

        ProfileData data = new ProfileData();
        importProfile(file, data);
        return data;
    }

    private boolean importProfile(File file, ProfileData data) throws Exception {
        return PreferencesProfileManager.importProfile(file.getPath(), data);
    }

    /**
     * Writes a profile with all required settings except the given one and with
     * the given additional settings.
     */
    private File writeProfileWithout(String missingId, String... additionalSettings) throws Exception {

        List<String> settings = new ArrayList<>();
        for (String id : REQUIRED_SETTING_IDS) {
            if (!id.equals(missingId)) {
                settings.add("<setting id=\"" + id + "\" value=\"" + getValidValue(id) + "\"/>");
            }
        }
        settings.addAll(Arrays.asList(additionalSettings));

        return writeProfile(settings.toArray(new String[settings.size()]));
    }

    private static String getValidValue(String id) {

        switch (id) {
        case "parameterSpacingStyle":
            return ParameterSpacingStyle.BOTH.name();
        case "conditionParentheses":
            return ConditionParentheses.OFF.name();
        case "formatCalculations":
            return CalculationFormatter.OFF.name();
        case "maxNameLength":
            return "60";
        case "minNameLength":
            return "10";
        default:
            return "true";
        }
    }

    private File writeProfile(String... settings) throws Exception {

        StringBuilder xml = new StringBuilder();
        xml.append("<profiles version=\"1\"><profile kind=\"iRPGFormatterProfile\" name=\"iRPGFormatter\" version=\"1\">");
        for (String setting : settings) {
            xml.append(setting);
        }
        xml.append("</profile></profiles>");

        return writeFile(xml.toString());
    }

    private File writeFile(String xml) throws Exception {

        File file = new File(folder.getRoot(), "import.xml");
        try (Writer writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            writer.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
            writer.write(xml);
        }
        return file;
    }

    private Document parse(File file) throws Exception {
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file);
    }

    private List<String> getSettingIds(File file) throws Exception {
        return new ArrayList<>(getSettings(file).keySet());
    }

    /**
     * Returns the settings of the profile, which are the direct children of the
     * profile element, by their IDs in the order of the file.
     */
    private Map<String, Element> getSettings(File file) throws Exception {

        Element profile = (Element)parse(file).getElementsByTagName("profile").item(0);

        Map<String, Element> settings = new LinkedHashMap<>();
        NodeList children = profile.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child instanceof Element && "setting".equals(child.getNodeName())) {
                settings.put(((Element)child).getAttribute("id"), (Element)child);
            }
        }
        return settings;
    }
}
