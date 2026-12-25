/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.formatter;

/**
 * Tells, why an embedded SQL statement is not formatted. The statement is only
 * indented then.
 */
final class SqlNotFormattedException extends Exception {

    private static final long serialVersionUID = 1L;

    enum Reason {

        /** A literal is continued on the next line */
        CONTINUED_LITERAL,

        /** A line would exceed the end column */
        LINE_TOO_SHORT,

        /**
         * The SQL formatter reports a syntax error, fails or changes more than
         * the blanks and the casing
         */
        NOT_UNDERSTOOD,

        /** Neither bundle of the SQL formatter is installed */
        NOT_AVAILABLE
    }

    private final Reason reason;

    SqlNotFormattedException(Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    Reason getReason() {
        return reason;
    }
}
