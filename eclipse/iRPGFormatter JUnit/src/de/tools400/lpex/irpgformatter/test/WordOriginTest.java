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
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

import de.tools400.lpex.irpgformatter.preferencepages.keywordeditor.KeywordEntry;
import de.tools400.lpex.irpgformatter.preferencepages.keywordeditor.WordOrigin;

/**
 * Checks the origin of an entry of a word list, which decides, whether the user
 * can remove it or change its key.
 */
public class WordOriginTest extends AbstractTestCase {

    private static final Map<String, String> DEFAULTS = defaults("LIKEDS", "LikeDs", "OPDESC", "OpDesc");

    @Test
    public void of_wordOfDefaultListWithDefaultSpelling_isOriginal() {
        assertEquals(WordOrigin.ORIGINAL, WordOrigin.of(DEFAULTS, new KeywordEntry("LIKEDS", "LikeDs")));
    }

    @Test
    public void of_wordOfDefaultListWithOtherSpelling_isChanged() {
        assertEquals(WordOrigin.CHANGED, WordOrigin.of(DEFAULTS, new KeywordEntry("LIKEDS", "LIKEDS")));
    }

    @Test
    public void of_wordNotInDefaultList_isAdded() {
        assertEquals(WordOrigin.ADDED, WordOrigin.of(DEFAULTS, new KeywordEntry("MYWORD", "MyWord")));
    }

    /**
     * A word, that the user added, becomes an original, when a later version
     * adds it to the default list. With another spelling it is a changed
     * original, that the user cannot remove any more.
     */
    @Test
    public void of_addedWordInDefaultListOfLaterVersion_isChangedOriginal() {

        Map<String, String> laterDefaults = new HashMap<>(DEFAULTS);
        laterDefaults.put("MYWORD", "Myword");

        assertEquals(WordOrigin.ADDED, WordOrigin.of(DEFAULTS, new KeywordEntry("MYWORD", "MyWord")));
        assertEquals(WordOrigin.CHANGED, WordOrigin.of(laterDefaults, new KeywordEntry("MYWORD", "MyWord")));
    }

    @Test
    public void isOriginal_isFalseForAddedWordsOnly() {

        assertTrue(WordOrigin.ORIGINAL.isOriginal());
        assertTrue(WordOrigin.CHANGED.isOriginal());
        assertFalse(WordOrigin.ADDED.isOriginal());
    }

    private static Map<String, String> defaults(String... wordsAndSpellings) {

        Map<String, String> defaults = new HashMap<>();
        for (int i = 0; i < wordsAndSpellings.length; i += 2) {
            defaults.put(wordsAndSpellings[i], wordsAndSpellings[i + 1]);
        }

        return defaults;
    }
}
