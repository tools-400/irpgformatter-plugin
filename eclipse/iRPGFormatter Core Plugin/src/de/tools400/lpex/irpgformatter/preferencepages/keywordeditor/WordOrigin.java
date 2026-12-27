/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.preferencepages.keywordeditor;

import java.util.Map;

import de.tools400.lpex.irpgformatter.Messages;

/**
 * The origin of an entry of a word list. It is not stored, but derived from the
 * default list of the running version: a word, that a user added, becomes an
 * original, when a later version adds it to the default list.
 */
public enum WordOrigin {

    /** A word of the default list with its default spelling */
    ORIGINAL,

    /** A word of the default list with another spelling */
    CHANGED,

    /** A word, that is not in the default list */
    ADDED;

    /**
     * Returns the origin of an entry.
     *
     * @param defaults - the default list
     * @param entry - the entry
     */
    public static WordOrigin of(Map<String, String> defaults, KeywordEntry entry) {

        String defaultSpelling = defaults.get(entry.getKey());
        if (defaultSpelling == null) {
            return ADDED;
        }

        return defaultSpelling.equals(entry.getValue()) ? ORIGINAL : CHANGED;
    }

    /**
     * Returns <code>true</code> for a word of the default list, whose key
     * cannot be changed and which cannot be removed.
     */
    public boolean isOriginal() {
        return this != ADDED;
    }

    public String getLabel() {

        switch (this) {
        case ORIGINAL:
            return Messages.Label_Origin_original;
        case CHANGED:
            return Messages.Label_Origin_changed;
        default:
            return Messages.Label_Origin_added;
        }
    }
}
