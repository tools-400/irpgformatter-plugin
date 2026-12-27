/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.test;

import static org.junit.Assert.assertEquals;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

import de.tools400.lpex.irpgformatter.preferences.WordListChanges;

/**
 * Checks the changes of a word list, that the workspace and a project store
 * instead of the complete list.
 */
public class WordListChangesTest extends AbstractTestCase {

    private static final Map<String, String> DEFAULTS = wordList("CHAR", "Char", "LIKEDS", "LikeDs", "OPDESC", "OpDesc");

    @Test
    public void apply_changesSpellingsAndAddsWords() {

        Map<String, String> changes = wordList("LIKEDS", "lIkEdS", "MYWORD", "MyWord");

        assertEquals(wordList("CHAR", "Char", "LIKEDS", "lIkEdS", "MYWORD", "MyWord", "OPDESC", "OpDesc"), WordListChanges.apply(DEFAULTS, changes));
    }

    /**
     * Versions 2.3 and 2.4 stored an empty spelling for a removed word. An
     * original cannot be removed: it keeps its default spelling.
     */
    @Test
    public void apply_ignoresRemovalOfFormerVersion() {
        assertEquals(DEFAULTS, WordListChanges.apply(DEFAULTS, wordList("OPDESC", "", "UNKNOWN", "")));
    }

    @Test
    public void apply_addsNewWordsOfLaterVersion() {

        Map<String, String> laterDefaults = wordList("CHAR", "Char", "LIKEDS", "LikeDs", "OPDESC", "OpDesc", "NEWWORD", "NewWord");

        assertEquals("NewWord", WordListChanges.apply(laterDefaults, wordList("LIKEDS", "lIkEdS")).get("NEWWORD"));
    }

    /**
     * A word, that the user added, becomes an original, when a later version
     * adds it to the default list. The spelling of the user stays.
     */
    @Test
    public void apply_keepsSpellingOfAddedWordOfLaterDefaultList() {

        Map<String, String> laterDefaults = wordList("CHAR", "Char", "LIKEDS", "LikeDs", "OPDESC", "OpDesc", "MYWORD", "Myword");

        assertEquals("MyWord", WordListChanges.apply(laterDefaults, wordList("MYWORD", "MyWord")).get("MYWORD"));
    }

    @Test
    public void diff_returnsOnlyDifferences() {

        Map<String, String> edited = wordList("CHAR", "Char", "LIKEDS", "lIkEdS", "MYWORD", "MyWord", "OPDESC", "OpDesc");

        assertEquals(wordList("LIKEDS", "lIkEdS", "MYWORD", "MyWord"), WordListChanges.diff(DEFAULTS, edited));
    }

    @Test
    public void diff_ofDefaultList_isEmpty() {
        assertEquals(wordList(), WordListChanges.diff(DEFAULTS, DEFAULTS));
    }

    /**
     * An original cannot be removed. A word, that is missing in the list, e.g.
     * in the whole list of a former version, is no change.
     */
    @Test
    public void diff_ignoresMissingOriginal() {
        assertEquals(wordList("MYWORD", "MyWord"), WordListChanges.diff(DEFAULTS, wordList("CHAR", "Char", "MYWORD", "MyWord")));
    }

    /**
     * The changes of a project, that an older version stored, after the new
     * version saved them without an edit: a removal and a spelling, that is the
     * default spelling of this version, are gone.
     */
    @Test
    public void diff_ofAppliedChangesOfFormerVersion_returnsOnlyRealChanges() {

        Map<String, String> formerChanges = wordList("CHAR", "Char", "LIKEDS", "", "MYWORD", "MyWord");

        assertEquals(wordList("MYWORD", "MyWord"), WordListChanges.diff(DEFAULTS, WordListChanges.apply(DEFAULTS, formerChanges)));
    }

    /**
     * The list of a former version does not contain the new words of this
     * version: they are not removed.
     */
    @Test
    public void takeOver_addsMissingWords() {

        Map<String, String> formerList = wordList("CHAR", "CHAR", "MYWORD", "MyWord");

        assertEquals(wordList("CHAR", "CHAR", "LIKEDS", "LikeDs", "MYWORD", "MyWord", "OPDESC", "OpDesc"),
            WordListChanges.takeOver(DEFAULTS, DEFAULTS, formerList));
    }

    /**
     * A default word, that is missing in the profile, does not change: it keeps
     * its spelling. The editor gets the other words of the profile and loses an
     * own word, that the profile does not contain.
     */
    @Test
    public void takeOver_keepsWordsMissingInProfile() {

        Map<String, String> current = wordList("CHAR", "Char", "LIKEDS", "LIKEds", "OPDESC", "OpDesc", "OWNWORD", "OwnWord");
        Map<String, String> profile = wordList("CHAR", "CHAR", "MYWORD", "MyWord");

        assertEquals(wordList("CHAR", "CHAR", "LIKEDS", "LIKEds", "MYWORD", "MyWord", "OPDESC", "OpDesc"),
            WordListChanges.takeOver(DEFAULTS, current, profile));
    }

    /**
     * The import of the own profile changes nothing.
     */
    @Test
    public void takeOver_ofSameList_changesNothing() {

        Map<String, String> current = wordList("CHAR", "Char", "LIKEDS", "lIkEdS", "MYWORD", "MyWord", "OPDESC", "OpDesc");

        assertEquals(current, WordListChanges.takeOver(DEFAULTS, current, current));
    }

    private static Map<String, String> wordList(String... wordsAndSpellings) {

        Map<String, String> wordList = new HashMap<>();
        for (int i = 0; i < wordsAndSpellings.length; i += 2) {
            wordList.put(wordsAndSpellings[i], wordsAndSpellings[i + 1]);
        }

        return wordList;
    }
}
