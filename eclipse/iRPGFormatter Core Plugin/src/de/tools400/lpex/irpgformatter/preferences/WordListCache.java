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
 * again, when its values in the preference store change, also past the setters
 * of the preferences, e.g. when an <code>.epf</code> file is imported or the
 * file of a project is updated.
 * <p>
 * The workspace and a project store only the changes of the default list, see
 * {@link WordListChanges}. Up to version 2.4 the workspace stored the whole
 * list under another name: it applies, as long as there are no changes, e.g.
 * after an update. The changes apply before it, because the import of an
 * <code>.epf</code> file of this version adds them and keeps it. Saving the
 * list removes it.
 * </p>
 */
final class WordListCache {

    private final String formerName;
    private final String changesName;
    private final Supplier<Map<String, String>> defaults;

    /**
     * The values and the list parsed from them. They are replaced together, so
     * that a job, that reads the list, while the preferences are changed, gets
     * a list, that matches the values.
     */
    private volatile Entry entry;

    /**
     * Creates the cache of a word list.
     *
     * @param formerName - the name of the whole list, that the workspace stored
     *        up to version 2.4
     * @param changesName - the name of the changes
     * @param defaults - returns the default list
     */
    WordListCache(String formerName, String changesName, Supplier<Map<String, String>> defaults) {
        this.formerName = formerName;
        this.changesName = changesName;
        this.defaults = defaults;
    }

    /**
     * Returns the word list of the current values in the preference store.
     *
     * @param preferenceStore - the preference store
     * @param project - <code>true</code> for the preference store of a project
     * @return the canonical spellings by the word in upper case
     */
    Map<String, String> get(IPreferenceStore preferenceStore, boolean project) {

        String formerList = project ? "" : preferenceStore.getString(formerName);
        String changes = preferenceStore.getString(changesName);

        Entry current = entry;
        if (current == null || !current.matches(formerList, changes)) {
            current = new Entry(formerList, changes, WordListChanges.apply(defaults.get(), getChanges(formerList, changes)));
            entry = current;
        }

        return current.wordList;
    }

    private Map<String, String> getChanges(String formerList, String changes) {

        if (changes.isEmpty() && !formerList.isEmpty()) {
            return WordListChanges.diff(defaults.get(), KeywordUtils.stringToKeywords(formerList));
        }

        return WordListChanges.parse(changes);
    }

    /**
     * Stores the differences of the word list to the default list. Without
     * differences the preferences have no value. The workspace removes the
     * whole list of a former version.
     */
    void set(IPreferenceStore preferenceStore, boolean project, Map<String, String> wordList) {

        String value = WordListChanges.toText(WordListChanges.diff(defaults.get(), wordList));
        if (value.isEmpty()) {
            preferenceStore.setToDefault(changesName);
        } else if (project) {
            preferenceStore.putValue(changesName, value);
        } else {
            preferenceStore.setValue(changesName, value);
        }

        if (!project) {
            preferenceStore.setToDefault(formerName);
        }
    }

    private static final class Entry {

        private final String formerList;
        private final String changes;
        private final Map<String, String> wordList;

        private Entry(String formerList, String changes, Map<String, String> wordList) {
            this.formerList = formerList;
            this.changes = changes;
            this.wordList = wordList;
        }

        private boolean matches(String formerList, String changes) {
            return this.formerList.equals(formerList) && this.changes.equals(changes);
        }
    }
}
