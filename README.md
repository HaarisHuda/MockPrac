# OOP Practice Lab



Choose **SQL practice** for ten generated papers and four distinct supplied papers including the original Har-Ghar Portal paper, covering 108 exam questions in total. Queries run on the bundled HyperSQL (HSQLDB 2.7.4) engine. Each generated paper has four related tables, four 2-mark questions and four 3-mark questions. Start a two-hour practice attempt or pick an individual question for untimed practice. Select **Execute** to compare your query's actual and expected output, or **Submit** to grade it against the sample and hidden tests. Both buttons report results in the **Tests** panel. Hidden tests show **Passed** or **Failed**. A question earns full marks when every check passes.

Under **Topic playlists**, practice 20 questions each on self joins, outer joins, independent subqueries, and dependent (correlated) subqueries. Open any question directly or start a shuffled playlist. Each subquery playlist also has its own two-hour set.

New here? [Start practicing in three steps](setup.md).

For a shared website, [host both tracks on one Oracle Cloud VM](deploy/README.md). Learners sign in with GitHub. Their Java drafts, submissions and SQL attempts are saved under their account.

## Start on Windows

1. Install a **JDK 17 or newer**. A JRE alone is insufficient. Both `java -version` and `javac -version` should work in a terminal.
2. Extract the entire project folder if you received a ZIP.
3. Double-click **start.bat**.
4. When the terminal says the app is ready, open **http://localhost:8765** in a browser.
5. Keep that terminal open while practicing. Press Ctrl+C in it to stop the server.

The launcher compiles the server locally. The JDK and the bundled HSQLDB JAR are sufficient for offline practice. Java 17 is the tested version.

For macOS/Linux, run `sh start.sh` from the project directory. The shell launcher is supplied; Windows is the platform validated in this workspace.

If port 8765 is occupied, run `start.bat 8766` or `sh start.sh 8766` and open the port printed by the app. Use `localhost` or `127.0.0.1`; the server only listens on this computer.

## Practice workflow

- Pick a problem and read its method-by-method rules, supplied data tables and worked examples.
- View the class diagram either beside the editor or in its own browser tab. Wide diagrams can be scrolled and zoomed in the browser.
- Each class has its own `.java` file. A three-class problem has **four Java files**, including `Tester.java`.
- Implement the marked TODO methods. Fully supplied classes and `Tester.java` are read-only.
- **Run Samples** executes a selected subset. **Submit solution** executes the full structural and functional suites. Only passing a full submission marks a problem solved.
- Failed tests display the expected return value or expected object state. Actual values, submitted-program console output, raw assertion messages, exception messages and stack traces are withheld.
- Compilation diagnostics show file names and line numbers. A compile failure prevents tests from running.
- Missing dependencies are **Blocked**. Runtime errors and execution limits have separate statuses.
- Drafts autosave. Use Ctrl+S / Cmd+S to save immediately; Ctrl+Enter / Cmd+Enter runs samples.
- File tabs, four-space Tab indentation, syntax highlighting, line numbers, and a resizable desktop workspace are included.
- History retains the latest **30 runs per problem and profile**, including the submitted code. View an old result or restore its source files.
- **Upload .java** accepts the editable solution files with their exact names. **Download files** exports all required classes, the original `Tester.java`, and terminal instructions as a ZIP.

Local profiles separate progress and drafts on a shared computer. They are not password-protected accounts. Give friends the clean release ZIP so each has an independent copy.

## Problem collection

| # | Problem | Concepts | Classes + tester | Required methods | Checks |
|---|---|---|---|---|---|
| 1 | Workspace Rental | Inheritance, overriding | 3 + 1 | 4 | 65 |
| 2 | Equipment Hire | Inheritance, aggregation, association | 4 + 1 | 4 | 68 |
| 3 | Online Bookstore | Inheritance, aggregation, shared state | 3 + 1 | 5 | 67 |
| 4 | Training Course Enrollment | Aggregation, association | 3 + 1 | 5 | 66 |
| 5 | Courier Booking | Inheritance, aggregation, overriding | 4 + 1 | 5 | 71 |
| 6 | Resort Reservation | Inheritance, aggregation, association | 4 + 1 | 4 | 65 |
| 7 | Sports Facility Booking | Aggregation, association, shared state | 3 + 1 | 5 | 61 |
| 8 | Appliance Service Booking | Inheritance, aggregation, association | 4 + 1 | 5 | 68 |

