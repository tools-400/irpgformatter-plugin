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
 * Checks the changes of a word list, that a project stores instead of the
 * complete list.
 */
public class WordListChangesTest extends AbstractTestCase {

    private static final Map<String, String> DEFAULTS = wordList("CHAR", "Char", "LIKEDS", "LikeDs", "OPDESC", "OpDesc");

    @Test
    public void apply_changesAddsAndRemovesWords() {

        Map<String, String> changes = wordList("LIKEDS", "lIkEdS", "MYWORD", "MyWord", "OPDESC", "");

        assertEquals(wordList("CHAR", "Char", "LIKEDS", "lIkEdS", "MYWORD", "MyWord"), WordListChanges.apply(DEFAULTS, changes));
    }

    @Test
    public void apply_addsNewWordsOfLaterVersion() {

        Map<String, String> laterDefaults = wordList("CHAR", "Char", "LIKEDS", "LikeDs", "OPDESC", "OpDesc", "NEWWORD", "NewWord");

        assertEquals("NewWord", WordListChanges.apply(laterDefaults, wordList("LIKEDS", "lIkEdS")).get("NEWWORD"));
    }

    @Test
    public void update_returnsOnlyDifferences() {

        Map<String, String> edited = wordList("CHAR", "Char", "LIKEDS", "lIkEdS", "MYWORD", "MyWord");

        assertEquals(wordList("LIKEDS", "lIkEdS", "MYWORD", "MyWord", "OPDESC", ""), WordListChanges.update(DEFAULTS, wordList(), edited));
    }

    @Test
    public void update_withDefaultSpelling_removesChange() {
        assertEquals(wordList(), WordListChanges.update(DEFAULTS, wordList("LIKEDS", "lIkEdS", "OPDESC", ""), DEFAULTS));
    }

    /**
     * A later version removed one of its new words. This version does not know
     * the word and must not remove the change, when the page is only saved.
     */
    @Test
    public void update_keepsRemovalOfUnknownWord() {

        Map<String, String> changes = wordList("NEWWORD", "");

        assertEquals(changes, WordListChanges.update(DEFAULTS, changes, WordListChanges.apply(DEFAULTS, changes)));
    }

    /**
     * A former version added a word, that is a default word of this version.
     */
    @Test
    public void update_keepsAdditionOfDefaultWord() {

        Map<String, String> changes = wordList("CHAR", "Char");

        assertEquals(changes, WordListChanges.update(DEFAULTS, changes, WordListChanges.apply(DEFAULTS, changes)));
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
     * A default word, that is missing in the profile, does not change: it stays
     * removed or keeps its spelling. The project gets the other words of the
     * profile and loses an own word, that the profile does not contain.
     */
    @Test
    public void takeOver_keepsWordsMissingInProfile() {

        Map<String, String> current = wordList("CHAR", "Char", "LIKEDS", "LIKEds", "OWNWORD", "OwnWord");
        Map<String, String> profile = wordList("CHAR", "CHAR", "MYWORD", "MyWord");

        assertEquals(wordList("CHAR", "CHAR", "LIKEDS", "LIKEds", "MYWORD", "MyWord"), WordListChanges.takeOver(DEFAULTS, current, profile));
    }

    /**
     * The import of the own profile of a project changes nothing.
     */
    @Test
    public void takeOver_ofSameList_changesNothing() {

        Map<String, String> current = wordList("CHAR", "Char", "LIKEDS", "lIkEdS", "MYWORD", "MyWord");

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
