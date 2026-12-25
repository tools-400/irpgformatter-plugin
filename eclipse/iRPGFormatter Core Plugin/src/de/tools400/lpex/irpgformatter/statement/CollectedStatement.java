/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials 
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.lpex.irpgformatter.statement;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import de.tools400.lpex.irpgformatter.formatter.CannotAddLineSegmentException;
import de.tools400.lpex.irpgformatter.formatter.IncompleteStatementException;
import de.tools400.lpex.irpgformatter.formatter.RpgleFormatterException;
import de.tools400.lpex.irpgformatter.formatter.UnexpectedStatementTypeException;
import de.tools400.lpex.irpgformatter.lexer.RpgLexer;
import de.tools400.lpex.irpgformatter.lexer.RpgToken;
import de.tools400.lpex.irpgformatter.parser.StatementIdentifier;
import de.tools400.lpex.irpgformatter.parser.StatementType;
import de.tools400.lpex.irpgformatter.rules.RpgleSourceConstants;
import de.tools400.lpex.irpgformatter.utils.StringUtils;

public class CollectedStatement implements Iterable<String>, RpgleSourceConstants {

    private CollectedStatement parent;
    private List<CollectedStatement> headersOfBlock = Collections.emptyList();
    private final Set<CollectedStatement> alternativeHeaders = new LinkedHashSet<>();
    private CollectedStatement followingStatement;

    private List<String> collectedLines;
    private List<Boolean> leadingBlanksSignificant;
    private List<String> embeddedComments;
    private List<EmbeddedDirective> embeddedDirectives;
    private boolean isComplete;
    private boolean leftTrimNextLine;
    private boolean isAfterEof;
    private CollectedStatement unbalancedIfDirective;
    private LineComment commentBehind;

    private final RpgLexer lexer = new RpgLexer();
    private final List<List<RpgToken>> tokens = new ArrayList<>();
    private boolean isInsideLiteral;
    private boolean hasContinuedLiteral;
    private StringBuilder statement;

    private StatementType statementType;
    private int indentLevel;
    private int selectDepth;

    private List<CollectedStatement> children;
    private int keywordAlignColumn = -1; // -1 = not yet computed
    private int startLineNumber;

    public CollectedStatement(CollectedStatement parent) {
        this();

        this.parent = parent;

        if (parent != null) {
            this.headersOfBlock = new ArrayList<>();
            this.headersOfBlock.add(parent);
            this.headersOfBlock.addAll(parent.alternativeHeaders);
        }
    }

    public CollectedStatement() {

        this.collectedLines = new LinkedList<>();
        this.leadingBlanksSignificant = new ArrayList<>();
        this.embeddedComments = new LinkedList<>();
        this.embeddedDirectives = new LinkedList<>();
        this.isComplete = false;
        this.leftTrimNextLine = true;

        this.statement = new StringBuilder();

        this.statementType = null;
        this.indentLevel = 0;

        this.children = new LinkedList<>();
    }

    public int getStartLineNumber() {
        return startLineNumber;
    }

    public void setStartLineNumber(int startLineNumber) {
        this.startLineNumber = startLineNumber;
    }

    public int getEndLineNumber() {
        return startLineNumber + numLines() - 1;
    }

    public int getIndentLevel() {
        return indentLevel;
    }

    public void setIndentLevel(int indentLevel) {
        this.indentLevel = indentLevel;
    }

    /**
     * Returns the number of select groups that enclose the statement. The
     * branches of a select group and their statements get the extra indent of
     * the IBM preference "Indent WHEN/OTHER within SELECT statement".
     */
    public int getSelectDepth() {
        return selectDepth;
    }

    public void setSelectDepth(int selectDepth) {
        this.selectDepth = selectDepth;
    }

    public CollectedStatement getParent() {
        return parent;
    }

    /**
     * For a comment line, returns the statement, that follows it. Blank lines
     * and compiler directives in between are skipped. The comment line gets the
     * indent of this statement. Returns <code>null</code> for any other
     * statement or if no statement follows.
     */
    public CollectedStatement getFollowingStatement() {
        return followingStatement;
    }

