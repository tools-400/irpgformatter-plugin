# iRPGFormatter – Developer notes

How the plug-in works and how it is built. For its use, see [USAGE.md](USAGE.md), for its installation [README.md](README.md).

## Setup

* Clone the repository into the RDi workspace. The target platform is the running platform (RDi).
* Projects in `eclipse`:
  * `iRPGFormatter Core Plugin` with `iRPGFormatter Core Feature` is the product.
  * `Lpex Menu Extension Plugin` adds menu entries and actions to the LPEX editors. The core plug-in requires it
    (`de.tools400.lpex.menuextension.plugin`, `[1.1.0,2.0.0)`).
  * `iRPGFormatter iAgentBridge Plugin` with `iRPGFormatter iAgentBridge Feature` is the optional feature, that adds the
    tool `format_rpg` to the MCP server of iAgentBridge, see [iAgentBridge](#iagentbridge). It requires the plug-in
    `de.tools400.iagentbridge.core.plugin` (`[1.0.0.b002,2.0.0)`), whose projects (repository `iagentbridge-plugin`)
    must be in the workspace, too. Both projects are in `build.projects` of `build.properties` and in `site.xml`.
  * `iRPGFormatter Update Site` builds the update site.
  * `iRPGFormatter JUnit` and `Lpex Menu Extension JUnit` are plain Java projects with the unit tests, see [Tests](#tests).
    `iRPGFormatter iAgentBridge JUnit` is a fragment of `iRPGFormatter iAgentBridge Plugin`.
* Java 8 byte code, so that the plug-in runs in RDi 9.6.0.13 and later.
* Launch configurations for German, English, Italian and Dutch: one project per RDi version,
  `eclipse/iRPGFormatter Launches (RDi 9.6)`, `(RDi 9.8)` and `(RDi 9.9)`, because the selected bundles depend on the
  version. Import only the project of the running RDi version, then *Run Configurations* does not show the
  configurations of the other versions. They contain `iRPGFormatter iAgentBridge Plugin` and iAgentBridge with its UI
  tools (`-Diagentbridge.uiTools=true`), so that Claude Code can test a change in the test instance. The plug-ins of
  iAgentBridge, iSphere and IFS Projects come from the target platform, not from the workspace, also when their projects
  are open: a build of them does not change a running test instance. iRPGFormatter also runs without iAgentBridge in
  RDi: only `iRPGFormatter iAgentBridge Plugin` is not loaded then, and the arguments `-Diagentbridge...` have no
  effect. Install iAgentBridge with its UI tools, if Claude Code shall test. The configurations set
  `-Diagentbridge.port=39396`, `39398` or `39399`. Every plug-in has ports of its own, so that test instances of
  different plug-ins run at the same time and do not take the port of the RDi they were started from.
  `plugin_customization.ini` turns off the search of iSphere for updates, whose dialog would block the UI tools. The
  configurations of RDi 9.9 also set `-Djavax.net.ssl.trustStoreType=Windows-ROOT` and
  `-Djavax.net.ssl.trustStore=NONE`, as in `RDi.ini`: the test instance trusts the certificates of Windows. Without them
  a secure connection to an IBM i with a certificate of a company fails.
* Release: `build/iRPGFormatter Build/build/build.xml` (the same script as the other tools-400 plug-ins, settings in
  `build.properties`). The home page is `build/iRPGFormatter Homepage`.
* Tags: pushing a commit to `main`, that sets a release version (`x.y.z.r`) in `build.version`, tags this commit with
  `vx.y.z.r` (`.github/workflows/tag-release.yml`). The repository `irpgformatter` tags its commit `Release vx.y.z.r.` and
  creates the GitHub release the same way, when the update site ZIP is pushed.

## Architecture

All classes are below `de.tools400.lpex.irpgformatter` in `iRPGFormatter Core Plugin`.

| Package                    | Role                                                                                                   |
| -------------------------- | ------------------------------------------------------------------------------------------------------ |
| (root)                     | `IRpgleFormatterPlugin` (activator, logging), `Messages`, `Preload` (LPEX menu entry and format on save) |
| `actions`                  | `FormatLpexSourceAction` (action `iRPGFormatter.Format`, **Source > iFormat**), `FormatOnSaveListener` |
| `api`                      | Exported API for other plug-ins: `FileFormatter` formats a file like **Source > iFormat (RPG)**, see [iAgentBridge](#iagentbridge) |
| `handlers`, `handlers/jobs`, `handlers/resolvers` | **Source > iFormat (RPG)** in the Remote Systems view and in the Project Explorer: the resolvers expand the selection to sources, a job formats them in the background |
| `input`                    | Reading and writing a source: LPEX view (whole or selected lines), source member, stream file, local file |
| `parser`                   | `StatementType`, `StatementIdentifier`, `DirectiveType`, `BlockFinder` (expands a selection to whole blocks), `ConditionalBranches` and `DefinedNames` (conditional compilation) |
| `lexer`                    | `RpgLexer` splits a statement into words, literals and comments, see [Lexer](#lexer)                   |
| `statement`                | Collecting the lines into statements and nesting them into blocks                                      |
| `tokenizer`                | Tokens of a declaration                                                                                |
| `formatter`                | `RpgleFormatter` and the formatters of the parts of a source                                           |
| `rules`, `rules/statements`, `rules/casing` | The formatting rules                                                                  |
| `preferences`              | Preferences, `FormatterConfig`, profiles                                                               |
| `preferencepages`          | Preference page with preview, proxy page at the root of the preferences, editor of the word lists      |
| `menu`, `expressions`, `utils` | LPEX menu extension, property testers of `plugin.xml`, helpers                                     |

### Formatting a source

1. **Statements.** `ContinuationHandler.collectStatements()` joins the source lines into `CollectedStatement`s. A statement
   keeps its original lines, the text without comments, the comments and the compiler directives between its lines, and
   whether a literal is continued. `RpgLexer` tells, where the literals and comments are.
   `StatementIdentifier` classifies a statement by `StatementType`, which also tells blocks, their end and branches.
2. **Nesting.** A stack of open blocks gives each statement its indent level and the number of enclosing `SELECT` groups.
   * `CompilePaths` follows the ways of the compiler through the `/IF` groups. A `CompilePath` has the stack of open blocks
     and the condition names, that are known on this way (`DefinedNames`). `ConditionalGroup` splits the ways at `/IF`: each
     branch starts with the blocks that are open there, and a known name selects the branch. At `/ENDIF`, the ways with the
     same open blocks are one way again, so that there is only one, as long as the branches agree. The others stay, until a
     later group closes the difference. The first way decides the indent and the errors, the others only see the statements
     (`nestStatement()`). It stays the first one behind a group, whatever branch it takes. A statement behind a group knows
     all alternative headers of its block (`getHeadersOfBlock()`), because the name of a procedure can depend on the branch.
   * A `/COPY` or `/INCLUDE` member can define names, therefore the names of `/DEFINE` and `/UNDEFINE` directives are not known
     behind it. But a name, with which a condition was tested, stays known, so that groups in front of and behind the member
     belong together.
   * A branch, that the compiler never reads, because the conditions contradict each other or because of `/EOF`, gets a way of
     its own, that ends at the `/ENDIF`.
   * A way, on which a statement ends a block, that is not open, or on which a declaration block stays open, is dropped.
     Then the `/ENDIF`, behind which the ways differ, refers to its `/IF` and `RpgleFormatter` reports a warning.
   * Lines after an `/EOF` outside of an `/IF` group are marked and not formatted.
   * Calculation blocks, that are still open at the end of the block that encloses them (e.g. `IF` without `ENDIF` at
     `END-PROC`) or at the end of the source, are closed.
   * Declaration blocks, that an end statement leaves open (e.g. `DCL-DS` without `END-DS` at `END-PROC`), and declaration
     blocks, that are still open at the end of the source, are errors. The end statement closes the open blocks together
     with its own block, so that one error does not cause errors in the following statements. An end statement without its
     block is ignored, because a selection may start within the block. All errors are thrown together as
     `BlockStructureException`, ordered by line number, and the source is not formatted.
   * A comment line gets the level of the statement that follows it.
3. **Formatting.** `RpgleFormatter.format()` goes over the statements. The lines around a selection only tell the nesting
   (`formatSelection()`): those behind it close the blocks, that enclose it. If the source has an error behind the
   selection, the lines in front of it must do, otherwise the selection keeps the indent of its first line. The first block
   or statement of the selection also keeps its indent, if its first line was not selected, but added by
   `BlockFinder.expandSelection()`. The editor leaves this line unselected afterwards, so that a second format does not move
   the block. `BlockFinder` searches the blocks in the lines, that the compiler reads together (`ConditionalBranches`): the
   lines of the other branches are blank. The range of a block with alternative headers starts at the first header, not at
   the `/IF`, because the block keeps the indent of the first line of the range. `BlockFinder.findEndOfBlock()` tells, up to
   which line it keeps the indent. **Format declarations** and **Format calculations** decide, which statements are formatted; a
   comment line follows the statement after it.
   * Declarations are tokenized and rebuilt by `FormatterUtils` with the rules. A declaration with `/IF` ... `/ENDIF`
     between its lines is formatted section by section. A parameter of a keyword is never a keyword or a data type for
     `Tokenizer`, but a name can be spelled like one, such as `text` in `like(text)`. All checks for a word (special word,
     keyword, data type, function) use the same end of the word (`findEndOfWord()`). Only the name of a declaration can also
     end, where a value starts, because no blank is needed there: `dcl-c A'abc'`, see [Verified facts](#verified-facts).
   * `DeclarationComparator` compares each formatted declaration with the original one, without the tokenizer. If they differ
     in more than the casing, the blanks and the changes of the rules, the declaration keeps its original lines
     (`DeclarationChangedException`). A new rule, that changes more, must be added to `DeclarationComparator`.
   * Calculations are formatted by `CalculationStatementFormatter`: embedded SQL, outer parentheses, casing, indentation.
   * If a statement cannot be formatted (`LineOverflowException`, `RpgleFormatterException`), it keeps its original lines
     and becomes a `FormatError`. Unexpected exceptions are logged with their stack trace.
   * If RDi formats the calculations (**IBM formatter**), its formatter runs first in the editor. It may wrap embedded SQL
     and so change the number of lines. `RpgleLpexInput` therefore reads the lines when they are needed, and its `LineRange`
     keeps the number of lines behind the range instead of the last line. `FormatLpexSourceAction` and `FormatOnSaveListener`
     format the source once before it without writing the result, so that a source with errors stays unchanged.
4. **Writing.** The output writes the `FormattedResult` statement by statement from the bottom to the top, so that inserted
   and deleted lines do not move the statements above.

### Lexer

`RpgLexer` is the only class, that decides, where a literal, a comment or a delimited identifier starts and ends: with
escaped quotes, across the lines of a continued literal and in embedded SQL. It also separates words, built-in functions
and characters. All other classes work with its `RpgToken`s. **Do not search for quotes or slashes in another class**: before
2026-12-25 eight classes did that, each a little different, and an error had to be corrected in several of them.

* A token never spans lines, so that its position is the position in the line. The parts of a continued literal are tokens of
  their own (`isContinued()`, `getContinuation()`).
* `CollectedStatement` keeps the tokens of its lines. A rule, that gets changed lines, calls `RpgLexer.tokenize()` again.
* `OperationCode` tells for all rules, whether the first word of a calculation is an operation code, and its extender.
* The lexer does not know, what an asterisk means: this depends on the position, see
  [Special words in calculations](#special-words-in-calculations).
* `Tokenizer` builds the tokens of a declaration with their parameters from those of the lexer.
* `DeclarationComparator` is the only exception: it checks the result and therefore must not use the lexer.

### Problems view

The package `problems` and the view `views.FormatterProblemsView` show the problems of the formatted sources.

* `FormatterProblems` is the model: per `IProblemSource` the `FormatterProblem`s (severity, line, message), in the order of
  the sources. Formatting a source replaces its problems (`replace`), an empty list removes the source. The batch jobs change
  it in their thread, so it is synchronized; the view refreshes with `asyncExec`. `getSummary()` holds the result of the
  last batch job, the view shows it as its content description.
* `ProblemFactory` builds the problems: `BlockStructureException` (lines unchanged, the source was not written), the errors,
  warnings and information messages of `RpgleFormatter` (lines mapped with `FormattedResult.getFormattedLineNumber()`,
  because the formatted lines were written), a single error without line and the message of `RpgleFormatter.validateInput()` (not free format,
  unsupported source type) as an information (`Severity.INFORMATION`), because such a source is skipped, not wrong.
* `ProblemSeverityFilter` hides the severities, that are switched off in the view menu **Show Severity**; the view keeps
  the choice in its dialog settings (`hide.<SEVERITY>`) and shows the number of hidden entries in its content description.
* `IProblemSource` opens a source: `MemberSource` (`QSYSEditableRemoteSourceFileMember.open`, connects an offline
  connection), `RemoteStreamFileSource` (`SystemEditableRemoteFile.open`), `WorkspaceFileSource` (`IDE.openEditor`),
  `LocalFileSource` (`IDE.openEditorOnFileStore`) and `EditorSource` (the LPEX view of the format action and of
  **Format on save**). `EditorSources` maps an LPEX view to the source of its editor, so that the editor and the batch jobs
  use the same key: the local copy of Remote Systems knows its `QSYSEditableRemoteSourceFileMember` or
  `SystemEditableRemoteFile` (`SystemIFileProperties.getRemoteFileObject()`), other files are `WorkspaceFileSource` or, for
  an `IURIEditorInput`, `LocalFileSource`. Only if the source cannot be determined, the editor is an `EditorSource`, whose
  problems are removed, when the LPEX view is disposed.
* `ProblemNavigator.goTo()` opens a problem with a marker like the Problems view (`IDE.openEditor(page, marker)`), which
  opens the file of the marker and goes to it, also for the local copy of a member. Without a marker it opens the source
  (`IProblemSource.open()`) and puts the cursor on the line (`locate line` and `screenShow view` in LPEX, `selectAndReveal`
  in other text editors). `QSYSEditableRemoteSourceFileMember.open()` returns, before the editor has loaded the member, so
  the line could not be set right after it.
* `ProblemMarkers` (registered by the activator) keeps the markers in line with `FormatterProblems`: a job replaces the
  markers of the type `de.tools400.lpex.irpgformatter.core.plugin.problem` (`plugin.xml`: problem and text marker, not
  persistent like the problem markers of RDi) of all files, that have or had problems. The file of a source is
  `IProblemSource.getMarkerFile()` (`AbstractProblemSource`): the workspace file, the local copy of the editor
  (`EditorSources`) or the local copy of a member, that the batch job sets after the download
  (`IRpgleInput.getLocalResource()`). A stream file of the IFS, that a batch job reads without a local copy, has none.
* The annotation model of the LPEX editor does not take over the markers, that a file has, when the editor opens it, so it
  neither shows them nor goes to them. `EditorMarkerRefresher` (registered in `Preload`) changes an attribute of these
  markers, when an LPEX editor opens, at once and again after 200 ms; the model adds a changed marker, that it does not
  know (`AbstractMarkerAnnotationModel.modifyMarkerAnnotation`). Deleting and creating them again would break
  `IDE.openEditor(page, marker)`, which goes to the original marker.
* The format action and **Format on save** show the view with `VIEW_VISIBLE` (the editor keeps the focus) and select the
  first problem of the source (`FormatterProblemsView.show(IProblemSource)`), because a new source is added at the end of
  the list. They do not show it for information messages only: such a source, e.g. with a continued literal in embedded SQL,
  has the same message each time. The batch handlers show it with `VIEW_ACTIVATE`. `plugin.xml` stacks the view on the Problems view.

### Embedded SQL

`EmbeddedSqlFormatter` formats `EXEC SQL` statements with the SQL formatter of IBM i Access Client Solutions.
`AcsSqlFormatter` is the only class, that refers to its classes (`com.ibm.ibmi.sql.formatter.impl`). RDi 9.6 provides them in
the bundle `com.ibm.ibmi.sql.parser.lpg`, RDi 9.9 in `com.ibm.ibmi.sql.parser` and RDi 9.8 in both bundles, with the newer
formatter in `com.ibm.ibmi.sql.parser`. `MANIFEST.MF` requires both bundles with `resolution:=optional` and
`com.ibm.ibmi.sql.parser` first. `Require-Bundle` searches the bundles in this order, so RDi 9.8 uses the newer formatter;
keep the order. If neither bundle is installed, the `LinkageError` is caught and the statement is only indented.

The formatter of RDi 9.6 prints its parser statistics and the syntax tree to `System.out`. In RDi this output is not
visible, in the JUnit output it is.

What the SQL formatter returns, is taken without a check. If it reports a syntax error, if a literal is continued or if a line
exceeds the end column, the statement is only indented. `SqlNotFormattedException` has the reason, which
`CalculationStatementFormatter` reports as an information message.

A comment behind the semicolon is split off, because it would become a part of the SQL statement. `addComment()` puts it
behind the last line again. If it does not fit, only a comment with `//` can be put in front of `EXEC SQL`.

The SQL formatter is not thread-safe: called in parallel, it puts for example the closing bracket of an `INSERT` into another
column. The format jobs have no scheduling rule, therefore `AcsSqlFormatter.format()` is synchronized. RDi itself does not
use this lock.

If only the casing is changed, the SQL formatter returns `;ommit;` for `commit;` and `;ollback;` for `rollback;` (RDi 9.6, 9.8
and 9.9). `adjustCase()` therefore changes a statement of one word itself.

If a word does not fit into the line, the SQL formatter goes back and tries other line breaks, for some statements without
end: RDi would hang, e.g. while the end column 100 is typed on the property page and is 10 for a moment. No minimum width
prevents that, it depends on the statement. The SQL formatter cannot be cancelled, but it reads the length of the line and
the indents from its settings all the time. `AcsSqlFormatter.LimitedSettings` counts these queries and throws a
`SqlFormatterException` after too many of them. The SQL formatter throws the same class itself, e.g. if there is no room for
a comment; it extends `Error`.

### Format on save

LPEX has no general pre-save hook in RDi 9.8: `LpexAbstractTextEditor.performSave()` does not call
`LpexViewListener.saving()`. `Preload` therefore registers an `IExecutionListener` for the commands
`org.eclipse.ui.file.save` and `org.eclipse.ui.file.saveAll`. Saving an editor, when it is closed, is not covered.

### Format jobs

RDi's `QSYSEditableRemoteSourceFileMember.download()` ends the monitor, that it gets. `AbstractFormatJob` therefore gives
each source a `SubMonitor` of its own.

### iAgentBridge

The package `de.tools400.lpex.irpgformatter.api` is the only exported package of the core plug-in:

* `FileFormatter.formatWorkspaceFile(IFile)` runs `FormatStreamFileJob`, `formatLocalFile(File)` runs
  `FormatJavaIoStreamFileJob`, each with one file: the job is scheduled and joined, so the methods block and must not be
  called in the UI thread. The counts of `IFormatPostRun.postRun()` tell, whether the file was formatted; the problems
  are read from `FormatterProblems` with the key of the `IProblemSource` of the job. `changed` compares the bytes of the
  file before and after the job. Like the menu, the job replaces the problems in the view and the markers; unlike the
  handlers, `FileFormatter` shows no dialog and does not activate the view.
* `formatWorkspaceFile()` refreshes the folder `.settings` of the project first: Eclipse keeps the settings of a project
  in memory and reads a file, that was changed outside of RDi, e.g. by `git pull`, only after a refresh.
* `FileFormatter.findWorkspaceFile(File)` returns the file of the innermost open project.
  `FileFormatter.isLocalCopyOfRemoteFile(IFile)` is `SourcePreferences.isLocalCopyOfRemoteFile()`.
* `FileFormatResult` (status `FORMATTED`, `SKIPPED`, `FAILED`, `CANCELED`, `changed`, project settings, problems) and
  `FileFormatProblem` (severity, line, message) have no Eclipse types; `FileFormatResult.create()` derives the status
  from the counts of the job: a file, that was not formatted and has only information messages, is skipped.
* The two methods have different names, because a test, that calls an overloaded method, of which one variant takes an
  Eclipse type, does not compile in the JUnit project in RDi.

`iRPGFormatter iAgentBridge Plugin` contributes `FormatRpgTool` to the extension point
`de.tools400.iagentbridge.core.plugin.tools` (see `EXTENDING.md` of iAgentBridge). The tool maps each path to a file of
an open project (`FileFormatter.findWorkspaceFile()`) or else to a local file, refuses local copies of Remote
Systems and files of editors with unsaved changes (checked in the UI thread), refreshes the workspace file and calls
`FileFormatter`. `FormatRpgReport` builds the JSON of the result without Eclipse types.

## Rules

* `rules/statements`: rules that change the tokens of a declaration (`IStatementRule`) and rules that work on the list of
  all statements before formatting (`IStatementListRule`, e.g. `RemoveEmptyCommentLinesRule`,
  `RemoveEmptyLinesBeforeDclPiRule`), and `ConditionParenthesesRule` for calculations.
* `rules/casing`: the casing of keywords, data types, declaration types, special words, directives and compile time arrays
  by the word lists, and `CalculationCasingRule` for calculations.
* A new rule is a `*Rule` class of its own, integrated via `IStatementRule` or `IStatementListRule`.

### Empty comment lines

`RemoveEmptyCommentLinesRule` works in three steps on the list of statements:

1. Every empty `//` line is marked for suppression (it is written as an empty line).
2. At a structural marker - a separator line such as `//---` or the ILEDoc delimiter `///` - it scans backward and restores
   the suppressed lines, as long as the line in front is a comment.
3. From the code line found in step 2 it scans forward and suppresses the leading empty `//` lines again, up to the first
   non-empty comment.

Lines within an ILEDoc block and within `@formatter:off` regions are not touched. `RemoveEmptyLinesBeforeDclPiRule` runs
after it, so that the lines suppressed by it are removed in front of a `dcl-pi` as well.

### Special words in calculations

`CalculationCasingRule` goes over the tokens of a statement and remembers its `Position` across the lines:

* An asterisk behind an operand (a name, a number, a literal, a built-in function, a special word or `)`) is a
  multiplication. A special word starts, where an operand is expected: at the start of the statement, behind an operator or
  `(`, behind the operation code and its extender (only, if the first word is in the list of operation codes).
* Behind `CLEAR`, `RESET`, `IN`, `OUT`, `UNLOCK` and `TEST` several special words may follow each other
  (`WITHIN_OPTIONS`).
* `AND`, `OR`, `TO`, `DOWNTO`, `BY` and `IN` are operators only behind an operand and `NOT` only, where an operand is
  expected. Else they are names, and so is the last part of a name, that is continued with `...` (`WITHIN_NAME`).

### Special words with an attachment

`FormatSpecialWordsRule.findSpecialWord()` separates a special word from what is attached to it: the separator of a date or
time format (`*DMY/`, `*ISO0`) or the literal of a figurative constant (`*ALLX'00'`). `Tokenizer` (declarations) and
`CalculationCasingRule` use it, so that both take the same words for special words. Only the known formats may have a
separator, so that other names, that end with `0`, do not match. A new date or time format must be added to its pattern as
well as to the word list.

### Comments behind the code

* `LineComment` is the comment behind the code of a line with the comment lines, that continue it. `ContinuationHandler` adds
  those behind the semicolon to the `CollectedStatement`, so that they belong to the statement everywhere, such as in a
  selection. They are not part of `getStatement()`.
* `LineComments` finds the comments in the original lines, because a rule, such as `ConditionParenthesesRule`, can move a
  comment behind the code, but not the comment line below.
* `CommentPlacer` puts the comments of declarations and calculations: behind the code, further to the left, wrapped, in front.
  The formatted lines of a declaration do not contain its comment (`RpgleFormatter.addComment()`).
* A comment of a calculation is put in front of its line, also if the line continues a literal. The compiler skips comment lines
  there, too, see [Verified facts](#verified-facts). So the comments of a statement keep their order.
* A part of a wrapped comment must neither become `//`, `///` nor a directive of the formatter (`LineComment.hasOwnMeaning()`).
  Then the line is broken earlier.
* `CommentMover` does this for embedded SQL, that is only indented, without wrapping. A line, that continues a literal, must not
  get a comment line in front of it there (SQL0010), so the comments go in front of the statement. They are collected and
  added at the end, so that they keep their order.

### Outer parentheses of conditions

`ConditionParenthesesRule` leaves a statement unchanged, if the condition does not start on the line of the operation code,
if an opening parenthesis ends its line or a closing parenthesis starts its line, if a literal is continued, or if a
parenthesis, that is not the operation extender `(M)` or `(R)`, follows the operation code without a blank, see
[Verified facts](#verified-facts). A blank between the operation code or its extender and the condition is optional.

### Casing

The casing rule of the calculations replaces a word only with the same word in another casing (`replace()`), also if a word list
has another spelling. Literals and comments are tokens of their own, so that it never changes them.

## Preferences

### IBM settings

iRPGFormatter reads these preferences of RDi (plug-in `com.ibm.etools.iseries.edit`) and links their pages:

| Key                                                                                  | Page (ID)                                                                            | Setting                                        |
| ------------------------------------------------------------------------------------ | ------------------------------------------------------------------------------------ | ---------------------------------------------- |
| `RPGLE.FORMATTING.start`, `.end`, `.length`                                          | Formatter (`com.ibm.etools.iseries.edit.preferences.formatter.ISeriesFormatterPreferencePageRPGILE`) | Start column, end column, indentation |
| `RPGLE.FORMATTING.select`, `.multiple`                                               | Formatter                                                                            | Indent of WHEN/OTHER, relative indentation of continued lines |
| `SQLRPGLE.FORMATTING.base`, `.onComma`, `.onAndOr`, `SQLRPGLE.INDENT.S1_Blanks`      | Free-form SQL Formatting (`com.ibm.etools.iseries.edit.preferences.sql.ParserPreferencePageSQLRPGLEFormatting`) | Formatting, line breaks, SQL indent |
| `SQLRPGLE.FORMATTING.column80`, `.AcsSQLFormatter`                                   | Free-form SQL Formatting                                                             | Text beyond column 80, enhanced SQL formatter: only used by RDi |
| `SQLRPGLE.UPPERCASING.base`, `.base.value`, `.keywords`, `.identifiers`              | Free-form SQL Formatting                                                             | Automatic uppercasing                          |
| `com.ibm.etools.iseries.edit.preferences.parser.ilerpg.enter.autoclosecontrol.autoclosecontrolvalue` | Key Behavior (`com.ibm.etools.iseries.edit.ui.preferences.ParserPreferencePageRPGILEKeyBehavior.RPGILE`) | Style of **Automatic closure of control block** = keyword casing style |

The order of `SqlBreakStyle` and `SqlCasingStyle` matches the values of the IBM preferences.

* RDi accepts `*MAX` in any casing and stores it as it was typed. `Preferences` returns `*MAX` and stores it
  in a project.
* The end column `*MAX` is the length of the source lines. `LpexViewUtils.getMaxLineLength()` is only called for the
  LPEX editor; the format jobs run without LPEX and get the length from the field SRCDTA of the source file
  (`SourceMember.getSourceLength()`) or, for stream files, no limit. Both must return the same length.
* `SQLRPGLE.FORMATTING.column80` has no default value in RDi, so that its text is empty until the user changes it.
  `getIbmSettingValues()` therefore reads a boolean as a boolean: the import of a profile rejects an empty value.
* RDi reads `SQLRPGLE.FORMATTING.AcsSQLFormatter` only once, when the first SQLRPGLE source is opened. After the preference
  page has written the IBM settings into RDi, it calls `IBMRpgleFormatterUtils.switchSqlFormatter()`, like the page of IBM.
* `SQLRPGLE.FORMATTING.onCase`, `SQLRPGLE.FORMATTING.comments` and `RPGLE.FORMATTING.refactoring.enabled` have only a
  default value, but no field on the pages of RDi. They are no IBM settings of iRPGFormatter.

A project takes over only valid values from RDi (`Preferences.toValidIbmSettingValues()`). RDi can only have others, if its
preference file was edited: the fields of the page would show a valid value, but the project would not be formatted with
the stored one. A number is replaced by the nearest valid one, an unknown value of a list by the one, with which the
sources are formatted like before. The page names the replaced values.

The keys are also the names of the IBM settings in the file of a project (`Preferences.getIbmSettingNamesOfProject()`,
without the two settings, that only RDi uses) and the IDs of the IBM settings in a profile
(`Preferences.getIbmSettingNames()`), with the values as text as RDi stores them, e.g. `*MAX` or `EndXx`. A profile, that
is imported, gets only the IBM settings of the file (`ProfileData.getIbmSettings()`), so that the page knows, whether it
contains any; they do not count for the check, whether the profile is complete.

The import ignores an unknown setting, but rejects a profile with an invalid value (`checkIbmSettingValue()` and
`checkFormatterSettingValue()`). The rules are those for the file of a project: a boolean is `true` or `false`, a number has
the limits of its field on the page, an unknown value of a list is invalid.

Exported profiles are compared with text compare tools, so that the same settings must result in the same file.
`PreferencesProfileManager` sorts the word lists, because the ones of `Preferences` have the order of a hash table, and
writes the XML declaration and the line breaks itself, because the output of the `Transformer` with `INDENT` differs between
Java 8, 11 and 21, the versions of RDi 9.6, 9.8 and 9.9.

### Own settings

* The keys of the preferences, the IDs of the profile settings and the IDs in `plugin.xml` are persisted. Never rename them.
* **Format declarations** has the key `executeIrpgFormatter` of the former **Execute iRPG formatter**.
* **Format calculations** (`formatCalculations`) replaces **Execute IBM formatter** (`executeIbmFormatter`): as long as
  `formatCalculations` has its default value and `executeIbmFormatter` was switched off, the value is `OFF`.
  `setCalculationFormatter()` resets `executeIbmFormatter` to its default. A profile with `executeIbmFormatter` is converted
  the same way (`true` becomes `IRPG_FORMATTER`, `false` becomes `OFF`).
* `FormatterConfig` is a snapshot of the preferences for one run. The preference page builds one from its controls for the
  preview.

### Project specific settings

* `Preferences` has one instance per preference store: `getInstance()` for the workspace and `forProject()` for the
  `ProjectScope` of a project (file `.settings/de.tools400.lpex.irpgformatter.core.plugin.prefs`).
* The key `projectSpecificSettings` switches the settings of a project on. Then the result depends on the source, the
  file of the project and the version of iRPGFormatter only, so that a fork or another RDi formats the same way.
  `ProjectIsolationTest` formats with the same file in two environments, whose settings all differ, and compares all
  fields of `FormatterConfig` by reflection: a new setting is tested without a change of the test.
* Never read the preferences of the workspace in `formatter`, `rules`, `parser`, `statement` and `tokenizer`: their
  classes get a `FormatterConfig`. There is no constructor without it, so that the compiler finds a forgotten one.
  Convert the case with `Locale.ROOT`: in Turkish, `INZ` would become `ınz`.
* A project stores every setting with `putValue()`, also a default value: `setValue()` of `ScopedPreferenceStore`
  removes a value, that equals the default value, and the result would change, when a later version has another default
  value. A key of iRPGFormatter, that the project does not contain, has the default value.
  `removeProjectSpecificSettings()` resets all keys of the project.
* The IBM settings of a project have no default values and never those of RDi. If one is missing or invalid
  (`getInvalidIbmSetting()`) or a setting of iRPGFormatter is invalid, the sources of the project are not formatted
  (`validate()`): this is the file of version 2.2.0 or the result of a merge. The getters must not throw an exception
  then, because the user repairs the settings on the page: they return the default value or, for an IBM setting, 0. An
  IBM setting, that a later version uses in addition, needs a default value and must not be required, because no
  existing project has it.
* `setIbmSettingValues()` of the workspace writes into the settings of RDi. `forIbmSettingValues()` returns preferences
  with the IBM settings of the page, that are not saved yet, for the preview (`FormatterConfig.setIbmSettings()`).
* The IBM formatter gets no settings, but always uses those of RDi: `getCalculationFormatter()` of a project returns
  iRPGFormatter instead.
* `SourcePreferences` finds the preferences of a source for `FormatLpexSourceAction`, `FormatOnSaveListener` and the
  format jobs of local files (each source of a batch gets a formatter of its own). If the folder of a project contains
  another project, the innermost project with settings of its own applies: `findFilesForLocationURI()` returns the outer
  project first. It also returns linked files and folders, whose path can be shorter: they come last. Local copies of
  Remote Systems (properties of `SystemIFileProperties`, like `EditorSources`) and files outside of the workspace use
  the settings of the workspace.
* The property page is `IRPGFormatterPreferencePage` as `IWorkbenchPropertyPage`. Without project specific settings it
  shows the settings of the workspace and disables them with `ControlEnableState`. The state of the preview is always
  stored in the workspace.
* `IbmSettingsGroup` keeps the IBM settings of the page (`getValues()`, `null` = the settings of RDi) and whether they
  are written into RDi (`isApplyToRdi()`, only after the import of a profile on the preference page). Enabling the
  settings of the project and **Take Over RDi Settings** copy the settings of RDi. The page of an incomplete project
  shows the missing settings with the values of RDi and stores them, when it is saved.
* `IbmSettingFields` creates the fields: read-only on the preference page, editable on the page of a project. The
  spinners have the limits of `Preferences.getIbmSettingMinimum()` and `getIbmSettingMaximum()`, which are also checked
  by `validate()` and by the import of a profile: a spinner would silently change a value, that is out of range. RDi
  uses the casing of the SQL keywords and identifiers only with the style "Custom", so that a change of one of them
  stores all three settings.
* The import on the preference page compares the IBM settings by their names, as the formatter applies them
  (`Preferences.getIbmSettingDifferences()`). The rows of the settings are in a composite with two columns of equal
  width; the status line and the button are below it in one column of the group: a long link, that spans columns of
  equal width, makes `GridLayout` widen them beyond the group, and a control, that fills both columns, would hide the
  border of the group.

### Word lists

The defaults are in `resources`: `data_types`, `declaration_types`, `keywords`, `special_words`, `operation_codes` and
`built_in_functions.properties`. The key is the word in upper case, the value its spelling in UpperCamelCase. The lists
correspond to the ILE RPG Reference for IBM i 7.6 (SC09-2508-13) as of 2026-12-24, including the enhancements by PTF up
to the second half of 2026, which belong to IBM i 7.6 TR3 and 7.5 TR9 (available since 2026-12-04). The chapter "What's
New since 7.6?" and the [RPG Cafe](https://www.ibm.com/support/pages/rpg-cafe) name the enhancements of a later refresh.

`resources/word_lists.properties` holds the level of the lists, that the editor shows below every list: `LEVEL`, the
release and the Technology Refreshes of IBM i, and `DATE`, the day of the comparison with the reference (`yyyy-mm-dd`).
Change it together with the lists.

* The list of special words is used for the declarations and for the calculations. A word added for the calculations is
  formatted in the declarations, too.
* A word of a default list is an original: it cannot be removed and its key cannot be changed, only its spelling. A word,
  that is no original, was added by the user. The origin is not stored but derived from the default lists of the running
  version (`WordOrigin`): a word, that a user added, becomes an original, when a later version adds it to the defaults.
* The workspace and a project store only the differences of a list to the default list (`WordListChanges`, keys
  `keywordChanges` etc.), one word per line; the line separator is always `\n`. `diff()` computes them from the list, that
  the editor shows, without the former value: "Use Default List" and "Restore Defaults" remove all changes, and an
  original, that is missing in a list, is ignored. A change, that equals the default spelling of the running version, is
  removed, when the list is saved, so that colleagues with other versions may format differently; the team uses one
  version (`USAGE.md`).
* Versions 2.3 and 2.4 stored an empty spelling for a removed word. `apply()` ignores it, and the next save removes it.
* Up to version 2.4 the workspace stored the whole list under `dataTypes`, `declarationTypes`, `keywords`,
  `keywordParameters`, `operationCodes` and `builtInFunctions`, once a user changed it. As long as such a key exists and
  the changes do not, e.g. after an update, `WordListCache` reads its differences with `diff()`; saving the list removes
  it. The changes apply before it: **File > Import > Preferences** with "Import all" adds the keys of the file and keeps
  the others (tested in RDi 9.6), so that the import of an `.epf` file of this version must win over a whole list, that
  was never saved again. An `.epf` file of version 2.4 changes the lists only, until they are saved with this version.
  The whole list contains the default words of the version, that wrote it: words removed from the defaults by version
  2.3.1, e.g. `*BYREF`, and former spellings, e.g. `Nomain`, appear as added or changed until "Use Default List". After
  a downgrade to version 2.4 the workspace has the default lists.
* A profile contains the whole lists, because a former version would read a profile with differences only as complete
  lists. If a default word is missing in a profile, it keeps its current spelling (`takeOver()`), because the list of a
  former version does not contain the new words.
* `StatementIdentifier` always uses the default lists (`FormatterConfig.fromDefaultWordLists()`): `LIKEDS` tells, that a
  data structure has no `END-DS`, and `OVERLOAD`, that a prototype has no `END-PR` (ILE RPG Reference 7.3, page 459).
  This is syntax and independent of the word lists of the user.

## Translations

`messages*.properties` (English, German, Italian, Dutch) in package `de.tools400.lpex.irpgformatter` and
`plugin*.properties`:

* ISO-8859-1 with direct umlauts, no `\uXXXX` escapes. Eclipse reads `.properties` as ISO-8859-1, whatever the project
  encoding says; a file written in UTF-8 shows garbled umlauts on Java 8 (RDi 9.6).
* Every key in all four files with the same placeholders.
* An apostrophe in a message with placeholders is written as `''`.

## Tests

* `iRPGFormatter JUnit`: JUnit 4, *Run As > JUnit Test* in RDi. The tests extend `AbstractTestCase`, which switches
  `PreferenceStoreProvider` to its test mode; they do not need OSGi.
* Outside of RDi (`org.junit.runner.JUnitCore`), the classpath needs the classes and `resources` of the core plug-in and the
  bundles of RDi. In RDi 9.8 and 9.9, `com.ibm.ibmi.sql.parser` and `lpg.runtime` contain nested jars
  (`runtime/sql.tools.jar`, `runtime/sqlparser.jar`, `lpgruntime.jar`), which have to be extracted; in RDi 9.6 the
  formatter is in `com.ibm.ibmi.sql.parser.lpg`, which has no nested jars. Without the formatter `EmbeddedSqlTest` fails,
  because `AcsSqlFormatter` falls back (`LinkageError`).
* With the bundles of RDi 9.6, run the tests with its Java 8 (`C:\IBM\RDi_096\jdk`). It does not read `@argfiles`, so put
  the classpath into the `Class-Path` of a jar, that contains only a manifest.
* `FileFormatResultTest` tests the status of `FileFormatResult`. `iRPGFormatter iAgentBridge JUnit` (a fragment, run
  with *Run As > JUnit Test*) tests the JSON of `format_rpg` in `FormatRpgReportTest`; outside of RDi it needs Gson and
  the classes of `iAgentBridge Core Plugin` on the classpath.
* Code coverage: see `eclipse/iRPGFormatter JUnit/CODE_COVERAGE.md`.

## Verified facts

* IBM i 7.5, TGTRLS `*CURRENT`, 2026-12-24: `*YEAR *SIZE` is a multiplication with the field `SIZE`, also with the blank.
  Fields can be named `BY`, `TO`, `AND`, `OR`, `DOWNTO` and `IN`, also as a parameter, an index and the index of `FOR`, and
  within a data structure. `NOT` is always the operator. `FOR-EACH b IN *IN;` is accepted.
* As above: two special words follow each other in `CLEAR` and `RESET` (`*NOKEY *ALL`, not `*ALL *NOKEY`), in `IN` and `OUT`
  (`*LOCK *DTAARA`) and in `TEST(DE) *MDY *DATE;`, not behind the message type of `SND-MSG` (RNF0203) and not in `DSPLY`
  (RNF0637). No blank is needed in front of the asterisk, neither between them nor behind any operation code, whose operand
  may be a special word (`return*on;`, `if*in01;`, `reade*key file;`, `on-error*all;`). `TEST` takes an asterisk directly
  behind the format for a separator and rejects it (RNF5290).
* As above: no blank is needed between an operation code and `%`, `'` or `+` either (`if%len(c)=1;`, `dsply'abc';`,
  `if+1=n;`), whereas `if-1=n;` is rejected (RNF5347).
* As above: `%CHAR`, `%DATE`, `%TIME` and `TEST` accept `0` behind every date and time format, `*JOBRUN` and `*LONGJOBRUN`
  included, and the separators `/ - . , &` behind the formats with a 2-digit or 3-digit year, `*MDYY`, `*DMYY`, `*YYMD` and
  `*LONGJUL`; `*HMS` takes `: . , &`, the others only their own separator. A declaration rejects `0` (RNF0619).
* IBM i 7.5 with the RPG PTFs of fall 2026, 2026-12-24: `%INFO` accepts `*JOBDATFMT` and `*JOBDECFMT` and rejects
  `*JOBDATFM` and `*JOBDECFM` (RNF0604), which the table of the ILE RPG Reference 7.6, page 723, seems to name, because it
  breaks the words behind the `M`. The subfield of the PSDS is `*PARMS` (page 193), `*PARM` (page 459) is rejected
  (RNF3308). The events `*XML_START_PREFIX_MAPPING` and `*XML_END_PREFIX_MAPPING` (page 106, not in the table on page 1051)
  are accepted.
* IBM i 7.5, 2026-12-24: in a statement, outside of literals, the compiler rejects the return points of `ENDSR` (`*CANCL`,
  `*DETC`, `*DETL`, `*GETIN`, `*OFL`, `*TOTC`, `*TOTL`), the cycle steps `*INIT` and `*TERM`, and `*LIBL` and `*CURLIB`
  (RNF5024, RNF0604, RNF0633 etc.). `endsr '*OFL'` and `bnddir('*LIBL/QC2LE')` are accepted, and so are `*LIBL` and
  `*CURLIB` in `/COPY`. The formatter changes neither literals nor the names of a directive, therefore these words are not
  in the list of special words.
* IBM i 7.5, TGTRLS `*CURRENT` and `V7R3M0`, 2026-12-24: the compiler rejects an expression as the parameter of a keyword
  and as the value of a constant, such as `dim(MAX_A + 1)`, `inz('a' + 'b')`, `const(5 + 3)` and `dcl-c X 5 * 3` (RNF0312,
  RNF3312 etc.). The tokenizer does not know them either; `DeclarationComparator` keeps such a declaration as it is. The
  index of an array in `inz(%addr(arr(3)))` and a figurative constant like `*all'a: b'` are accepted.
* IBM i 7.5, TGTRLS `*CURRENT` and `V7R3M0`, stream file and source member, 2026-12-24: the RPG compiler accepts a
  tab between the words of a statement, in front of a sub-field, parameter or calculation, in a literal and at the end of a
  line. It rejects a tab in front of a `DCL-xx` or `END-xx`, that starts a statement. `Tokenizer.replaceTabs()` therefore
  treats a tab outside of literals and comments like a blank.
* IBM i 7.5, as above, 2026-12-24: behind a `+`, that continues a literal, the compiler skips a tab at the start of the next
  line like a blank, although the ILE RPG Reference 7.3, page 311, speaks of the first non-blank character only. Behind a `-`
  it keeps the tab, and a tab in front of the `+` belongs to the literal. `RpgLexer` reads a literal the same way,
  and `FormatterUtils.findBreakpointInLiteral()` never breaks a literal in front of a tab, which would change its value.
* IBM i 7.5, TGTRLS `*CURRENT` and `V7R3M0`, 2026-12-24: the compiler skips comment lines and blank lines between the parts of
  a continued literal, behind a `+` and a `-`, whatever the comment contains (`'`, `;` or a `+` at the end). So a line, that
  starts with `//`, never continues a literal. In a definition it takes a line, that starts with `/if`, `/elseif`, `/else` or
  `/endif`, for the directive even there, whereas `/copy`, `/include`, `/title`, `/eof` or a path such as `/ifs/x` continue
  the literal. `RpgLexer` skips such comment and blank lines, and `FormatterUtils` does not break a literal in
  front of `//` or a conditional directive. Known difference: `RpgLexer` takes a conditional directive within a
  literal for text.
* IBM i 7.5, TGTRLS `*CURRENT` and `V7R3M0`, 2026-12-25: the value of a constant can follow its name without a blank:
  `A'abc'`, `A*on`, `A*all'ab'`, `A-5`, `A+5`, `A,5`, `A%size(b)`, with `*CURRENT` also in `DCL-ENUM`, which `V7R3M0` does
  not know. The name is as long as possible: `Bd'2026-01-01'` is the name `Bd` and a character literal. `A.5` (RNF0622),
  `A(5)` and `Aconst(5)` (RNF3308) are rejected, and so is `dcl-ds*n`.
* IBM i 7.5, `CRTSQLRPGI`, TGTRLS `*CURRENT` and `V7R3M0`, 2026-12-25: behind the semicolon of an `EXEC SQL` statement,
  comments with `//`, `--` and `/* */` are accepted, and so are comment lines and comments with `//` between its lines.
* IBM i 7.5, `CRTSQLRPGI`, 2026-12-24: in an embedded SQL statement a line, that starts with `//`, continues a literal
  (`'http:+` and `//host/path'` are `'http://host/path'`). Comment lines and blank lines between the parts of a literal are
  errors there (SQL0010). Therefore `RpgLexer` does not skip them in embedded SQL.
* RDi 9.6, 2026-12-23: the IBM formatter wraps embedded SQL in the whole source and in selected lines, so that the number of
  lines changes. It leaves a source unchanged, that it cannot parse, e.g. with a declaration behind a calculation.
* 2026-12-23, bytecode of RDi 9.6, 9.8 and 9.9: the preference pages allow the start column 1 to 80, the indentation and
  the indent of WHEN/OTHER 0 to 20, the SQL indent 1 to 20 and an end column of at least 1 or `*MAX`.
* 2026-12-23, the SQL formatters of RDi 9.6, 9.8 and 9.9 with 94 statements of tools-400 projects: in lines of 40 or more
  characters, they need up to 4 queries of the settings for each character of the statement. In shorter lines, it is up to
  75 (`SET OPTION` in lines of one character) or an endless loop, the longest room behind the SQL indent, in which that
  happened, was 36 characters. Artificial statements exceed the limit of 100, although the SQL formatter would return: an
  `INSERT` with 500 columns in lines of 30 characters, for which it needs 10 to 18 seconds without the limit, and in RDi
  9.8 and 9.9 `CASE` nested 12 times in `THEN` in lines of 36 characters. They are only indented.
* RDi 9.6, 2026-12-23: a source member with `RCDLEN(112)` has the same lines, sequence numbers and dates, whether it is
  formatted and saved in the editor or formatted in the Remote Systems view, with the end column `*MAX` and with 80. RDi
  saves a line of 110 characters as 100 without a message. The Remote Systems view uploads the member after the message
  about the number of the formatted members.
* RDi 9.6, 2026-12-23: RDi logs `QSYSObjectService.getFileOverride` with an `InterruptedException`, when a source with an
  externally described file is opened, without iRPGFormatter, too: `LiveModelSupport.dispose()` interrupts the parser.
* 2026-12-23, LPEX and jt400 of RDi 9.6 without an IBM i: RDi sets `save.textLimit` of a source member to the record
  length, 112 for `RCDLEN(112)`. LPEX counts the sequence number and the date (`sequenceNumbers 1 6 7 6`), so that it
  truncates the text to 100 characters, when the member is saved. The IBM formatter uses the 112 for `*MAX`
  (`LiveModelSupport.loadRightMargin()`). `save.textLimit` of a stream file is `default`; a general text limit of the
  LPEX preferences is only in `current.save.textLimit` and does not apply to the format jobs.
* 2026-12-22, Eclipse 4.6 with the bundles of RDi 9.6: after `refreshLocal()` of the folder `.settings`,
  `ScopedPreferenceStore` returns the values of a file, that was created, changed or deleted outside of Eclipse, before it
  the former ones. `findFilesForLocationURI()` returns the file in the outer project before the file in the inner project.
* 2026-12-22: the SQL formatter of IBM i Access Client Solutions formats 2 of 26 statements differently in RDi 9.8 and
  9.9 and most of them differently in RDi 9.6. With the locale `tr_TR` it reports a syntax error.
* RDi 9.6, 2026-11-20: `format_rpg` writes the same bytes as **Source > iFormat**: 32 sources of Peek/400 and XMLGEN in a
  project with project specific settings (menu in the Project Explorer) and 32 local files outside of the workspace
  (menu in the Remote Systems view), with the same status and problems. LPEX shows a workspace file, that the tool
  formatted while it was open without unsaved changes, formatted at once; for a file outside of the workspace, opened
  with **File > Open File...**, RDi asks, when the editor is activated, whether to replace its content.
* RDi 9.6, 2026-11-17: the LPEX editor shows the markers of a file in its ruler and goes to them only, if they are created
  or changed, while it is open. A double-click on the marker of the local copy of a member in the Problems view opens the
  member for editing; saving uploads it.
* 2026-11-17: the SQL formatter of IBM i Access Client Solutions (`com.ibm.ibmi.sql.formatter.impl`) is in the bundle
  `com.ibm.ibmi.sql.parser.lpg` 1.0.3 in RDi 9.6.0.12, in `com.ibm.ibmi.sql.parser` 9.8.3 and `com.ibm.ibmi.sql.parser.lpg`
  1.0.3 in RDi 9.8 and in `com.ibm.ibmi.sql.parser` 9.9.0 in RDi 9.9. The classes and methods, that `AcsSqlFormatter`
  uses, are the same in all versions (`javap`).
* 2026-12-22: the keys of the pages **Formatter** and **Free-form SQL Formatting**, the missing default value of `column80`
  and `LpexSQLFormatter.toggleSqlFormatterPreference()` are the same in RDi 9.6.0.12, 9.8 and 9.9 (`javap` of `edit.jar`).
* IBM i 7.5, 2026-10-28: a continued line, that starts with `/count;`, compiles as a division (severity 00). Within a
  declaration, only `/IF`, `/ELSEIF`, `/ELSE` and `/ENDIF` are taken as directives. Within a calculation, `/if` is a
  division, too (TGTRLS `*CURRENT` and `V7R3M0`, 2026-12-25).
* IBM i 7.5, 2026-10-28: `if(found) and x;` is rejected with RNF5048 (operation extender not valid). A parenthesis directly
  after the operation code is an operation extender.
* IBM i 7.5, 2026-12-25: `if(x=y);`, `if(%len(c)=1);` and `if(e) x=y;` are rejected, too (RNF5048, RNF5374, RNF5049), the
  same with `ELSEIF`, `WHEN`, `DOW` and `DOU`. Only `(M)` or `(R)` without blanks is a valid extender, `if(m)a;` and
  `if(m)(x=y);` compile. Without an extender, `if%len(c)=1;`, `if'a'=c;`, `if*in01;`, `if+1=n;`, `if.5=n;` and `if,5=n;`
  compile, but `if-1=n;` is taken as an assignment (RNF5347), as is `dow-=2;`.
* IBM i 7.5, 2026-12-27 (TGTRLS `V7R3M0`): `if((a) and (b));` is rejected, too (RNF5048), the same with `ELSEIF`, `WHEN`,
  `DOW` and `DOU`, as is an assignment to an array with the name of the operation code, e.g. `when(1) = 2;`. It needs an
  `EVAL`. A parenthesis on the line below the operation code compiles. The warning about the missing blank relies on this.
* RDi 9.8: `LpexView.elementText()` returns `null` behind the last element.
* LPEX 4.6.12, 4.23.5 and 4.31.5 (RDi 9.6, 9.8 and 9.9), 2026-11-20: show elements, e.g. the messages of the syntax check
  of RDi, are elements, but no lines of the document. `queryInt("lines")` does not count them, `elementOfLine()` returns
  the element of a line and `lineOfElement()` of a show element the line in front of it. The editor input and output and
  `BlockFinder` therefore work with lines (`LpexViewUtils.getLineText()`), the selection is converted to lines.
* LPEX of RDi 9.6, 9.8 and 9.9, 2026-12-23: there is one block selection for all views. `block.anythingSelected`,
  `block.topElement` etc. return the selection of another editor, too, only `block.inView` tells, whether it is in the view.
