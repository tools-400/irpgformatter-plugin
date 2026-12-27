/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.preferences;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

import de.tools400.lpex.irpgformatter.utils.KeywordUtils;

/**
 * The changes of a word list. The workspace and a project store only the
 * differences to the default list of iRPGFormatter, so that they get the new
 * words of later versions.
 * <p>
 * The changes are a map like a word list: the spelling by the word in upper
 * case. A word of the default list, an original, cannot be removed, only its
 * spelling can be changed. A word, that is no original, was added by the user.
 * Versions 2.3 and 2.4 stored an empty spelling for a removed word: it is
 * ignored.
 * </p>
 */
public final class WordListChanges {

    private WordListChanges() {
        // Utility class
    }

    /**
     * Returns the word list: the default list with the changes. An empty
     * spelling of a former version is ignored, so that the original stays.
     */
    public static Map<String, String> apply(Map<String, String> defaults, Map<String, String> changes) {

        Map<String, String> wordList = new HashMap<>(defaults);
        for (Map.Entry<String, String> change : changes.entrySet()) {
            if (!change.getValue().isEmpty()) {
                wordList.put(change.getKey(), change.getValue());
            }
        }

        return Collections.unmodifiableMap(wordList);
    }

    /**
     * Returns the changes of a word list: every word, whose spelling differs
     * from the default list or that is no word of the default list. An
     * original, that is missing in the word list, is ignored, because it cannot
     * be removed, e.g. in the whole list of a former version, which does not
     * contain the new words of this version.
     *
     * @param defaults - the default list
     * @param wordList - the word list, e.g. as the editor shows it
     * @return the changes, sorted by the word
     */
    public static Map<String, String> diff(Map<String, String> defaults, Map<String, String> wordList) {

        Map<String, String> changes = new TreeMap<>();
        for (Map.Entry<String, String> entry : wordList.entrySet()) {
            if (!entry.getValue().equals(defaults.get(entry.getKey()))) {
                changes.put(entry.getKey(), entry.getValue());
            }
        }

        return changes;
    }

    /**
     * Returns the word list, that the editor takes over from a profile. A
     * default word, that is missing in the profile, stays as it is in the
     * current list, because a list of a former version does not contain the new
     * words of this version.
     *
     * @param defaults - the default list
     * @param current - the current list of the editor
     * @param wordList - the list of the profile
     */
    public static Map<String, String> takeOver(Map<String, String> defaults, Map<String, String> current, Map<String, String> wordList) {

        Map<String, String> takenOver = new HashMap<>(wordList);
        for (String word : defaults.keySet()) {
            if (!takenOver.containsKey(word) && current.containsKey(word)) {
                takenOver.put(word, current.get(word));
            }
        }

        return takenOver;
    }

    static Map<String, String> parse(String text) {
        return KeywordUtils.stringToKeywords(text);
    }

    /**
     * Returns the text of the changes for the preferences, one word per line.
     * The line separator is always a line feed, so that the file of a project
     * is the same on every system.
     */
    static String toText(Map<String, String> changes) {

        StringBuilder text = new StringBuilder();
        for (Map.Entry<String, String> change : new TreeMap<>(changes).entrySet()) {
            text.append(change.getKey()).append('=').append(change.getValue()).append('\n');
        }

        return text.toString();
    }
}