    public void setFollowingStatement(CollectedStatement followingStatement) {
        this.followingStatement = followingStatement;
    }

    /**
     * Returns the statements, that can start the block, that encloses this
     * statement or that this statement ends. It is more than one, if a
     * conditional group in front of this statement has alternative headers in
     * its branches. The first one is that of the first way of the compiler.
     *
     * @return the headers, empty outside of all blocks
     */
    public List<CollectedStatement> getHeadersOfBlock() {
        return Collections.unmodifiableList(headersOfBlock);
    }

    /**
     * Adds a header of the same block in another branch of a conditional group.
     * It applies to the statements, that follow the group.
     */
    void addAlternativeHeader(CollectedStatement header) {
        alternativeHeaders.add(header);
        alternativeHeaders.addAll(header.alternativeHeaders);
    }

    public boolean isComplete() {
        return isComplete;
    }

    public void enforceComplete() throws RpgleFormatterException {
        setStatementComplete();
    }

    public StatementType getType() throws RpgleFormatterException {

        if (!isComplete) {
            throw new IncompleteStatementException(startLineNumber, getStatement());
        }

        return statementType;
    }

    public void add(String line) throws RpgleFormatterException {

        collectedLines.add(line);
        leadingBlanksSignificant.add(!leftTrimNextLine);

        if (isComplete) {
            throw new CannotAddLineSegmentException(getStartLineNumber());
        }

        if (isSingleLineStatement(line)) {
            tokens.add(new ArrayList<>());
            appendLineSegment(line);
            setStatementComplete();
            return;
        }

        List<RpgToken> lineTokens = lexer.addLine(line);
        tokens.add(lineTokens);
        if (!lineTokens.isEmpty() && lineTokens.get(0).is(RpgToken.Type.DIRECTIVE)) {
            // /IF, /ELSEIF, /ELSE and /ENDIF may appear within a free-form
            // declaration. The directive must keep its line, therefore it is
            // not added to the statement.
            embeddedDirectives.add(new EmbeddedDirective(line, statement.length()));
        } else if (!StringUtils.isNullOrEmpty(line) && !(isInsideLiteral && isBlankLine(line))) {
            buildStatement(line, lineTokens);
        }
    }

    /**
     * Adds a comment line, that continues the comment behind the last line of
     * the complete statement:
     *
     * <pre>
     * dcl-s total packed(15: 0); // the sum of all
     *                            // the lines
     * </pre>
     *
     * @param line - the line directly below the statement
     * @return <code>true</code>, if the line belongs to the statement
     */
    boolean addContinuedComment(String line) {

        if (!isComplete || !isLineComment(line) || !isContinuedCommentPossible()) {
            return false;
        }

        if (commentBehind == null) {
            commentBehind = getLineComments().getLastComment();
        }

        if (commentBehind == null || !commentBehind.addLine(line)) {
            return false;
        }

        collectedLines.add(line);
        tokens.add(lexer.addLine(line));
        leadingBlanksSignificant.add(false);

        return true;
    }

    /**
     * Returns <code>true</code> for declarations and calculations. The comments
     * of embedded SQL are left to the SQL formatter.
     */
    private boolean isContinuedCommentPossible() {

        switch (statementType) {
        case BLANK:
        case COMMENT:
        case COMPILER_DIRECTIVE:
        case COMPILE_TIME_ARRAY:
        case EXEC_SQL:
        case FREE_DIRECTIVE:
            return false;
        default:
            return true;
        }
    }

    /**
     * Returns the comments behind the code of the lines.
     */
    public LineComments getLineComments() {
        return new LineComments(collectedLines, tokens, statementType == StatementType.EXEC_SQL);
    }

    /**
     * Returns <code>true</code>, if the statement contains compiler directives
     * between its lines, such as <code>/IF</code> ... <code>/ENDIF</code>
     * within a <code>DCL-S</code> statement.
     */
    public boolean hasEmbeddedDirectives() {
        return !embeddedDirectives.isEmpty();
    }

