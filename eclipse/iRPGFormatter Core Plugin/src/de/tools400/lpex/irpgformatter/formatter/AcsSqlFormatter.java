/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.formatter;

import java.util.Collections;

import com.ibm.ibmi.sql.formatter.ISqlFormattingSettings.BREAK_SETTING;
import com.ibm.ibmi.sql.formatter.impl.SQLUpperCaseSettings;
import com.ibm.ibmi.sql.formatter.impl.SqlFormatter;
import com.ibm.ibmi.sql.formatter.impl.SqlFormatterException;
import com.ibm.ibmi.sql.formatter.impl.SqlFormattingSettings;
import com.ibm.ibmi.sql.formatter.impl.SqlFormattingSettings.UPPERCASE_SETTING;

import de.tools400.lpex.irpgformatter.formatter.SqlNotFormattedException.Reason;
import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;
import de.tools400.lpex.irpgformatter.preferences.SqlBreakStyle;
import de.tools400.lpex.irpgformatter.preferences.SqlCasingStyle;

/**
 * Calls the SQL formatter of IBM i Access Client Solutions, that RDi uses for
 * the IBM preference "Use the Enhanced SQL Formatter".
 * <p>
 * This is the only class, that refers to the classes of the SQL formatter. RDi
 * 9.6 provides them in bundle <code>com.ibm.ibmi.sql.parser.lpg</code>, RDi 9.9
 * in bundle <code>com.ibm.ibmi.sql.parser</code> and RDi 9.8 in both bundles.
 * <code>MANIFEST.MF</code> requires both bundles optionally and
 * <code>com.ibm.ibmi.sql.parser</code> first, so that RDi 9.8 uses its newer
 * SQL formatter. If neither bundle is installed, the callers catch the
 * {@link LinkageError}.
 * </p>
 */
final class AcsSqlFormatter {

    /**
     * Limit of the queries of the settings, see {@link LimitedSettings}. The
     * SQL formatter needs up to 4 queries for each character of a usual
     * statement in lines of a usual length and up to 75 in very short lines
     * (measured with RDi 9.6, 9.8 and 9.9). Only extreme statements exceed the
     * limit, although the SQL formatter would return, e.g. a list of 500
     * columns in lines of 30 characters after more than 10 seconds.
     */
    private static final int MINIMUM_QUERIES = 1000;
    private static final int QUERIES_PER_CHARACTER = 100;

    private AcsSqlFormatter() {
        // Utility class
    }

    /**
     * Formats an SQL statement. The method is synchronized, because the SQL
     * formatter is not thread-safe: called by two format jobs at the same time,
     * it returns other indents and line breaks.
     *
     * @param sql - the SQL statement without <code>EXEC SQL</code>
     * @param config - the formatter configuration
     * @param initialIndent - the indent of the first line
     * @param lineLength - the maximum length of the lines
     * @param adjustCaseOnly - <code>true</code>, if only the casing is changed
     * @return the formatted statement
     * @throws SqlNotFormattedException if the SQL formatter reports a syntax
     *         error or if the lines are too short for it
     * @throws Exception if the SQL formatter fails
     */
    static synchronized String format(String sql, FormatterConfig config, int initialIndent, int lineLength, boolean adjustCaseOnly)
        throws Exception {

        SqlFormattingSettings settings = new LimitedSettings(MINIMUM_QUERIES + (long)QUERIES_PER_CHARACTER * sql.length());
        settings.setIndent(config.getSqlIndent());
        settings.setInitialIndent(initialIndent);
        settings.setLineLength(lineLength);
        settings.setBreakOnComma(toBreakSetting(config.getSqlBreakOnComma()));
        settings.setBreakOnAndOr(toBreakSetting(config.getSqlBreakOnAndOr()));
        settings.setUppercasing(new SQLUpperCaseSettings(toUppercaseSetting(config.getSqlKeywordCasingStyle()),
            toUppercaseSetting(config.getSqlIdentifierCasingStyle())));
        settings.setAdjustCaseOnly(adjustCaseOnly);

        SqlFormatter formatter = new SqlFormatter(settings);
        formatter.setInitialIndent(initialIndent);

        String formatted;
        try {
            formatted = formatter.formatSQLStatement(sql);
        } catch (SqlFormatterException e) {
            // Not an exception, but an error: the lines are too short, either
            // for the SQL formatter or because of the limit of the queries.
            throw new SqlNotFormattedException(Reason.LINE_TOO_SHORT);
        }

        if (!formatter.getMessageHandler().getMessages().isEmpty()) {
            throw new SqlNotFormattedException(Reason.NOT_UNDERSTOOD);
        }

        return formatted;
    }

    private static BREAK_SETTING toBreakSetting(SqlBreakStyle style) {

        switch (style) {
        case AFTER:
            return BREAK_SETTING.AFTER_IN_LIST;
        case BEFORE:
            return BREAK_SETTING.BEFORE_IN_LIST;
        default:
            return BREAK_SETTING.NO_BREAK;
        }
    }

    private static UPPERCASE_SETTING toUppercaseSetting(SqlCasingStyle style) {

        switch (style) {
        case UPPER:
            return UPPERCASE_SETTING.UPPER;
        case LOWER:
            return UPPERCASE_SETTING.LOWER;
        case INITIAL:
            return UPPERCASE_SETTING.INITIAL;
        default:
            return UPPERCASE_SETTING.IGNORE;
        }
    }

    /**
     * Settings, that end the formatting after too many queries.
     * <p>
     * If a word does not fit into the line, the SQL formatter goes back and
     * tries other line breaks. For some statements that never ends: RDi would
     * hang. The SQL formatter cannot be cancelled, but it asks for the length
     * of the line and for the indents again and again. The
     * {@link SqlFormatterException} is the only error, that it passes on
     * without logging it.
     * </p>
     */
    private static final class LimitedSettings extends SqlFormattingSettings {

        private long remainingQueries;

        LimitedSettings(long maximumQueries) {
            this.remainingQueries = maximumQueries;
        }

        @Override
        public int getLineLength() {
            countQuery();
            return super.getLineLength();
        }

        @Override
        public int getIndent() {
            countQuery();
            return super.getIndent();
        }

        @Override
        public int getInitialIndent() {
            countQuery();
            return super.getInitialIndent();
        }

        private void countQuery() {

            remainingQueries--;
            if (remainingQueries < 0) {
                throw new SqlFormatterException(Collections.emptyList());
            }
        }
    }
}
