/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.formatter;

import de.tools400.lpex.irpgformatter.Messages;

/**
 * Exception thrown, if a formatted declaration differs from the original one in
 * more than the casing, the blanks and the changes of the rules, see
 * {@link DeclarationComparator}.
 */
public class DeclarationChangedException extends RpgleFormatterException {

    private static final long serialVersionUID = 1L;

    public DeclarationChangedException(int lineNumber) {
        super(Messages.bind(Messages.Error_Error_on_line_A_Formatting_would_change_the_statement, lineNumber));
    }
}
