/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.formatter;

import java.util.ArrayList;
import java.util.List;

import de.tools400.lpex.irpgformatter.Messages;
import de.tools400.lpex.irpgformatter.parser.StatementType;
import de.tools400.lpex.irpgformatter.preferences.FormatterConfig;
import de.tools400.lpex.irpgformatter.rules.casing.CalculationCasingRule;
import de.tools400.lpex.irpgformatter.rules.statements.ConditionParenthesesRule;
import de.tools400.lpex.irpgformatter.statement.CollectedStatement;
import de.tools400.lpex.irpgformatter.statement.LineComment;
import de.tools400.lpex.irpgformatter.statement.LineComments;
import de.tools400.lpex.irpgformatter.utils.StringUtils;

/**
 * Formats the calculation statements for the {@link RpgleFormatter}.
 * <p>
 * An embedded SQL statement is formatted with the SQL formatter of IBM. The
 * other statements get the outer parentheses of their condition and the casing
 * of their operation code and built-in functions, if the preferences ask for
 * it. Then the lines are indented by the nesting of the blocks. A comment
 * behind the code, that would exceed the end column, is moved or continued on
 * the lines below, see {@link CommentPlacer}. Apart from that the content of a
 * calculation statement is not changed.
 * </p>
 */
final class CalculationStatementFormatter {

    private final FormatterConfig config;
    private final List<FormatError> warnings;
    private final List<FormatError> informations;
    private final EmbeddedSqlFormatter embeddedSqlFormatter;
    private final ConditionParenthesesRule conditionParenthesesRule;
    private final CalculationCasingRule calculationCasingRule;

    /**
     * Creates a formatter of the calculation statements.
     *
     * @param config - the formatter configuration
     * @param warnings - receives the reason, why the parentheses of a condition
     *        were not changed
     * @param informations - receives the reason, why an embedded SQL statement
     *        is only indented
     */
    CalculationStatementFormatter(FormatterConfig config, List<FormatError> warnings, List<FormatError> informations) {
        this.config = config;
        this.warnings = warnings;
        this.informations = informations;
        this.embeddedSqlFormatter = new EmbeddedSqlFormatter(config);
        this.conditionParenthesesRule = new ConditionParenthesesRule(config);
        this.calculationCasingRule = new CalculationCasingRule(config);
    }

    /**
     * Formats a calculation statement.
     *
     * @param statement - the statement
     * @param type - the type of the statement
     * @param indent - the indent of the statement
     * @param endColumn - the end column
     * @return the formatted lines
     * @throws LineOverflowException if a line exceeds the end column
     */
    List<String> format(CollectedStatement statement, StatementType type, int indent, int endColumn) throws RpgleFormatterException {

        if (type == StatementType.EXEC_SQL) {
            return formatEmbeddedSql(statement, indent, endColumn);
        }

        List<String> lines = statement.getOriginalStatements();
        if (ConditionParenthesesRule.isCondition(type)) {
            lines = conditionParenthesesRule.apply(statement);
        }
        lines = calculationCasingRule.apply(lines);

        List<String> indentedLines = indent(statement, lines, false, indent, endColumn);
        if (ConditionParenthesesRule.isCondition(type) && conditionParenthesesRule.isBlankMissing(statement)) {
            warnings.add(new FormatError(statement.getStartLineNumber(), statement.getEndLineNumber(), type, Messages
                .bind(Messages.Warning_Warning_on_line_A_Parentheses_not_changed_Blank_missing_behind_B, statement.getStartLineNumber(), type.name()),
                null));
        }

        return indentedLines;
    }

    /**
     * Formats an embedded SQL statement. Its casing follows the IBM settings.
     * If it cannot be formatted, it is only indented and the reason is reported
     * as an information: the statement is not wrong.
     */
    private List<String> formatEmbeddedSql(CollectedStatement statement, int indent, int endColumn) throws RpgleFormatterException {

        List<String> lines = statement.getOriginalStatements();
        SqlNotFormattedException reason = null;

        if (embeddedSqlFormatter.isEnabled()) {
            try {
                if (config.isFormatEmbeddedSql()) {
                    return embeddedSqlFormatter.format(statement, indent, endColumn);
                }
                lines = embeddedSqlFormatter.adjustCase(statement);
            } catch (SqlNotFormattedException e) {
                reason = e;
            }
        }

        List<String> indentedLines = indent(statement, lines, true, indent, endColumn);
        if (reason != null) {
            informations.add(new FormatError(statement.getStartLineNumber(), statement.getEndLineNumber(), StatementType.EXEC_SQL,
                Messages.bind(getMessage(reason), statement.getStartLineNumber()), null));
        }

        return indentedLines;
    }