Total: **37 required methods and 531 checks** (281 structural, 250 functional).

Every statement includes the business scenario, class diagram, exact declarations, supplied/partial implementation table, initial array contents, constructor contracts, detailed method rules, boundary and comparison rules, assumptions, worked examples, and judge behavior. The exercises are original practice material, not an official Infosys product or a claim about the current exam syllabus.

## How the judge works

1. The server validates the submitted file names and restores its own supplied files and `Tester.java`.
2. It compiles all Java files together with `javac -proc:none` in a unique temporary directory.
3. A separate Java process runs **`Tester`**, which is the actual entry point. It does not run a student-written `main` method.
4. Structural tests use reflection to inspect class inheritance, field/method types, access modifiers, static members, constructor signatures and member counts. Required explicit superclass calls are also checked in the source AST.
5. Functional tests construct objects, call methods and inspect return values, reference identity, private state, arrays and counters. They also test complete workflows and multi-step scenarios.
6. Each independent test loads fresh solution classes so static state starts clean. A test containing multiple operations preserves state throughout those operations.
7. The child process reports **test IDs and statuses only**. The server adds names and expected values from trusted problem metadata. There is no actual-output field in the result API or saved judge result.
8. Temporary source, class files, verdicts and discarded runtime output are removed after execution.

Numeric assertions use an absolute tolerance of 0.001. Strings and array contents are exact; structural types are exact. Reflection cannot independently prove an abstract UML ownership concept; aggregation/association are exercised through the documented object references and collaboration behavior.

The tester is visible for learning and is included in exports. These are practice tests, not secret competition tests. A user with local filesystem access can inspect both tests and code.

### Execution limits

- One submission at a time; additional concurrent runs receive a busy message.
- Compilation: 20 seconds and a 192 MB Java heap limit.
- Run: 25 seconds overall, 128 MB heap, and 128 MB metaspace.
- Individual check: 1.5 seconds. The tester stops after a timed-out check; remaining cases are blocked.
- Excessive captured process output stops execution; regular student stdout/stderr is suppressed by Tester as well.
- Requests and source files have size limits.

The desktop launchers run Java with your operating-system permissions and bind the app to localhost. Hosted mode requires GitHub sign-in and runs each Java submission in a rootless Podman container.

## Running an exported problem without the UI

Open a terminal in the exported folder, then run:

```text
javac -encoding UTF-8 *.java
java Tester all
```

Or use `java Tester samples`. The supplied tester prints statuses and expected values for unsuccessful checks. Keep the source files in the current directory because superclass-call checks inspect them.

## Data and backups

`data/` is created on first launch. It contains profile names, drafts, submission snapshots and results. Back up that folder to retain your work. The release ZIP excludes all personal progress.

`tmp/jobs/` holds temporary execution directories while submissions run. `build/` contains compiled server files and is regenerated by the launcher.

## Developer notes

- `src/PracticeServer.java`: local HTTP server, JSON persistence, export and execution controller.
- `web/`: dependency-free interface and editor.
- `problems/`: generated metadata, SVG diagrams, Java starters and testers.
- `scripts/build_content.py` + `scripts/render_content.py`: deterministic content authoring and generation (Python only needed for development).
- `scripts/tester.template`: shared Java tester implementation.
- `solutions/`: reference implementations for development and verification; not served through the web app and not included in the clean runtime ZIP.
- `scripts/verify_content.py`: compile and execute all reference solutions.
- `scripts/verify_platform.py`: test the running server, privacy of feedback, profile isolation, exports, failure handling, and deliberately wrong versions of every required method. It creates and removes its own temporary QA profiles.

```text
python scripts/build_content.py
python scripts/verify_content.py
```

Restart the server after regenerating problem content; it loads the packs at startup. Web files are read on request; reload the browser after editing them.

To run end-to-end verification with the server already running:

```text
python scripts/verify_platform.py
```

Use `python scripts/verify_platform.py 8766` for a different port. Developer scripts and reference solutions live in the development workspace; the clean ZIP contains everything needed for ordinary practice without those spoilers.
