/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.preferences;

import java.util.Map;
import java.util.function.Supplier;

import org.eclipse.jface.preference.IPreferenceStore;

import de.tools400.lpex.irpgformatter.utils.KeywordUtils;

/**
 * Caches a word list of the preferences, e.g. the keywords. The list is parsed
 * again, when its value in the preference store changes, also past the setters
 * of the preferences, e.g. when an <code>.epf</code> file is imported or the
 * file of a project is updated.
 * <p>
 * The workspace stores the whole list, a project stores only its changes of the
 * default list, see {@link WordListChanges}.
 * </p>
 */
final class WordListCache {

    private final String name;
    private final String changesName;
    private final Supplier<Map<String, String>> defaults;

    /**
     * The value and the list parsed from it. They are replaced together, so
     * that a job, that reads the list, while the preferences are changed, gets
     * a list, that matches a value.
     */
    private volatile Entry entry;

    /**
     * Creates the cache of a word list.
     *
     * @param name - the name of the word list in the preference store of the
     *        workspace
     * @param changesName - the name of the changes in the preference store of a
     *        project
     * @param defaults - returns the default list
     */
    WordListCache(String name, String changesName, Supplier<Map<String, String>> defaults) {
        this.name = name;
        this.changesName = changesName;
        this.defaults = defaults;
    }

    /**
     * Returns the word list of the current value in the preference store.
     *
     * @param preferenceStore - the preference store
     * @param project - <code>true</code> for the preference store of a project
     * @return the canonical spellings by the word in upper case
     */
    Map<String, String> get(IPreferenceStore preferenceStore, boolean project) {

        String value = preferenceStore.getString(project ? changesName : name);

        Entry current = entry;
        if (current == null || !current.value.equals(value)) {
            if (project) {
                current = new Entry(value, WordListChanges.apply(defaults.get(), WordListChanges.parse(value)));
            } else {
                current = new Entry(value, KeywordUtils.stringToKeywords(value));
            }
            entry = current;
        }

        return current.wordList;
    }

    /**
     * Stores the word list: the workspace the whole list, a project its changes
     * of the default list. A project without changes has no value.
     */
    void set(IPreferenceStore preferenceStore, boolean project, Map<String, String> wordList) {

        if (!project) {
            preferenceStore.setValue(name, KeywordUtils.keywordsToString(wordList));
            return;
        }

        Map<String, String> changes = WordListChanges.parse(preferenceStore.getString(changesName));
        String value = WordListChanges.toText(WordListChanges.update(defaults.get(), changes, wordList));
        if (value.isEmpty()) {
            preferenceStore.setToDefault(changesName);
        } else {
            preferenceStore.putValue(changesName, value);
        }
    }

    private static final class Entry {

        private final String value;
        private final Map<String, String> wordList;

        private Entry(String value, Map<String, String> wordList) {
            this.value = value;
            this.wordList = wordList;
        }
    }
}