    /**
     * Returns the compiler directives between the lines of the statement in the
     * order of the source.
     */
    public List<EmbeddedDirective> getEmbeddedDirectives() {
        return embeddedDirectives;
    }

    /**
     * Returns <code>true</code>, if the statement follows an <code>/EOF</code>
     * directive outside of a conditional group. The compiler ignores such
     * lines.
     */
    public boolean isAfterEof() {
        return isAfterEof;
    }

    public void setAfterEof() {
        this.isAfterEof = true;
    }

    /**
     * For an <code>/ENDIF</code> directive, returns the <code>/IF</code>
     * directive of the conditional group, if the branches of the group end with
     * different blocks and the source cannot be compiled with each of them.
     * Then the indentation of the following lines may be wrong. Returns
     * <code>null</code> otherwise.
     */
    public CollectedStatement getUnbalancedIfDirective() {
        return unbalancedIfDirective;
    }

    public void setUnbalancedIfDirective(CollectedStatement ifDirective) {
        this.unbalancedIfDirective = ifDirective;
    }

    public String getStatement() {
        return statement.toString();
    }

    public List<String> getOriginalStatements() {
        return collectedLines;
    }

    public boolean haveChildren() {
        return !children.isEmpty();
    }

    public void addChild(CollectedStatement child) throws RpgleFormatterException {
        if (child.getType() != StatementType.DCL_SUBF) {
            throw new UnexpectedStatementTypeException(child.getType(), getStartLineNumber(), child.getStatement());
        }
        // On several ways of the compiler, the parent can be the same.
        if (children.isEmpty() || children.get(children.size() - 1) != child) {
            children.add(child);
        }
    }

    public List<CollectedStatement> getChildren() {
        return children;
    }

    public int getKeywordAlignColumn() {
        return keywordAlignColumn;
    }

    public void setKeywordAlignColumn(int column) {
        this.keywordAlignColumn = column;
    }

    private boolean isSingleLineStatement(String line) {

        // **FREE directive
        // Comments
        // Compiler directives (start with /)
        // Compile Time Arrays (start with **CDATA)

        if (isEmpty()
            && (isFreeFormatMarker(line) || isLineComment(line) || isCompilerDirective(line) || isCompileTimeArray(line) || isBlankLine(line))) {
            return true;
        }
        return false;
    }

    private boolean isFreeFormatMarker(String line) {
        return "**FREE".equals(StringUtils.trimR(line).toUpperCase(Locale.ROOT));
    }

    private boolean isLineComment(String line) {
        return line.trim().startsWith(COMMENT);
    }

    /**
     * Returns <code>true</code> for a compiler directive at the start of a
     * statement: a slash followed by a letter.
     */
    private boolean isCompilerDirective(String line) {
        return StatementType.COMPILER_DIRECTIVE.pattern().matcher(line).find();
    }

    private boolean isCompileTimeArray(String line) {

        if (line.startsWith(COMPILE_TIME_ARRAY)) {
            return true;
        }

        return false;
    }

    private boolean isBlankLine(String line) {
        return line.trim().length() == 0;
    }

    public boolean isEmpty() {
        return statement.length() == 0;
    }

    /**
     * Adds a line to the statement. A semicolon ends the statement, three dots
     * continue a name on the next line and a plus or hyphen at the end of the
     * line continues a literal. {@link RpgLexer} tells, what belongs to a
     * literal, a comment or a delimited identifier.
     *
     * @param line - the line
     * @param lineTokens - the tokens of the line
     */
    private void buildStatement(String line, List<RpgToken> lineTokens) throws RpgleFormatterException {

        int start = leftTrimNextLine ? line.length() - StringUtils.trimL(line).length() : 0;

        for (RpgToken token : lineTokens) {
            switch (token.getType()) {
            case SEMICOLON:
                appendLineSegment(line.substring(start));
                setStatementComplete();
                return;
            case ELLIPSIS:
                appendLineSegment(line.substring(start, token.getStart()));
                collectComment(line, token.getEnd());
                return;
            case COMMENT:
                if (!token.getText().startsWith(SQL_BLOCK_COMMENT_START) && token.isComplete()) {
                    continueBeforeComment(line, start, token);
                    return;
                }
                break;
            case LITERAL:
                isInsideLiteral = token.isContinued();
                if (!token.getContinuation().isEmpty()) {
                    continueLiteral(line.substring(start, token.getEnd()), token.getContinuation());
                    return;
                }
                break;
            default:
                break;
            }
        }

        appendLineOrComment(line.substring(start));
    }