    private static String getMessage(SqlNotFormattedException e) {

        switch (e.getReason()) {
        case CONTINUED_LITERAL:
            return Messages.Information_Information_on_line_A_SQL_only_indented_Literal_is_continued;
        case LINE_TOO_SHORT:
            return Messages.Information_Information_on_line_A_SQL_only_indented_Line_too_short;
        case NOT_AVAILABLE:
            return Messages.Information_Information_on_line_A_SQL_only_indented_SQL_formatter_not_installed;
        default:
            return Messages.Information_Information_on_line_A_SQL_only_indented_Not_understood;
        }
    }

    /**
     * Indents the lines of a calculation statement.
     * <p>
     * The first line gets the indent of the statement. Continued lines keep
     * their indent relative to the first line or are lined up one level deeper,
     * see IBM preference "Preserve relative indentation of continued lines".
     * Lines, whose leading blanks belong to a literal continued with a hyphen,
     * are left unchanged.
     * </p>
     *
     * @param statement - the statement
     * @param lines - the lines of the statement, unchanged or changed by a
     *        rule, such as the casing of SQL or the parentheses of a condition
     * @param isEmbeddedSql - <code>true</code> for an <code>EXEC SQL</code>
     *        statement
     * @param indent - the indent of the statement
     * @param endColumn - the end column
     * @throws LineOverflowException if a line exceeds the end column
     */
    private List<String> indent(CollectedStatement statement, List<String> lines, boolean isEmbeddedSql, int indent, int endColumn)
        throws RpgleFormatterException {

        List<String> results = new ArrayList<>();
        LineComments comments = statement.getLineComments();
        CommentMover commentMover = null;

        int shift = indent - StringUtils.getIndent(lines.get(0)).length();
        // The rules neither add nor remove lines, so i is the index of the
        // original line, too
        for (int i = 0; i < lines.size(); i++) {

            // Follows the comment, that it continues
            if (comments.isContinuedComment(i)) {
                continue;
            }

            String line = lines.get(i);
            String formatted;
            if (i == 0) {
                formatted = StringUtils.spaces(indent) + line.trim();
            } else if (statement.isLeadingBlanksSignificant(i) || line.trim().isEmpty()) {
                formatted = line;
            } else if (config.isPreserveRelativeIndentOfContinuedLines()) {
                int lineIndent = Math.max(0, StringUtils.getIndent(line).length() + shift);
                formatted = StringUtils.spaces(lineIndent) + line.trim();
            } else {
                formatted = StringUtils.spaces(indent + config.getIndent()) + line.trim();
            }

            // A line, that is longer than the end column already, may keep its
            // length. Compared with the original line, because a rule may have
            // made the line longer.
            int maxLength = Math.max(endColumn, getMaximumLength(statement, comments, i));
            LineComment comment = comments.getComment(i);
            boolean isAdded;
            if (comment != null) {
                isAdded = CommentPlacer.add(results, StringUtils.trimR(formatted), comment, results.size(), endColumn, maxLength);
            } else if (formatted.length() <= maxLength) {
                isAdded = results.add(formatted);
            } else if (isEmbeddedSql) {
                if (commentMover == null) {
                    commentMover = new CommentMover(lines, indent, config.getIndent());
                }
                isAdded = commentMover.addLine(results, formatted, i, maxLength);
            } else {
                isAdded = false;
            }

            if (!isAdded) {
                throw new LineOverflowException(line.trim(), statement.getStartLineNumber() + i);
            }
        }

        if (commentMover != null && !commentMover.addCommentsInFront(results, endColumn)) {
            throw new LineOverflowException(lines.get(0).trim(), statement.getStartLineNumber());
        }

        return results;
    }

    /**
     * Returns the length of the original line or of the longest comment line,
     * that continues its comment.
     */
    private static int getMaximumLength(CollectedStatement statement, LineComments comments, int sourceIndex) {

        int maximumLength = statement.getLine(sourceIndex).length();
        for (int i = sourceIndex + 1; i < statement.numLines() && comments.isContinuedComment(i); i++) {
            maximumLength = Math.max(maximumLength, statement.getLine(i).length());
        }

        return maximumLength;
    }
}
