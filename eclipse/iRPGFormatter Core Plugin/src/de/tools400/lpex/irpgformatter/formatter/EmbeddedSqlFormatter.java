/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.formatter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import de.tools400.lpex.irpgformatter.IRpgleFormatterPlugin;
import de.tools400.lpex.irpgformatter.formatter.SqlNotFormattedException.Reason;
import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;
import de.tools400.lpex.irpgformatter.preferences.SqlCasingStyle;
import de.tools400.lpex.irpgformatter.rules.RpgleSourceConstants;
import de.tools400.lpex.irpgformatter.statement.CollectedStatement;
import de.tools400.lpex.irpgformatter.utils.StringUtils;

/**
 * Formats embedded SQL statements like RDi with the SQL formatter of IBM i
 * Access Client Solutions.
 * <p>
 * If the IBM preference "Formatting" of the ILE RPG SQL formatting is enabled,
 * <code>EXEC SQL</code> is put on a line of its own and the SQL statement is
 * formatted one SQL indent deeper. Otherwise only the casing is changed, if the
 * IBM preference "Automatic uppercasing" is enabled.
 * </p>
 * <p>
 * The methods throw a {@link SqlNotFormattedException} and the caller only
 * indents the statement, if the SQL formatter is not available or reports a
 * syntax error, if it changed more than the blanks and the casing outside of
 * the literals, if a literal is continued on the next line or if a line would
 * exceed the end column.
 * </p>
 * <p>
 * A comment behind the semicolon does not belong to the SQL statement. It is
 * put behind the last line again. If it does not fit there, it gets a line of
 * its own: a comment of RPG in front of the statement, like the comment behind
 * a declaration, and a comment of SQL in front of the first word of the SQL
 * statement, because the RPG compiler does not know it.
 * </p>
 */
public class EmbeddedSqlFormatter implements RpgleSourceConstants {

