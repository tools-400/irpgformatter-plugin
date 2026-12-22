/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.rules.casing;

import de.tools400.lpex.irpgformatter.preferences.KeywordCasingStyle;

/**
 * Base class of the casing rules. Holds the keyword casing style.
 */
public abstract class AbstractCasingRule {

    private final KeywordCasingStyle keywordCasingStyle;

    public AbstractCasingRule(KeywordCasingStyle keywordCasingStyle) {
        this.keywordCasingStyle = keywordCasingStyle;
    }

    protected KeywordCasingStyle getKeywordCasingStyle() {
        return keywordCasingStyle;
    }
}
