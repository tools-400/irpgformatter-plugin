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
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import de.tools400.lpex.irpgformatter.utils.KeywordUtils;

/**
 * The changes of a word list of a project. A project stores only the
 * differences to the default list of iRPGFormatter, so that its file stays
 * small and the project gets the new words of later versions.
 * <p>
 * The changes are a map like a word list: the spelling by the word in upper
 * case. An empty spelling removes the word; the editor of the word lists does
 * not allow an empty spelling.
 * </p>
 */
public final class WordListChanges {

    private static final String REMOVED = "";

    private WordListChanges() {
        // Utility class
    }

    /**
     * Returns the word list of the project: the default list with the changes.
     */
    public static Map<String, String> apply(Map<String, String> defaults, Map<String, String> changes) {

        Map<String, String> wordList = new HashMap<>(defaults);
        for (Map.Entry<String, String> change : changes.entrySet()) {
            if (REMOVED.equals(change.getValue())) {
                wordList.remove(change.getKey());
            } else {
                wordList.put(change.getKey(), change.getValue());
            }
        }

        return Collections.unmodifiableMap(wordList);
    }

    /**
     * Returns the changes after the word list was edited. Only words, that
     * differ from the list before, are changed: a change, that was saved by
     * another version with other default lists, must not get lost, e.g. the
     * removal of a word, that this version does not know.
     *
     * @param defaults - the default list
     * @param changes - the changes before the word list was edited
     * @param wordList - the edited word list
     */
    public static Map<String, String> update(Map<String, String> defaults, Map<String, String> changes, Map<String, String> wordList) {

        Map<String, String> before = apply(defaults, changes);

        Set<String> words = new TreeSet<>(before.keySet());
        words.addAll(wordList.keySet());

        Map<String, String> updated = new TreeMap<>(changes);
        for (String word : words) {
            String spelling = wordList.get(word);
            if (Objects.equals(spelling, before.get(word))) {
                continue;
            }
            if (Objects.equals(spelling, defaults.get(word))) {
                updated.remove(word);
            } else {
                updated.put(word, spelling == null ? REMOVED : spelling);
            }
        }

        return updated;
    }

    /**
     * Returns the word list, that a project takes over from the workspace or
     * from a profile. A default word, that is missing in the given list, stays
     * as it is in the current list, because a list of a former version does not
     * contain the new words of this version.
     *
     * @param defaults - the default list
     * @param current - the current list of the project
     * @param wordList - the list of the workspace or of the profile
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
     * Returns the text of the changes for the file of the project, one word per
     * line. The line separator is always a line feed, so that the file is the
     * same on every system.
     */
    static String toText(Map<String, String> changes) {

        StringBuilder text = new StringBuilder();
        for (Map.Entry<String, String> change : new TreeMap<>(changes).entrySet()) {
            text.append(change.getKey()).append('=').append(change.getValue()).append('\n');
        }

        return text.toString();
    }
}