    /**
     * Appends the code in front of a comment, which ends the line, and collects
     * the comment. The statement goes on in the next line, also if the comment
     * contains a semicolon or a single quote. Like a whole comment line, the
     * comment is put in front of the formatted statement.
     */
    private void continueBeforeComment(String line, int start, RpgToken comment) {

        String code = StringUtils.trimR(line.substring(start, comment.getStart()));
        if (!code.isEmpty()) {
            appendLineOrComment(code);
        }
        // A comment of SQL stays in the lines of the statement
        if (comment.getText().startsWith(COMMENT)) {
            collectComment(comment.getText());
        }
    }

    /**
     * Appends the literal up to the continuation character. A plus continues
     * the literal at the first non-blank character of the next line, a hyphen
     * at its first character.
     */
    private void continueLiteral(String line, String continuation) {

        hasContinuedLiteral = true;
        appendLineSegment(line);
        if (HYPHEN.equals(continuation)) {
            leftTrimNextLine = false;
        }
    }

    /**
     * Collects a comment line or appends a line, that continues the statement,
     * with a blank, unless it ends with an opening bracket.
     */
    private void appendLineOrComment(String line) {

        if (isLineComment(line)) {
            collectComment(line.trim());
        } else if (line.endsWith(OPEN_BRACKET)) {
            appendLineSegment(line);
        } else {
            appendLineSegment(line + " ");
        }
    }

    private void setStatementComplete() throws RpgleFormatterException {

        statementType = StatementIdentifier.identifyStatementTypeInContext(this);

        if (parent != null) {
            StatementType parentEndOfBLockType = parent.getType().getEndOfBlockType();
            if (statementType == parentEndOfBLockType) {
                // Replace parent with super parent on END-* statements
                parent = parent.getParent();
            }
        }

        isComplete = true;
    }

    private void collectComment(String line) {
        embeddedComments.add(line.trim());
    }

    private void collectComment(String line, int i) {

        String lineSegment = line.substring(i).trim();
        if (isLineComment(lineSegment)) {
            collectComment(lineSegment);
        }
    }

    private void appendLineSegment(String line) {
        appendLineSegment(line, line.length());
    }

    private void appendLineSegment(String line, int i) {

        String lineSegment = line.substring(0, i);
        if (!leftTrimNextLine) {
            leftTrimNextLine = true;
        }

        statement.append(lineSegment);
    }

    public String[] getLines() {
        return collectedLines.toArray(new String[collectedLines.size()]);
    }

    public String getLine(int index) {
        return collectedLines.get(index);
    }

    /**
     * Returns <code>true</code>, if the leading blanks of a line are part of a
     * literal that is continued with a hyphen on the previous line. Changing
     * the indent of such a line would change the value of the literal.
     */
    public boolean isLeadingBlanksSignificant(int index) {
        return leadingBlanksSignificant.get(index);
    }

    /**
     * Returns <code>true</code>, if the statement contains a literal, that is
     * continued with a plus or a hyphen on the next line.
     */
    public boolean hasContinuedLiteral() {
        return hasContinuedLiteral;
    }

    public int numLines() {
        return collectedLines.size();
    }

    public String[] getEmbeddedComments() {
        return embeddedComments.toArray(new String[embeddedComments.size()]);
    }

    @Override
    public Iterator<String> iterator() {
        return collectedLines.iterator();
    }

    @Override
    public String toString() {

        StringBuilder buffer = new StringBuilder();

        buffer.append(getStatement() + "\n");
        for (CollectedStatement child : children) {
            buffer.append(" - " + child.getStatement() + "\n");
        }

        return buffer.toString();
    }
}