    private static final Pattern EXEC_SQL_PATTERN = Pattern.compile("^(\\s*)(exec)(\\s+)(sql)(\\s*)(.*)$", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    /** A part, in which a semicolon does not count, or the semicolon */
    private static final Pattern SEMICOLON_PATTERN = Pattern.compile(SQL_LITERAL_OR_COMMENT_REGEX + "|" + SEMICOLON, Pattern.DOTALL);

    /** COMMIT and ROLLBACK */
    private static final Pattern SINGLE_WORD_PATTERN = Pattern.compile("([A-Za-z]+)(\\s*;)");

    private static final Pattern LITERAL_PATTERN = Pattern.compile("'(?:[^']|'')*'|\"(?:[^\"]|\"\")*\"");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");

    private static final String NEW_LINE = "\n";

    private final FormatterConfig config;
    private boolean isAvailable;

    public EmbeddedSqlFormatter(FormatterConfig config) {
        this.config = config;
        this.isAvailable = true;
    }

    /**
     * Returns <code>true</code>, if embedded SQL statements are formatted or
     * their casing is changed.
     */
    public boolean isEnabled() {

        if (!isAvailable) {
            return false;
        }

        return config.isFormatEmbeddedSql() || config.getSqlKeywordCasingStyle() != SqlCasingStyle.IGNORE
            || config.getSqlIdentifierCasingStyle() != SqlCasingStyle.IGNORE;
    }

    /**
     * Formats an embedded SQL statement.
     *
     * @param statement - the <code>EXEC SQL</code> statement
     * @param indent - the indent of the statement
     * @param endColumn - the end column
     * @return the formatted lines
     * @throws SqlNotFormattedException if the statement cannot be formatted
     */
    List<String> format(CollectedStatement statement, int indent, int endColumn) throws SqlNotFormattedException {

        ExecSql execSql = parse(statement);

        int sqlIndent = indent + config.getSqlIndent();
        String formatted = formatSql(execSql.sql, sqlIndent, endColumn, false);

        List<String> lines = new ArrayList<>();
        lines.add(StringUtils.spaces(indent) + applyKeywordCasing(execSql.exec) + SPACE + applyKeywordCasing(execSql.sqlKeyword));
        for (String line : formatted.split(NEW_LINE)) {
            // The SQL formatter does not indent a comment in front of the
            // first token.
            if (StringUtils.getIndent(line).length() < sqlIndent) {
                line = StringUtils.spaces(sqlIndent) + line.trim();
            }
            lines.add(StringUtils.trimR(line));
        }

        addComment(lines, execSql.behindSemicolon.trim(), indent, sqlIndent, endColumn);

        for (String line : lines) {
            if (line.length() > endColumn) {
                throw new SqlNotFormattedException(Reason.LINE_TOO_SHORT);
            }
        }

        return lines;
    }

    /**
     * Adds the comment, that followed the semicolon, behind the last line or,
     * if it does not fit there, on a line of its own.
     *
     * @throws SqlNotFormattedException if there is no room for the first word
     */
    private static void addComment(List<String> lines, String comment, int indent, int sqlIndent, int endColumn) throws SqlNotFormattedException {

        if (comment.isEmpty()) {
            return;
        }

        int lastIndex = lines.size() - 1;
        String lastLine = lines.get(lastIndex) + SPACE + comment;
        if (lastLine.length() <= endColumn) {
            lines.set(lastIndex, lastLine);
        } else if (comment.startsWith(COMMENT)) {
            lines.add(0, StringUtils.spaces(indent) + comment);
        } else {
            String blanks = StringUtils.spaces(sqlIndent);
            if (!CommentMover.insertInFrontOfFirstWord(lines, Collections.singletonList(blanks + comment), blanks, endColumn)) {
                throw new SqlNotFormattedException(Reason.LINE_TOO_SHORT);
            }
        }
    }

    /**
     * Changes the casing of an embedded SQL statement and keeps its lines.
     *
     * @param statement - the <code>EXEC SQL</code> statement
     * @return the lines with the new casing
     * @throws SqlNotFormattedException if the casing cannot be changed
     */
    List<String> adjustCase(CollectedStatement statement) throws SqlNotFormattedException {

        ExecSql execSql = parse(statement);

        String adjusted;
        Matcher singleWord = SINGLE_WORD_PATTERN.matcher(execSql.sql);
        if (singleWord.matches()) {
            // The SQL formatter returns ";ommit;" for "commit;" here.
            adjusted = applyKeywordCasing(singleWord.group(1)) + singleWord.group(2);
        } else {
            adjusted = formatSql(execSql.sql, 0, Integer.MAX_VALUE, true);
        }

        if (adjusted.endsWith(NEW_LINE)) {
            adjusted = adjusted.substring(0, adjusted.length() - NEW_LINE.length());
        }

        String text = execSql.indent + applyKeywordCasing(execSql.exec) + execSql.blanksBehindExec + applyKeywordCasing(execSql.sqlKeyword)
            + execSql.blanksBehindSql + adjusted + execSql.behindSemicolon;

        List<String> lines = Arrays.asList(text.split(NEW_LINE, -1));
        if (lines.size() != statement.numLines()) {
            throw new SqlNotFormattedException(Reason.NOT_UNDERSTOOD);
        }

        return lines;
    }

    /**
     * Returns <code>true</code>, if the formatted SQL statement differs from
     * the original statement only in the blanks and in the casing outside of
     * the literals and the delimited identifiers.
     *
     * @param original - the original SQL statement
     * @param formatted - the formatted SQL statement
     */
    public static boolean isSameStatement(String original, String formatted) {

        if (!getLiterals(original).equals(getLiterals(formatted))) {
            return false;
        }

        return normalize(original).equals(normalize(formatted));
    }

    /**
     * Splits an <code>EXEC SQL</code> statement into its parts.
     *
     * @throws SqlNotFormattedException if the statement must not be formatted
     */
    private static ExecSql parse(CollectedStatement statement) throws SqlNotFormattedException {

        if (statement.hasContinuedLiteral()) {
            throw new SqlNotFormattedException(Reason.CONTINUED_LITERAL);
        }

        Matcher matcher = EXEC_SQL_PATTERN.matcher(String.join(NEW_LINE, statement.getOriginalStatements()));
        if (!matcher.matches()) {
            throw new SqlNotFormattedException(Reason.NOT_UNDERSTOOD);
        }

        int endOfSql = findEndOfSql(matcher.group(6));
        if (endOfSql <= SEMICOLON.length()) {
            throw new SqlNotFormattedException(Reason.NOT_UNDERSTOOD);
        }

        return new ExecSql(matcher, endOfSql);
    }

    /**
     * Returns the index behind the semicolon, that ends the SQL statement, or
     * -1, if there is none.
     */
    private static int findEndOfSql(String text) {

        Matcher matcher = SEMICOLON_PATTERN.matcher(text);
        while (matcher.find()) {
            if (SEMICOLON.equals(matcher.group())) {
                return matcher.end();
            }
        }

        return -1;
    }

    private String formatSql(String sql, int initialIndent, int lineLength, boolean adjustCaseOnly) throws SqlNotFormattedException {

        String formatted;
        try {
            formatted = AcsSqlFormatter.format(sql, config, initialIndent, lineLength, adjustCaseOnly);
        } catch (LinkageError e) {
            // Neither bundle of the SQL formatter is installed.
            isAvailable = false;
            throw new SqlNotFormattedException(Reason.NOT_AVAILABLE);
        } catch (SqlNotFormattedException e) {
            throw e;
        } catch (Exception e) {
            IRpgleFormatterPlugin.logError("Unexpected error formatting SQL statement: " + sql, e); //$NON-NLS-1$
            throw new SqlNotFormattedException(Reason.NOT_UNDERSTOOD);
        }

        if (!isSameStatement(sql, formatted)) {
            throw new SqlNotFormattedException(Reason.NOT_UNDERSTOOD);
        }

        return formatted;
    }

    private String applyKeywordCasing(String keyword) {
        return config.getSqlKeywordCasingStyle().apply(keyword);
    }

    private static List<String> getLiterals(String text) {

        List<String> literals = new ArrayList<>();
        Matcher matcher = LITERAL_PATTERN.matcher(text);
        while (matcher.find()) {
            literals.add(matcher.group());
        }

        return literals;
    }

    private static String normalize(String text) {

        String withoutLiterals = LITERAL_PATTERN.matcher(text).replaceAll(SINGLE_QUOTE);

        return WHITESPACE_PATTERN.matcher(withoutLiterals).replaceAll("").toUpperCase(Locale.ROOT);
    }

    /**
     * The parts of an <code>EXEC SQL</code> statement.
     */
    private static final class ExecSql {

        private final String indent;
        private final String exec;
        private final String blanksBehindExec;
        private final String sqlKeyword;
        private final String blanksBehindSql;

        /** The SQL statement with its semicolon */
        private final String sql;

        /** The blanks and the comment behind the semicolon */
        private final String behindSemicolon;

        private ExecSql(Matcher matcher, int endOfSql) {
            this.indent = matcher.group(1);
            this.exec = matcher.group(2);
            this.blanksBehindExec = matcher.group(3);
            this.sqlKeyword = matcher.group(4);
            this.blanksBehindSql = matcher.group(5);
            this.sql = matcher.group(6).substring(0, endOfSql);
            this.behindSemicolon = StringUtils.trimR(matcher.group(6).substring(endOfSql));
        }
    }
}
