# Start practicing Java and SQL

If your group already has a hosted Practice Lab link, open it and choose **Continue with GitHub**. Both tracks are available after sign-in. The steps below are for running your own copy. To create a shared site, follow the [hosting guide](deploy/README.md).

You need a browser, a copy of this project, and the Java Development Kit (JDK) 17 or newer. The download includes the SQL engine, questions, and tests. Each friend can use the same steps on their own computer. You can skip accounts, passwords, and `.env` files.

### 1. Download the practice lab

On the [MockPrac GitHub page](https://github.com/HaarisHuda/MockPrac), click **Code → Download ZIP**. Extract the ZIP, then open the folder containing `start.bat` and `start.sh`. If you already cloned the project, use that folder.

### 2. Start the app

If you already have JDK 17 or newer, go straight to the launcher. Otherwise, install [Temurin JDK 17](https://adoptium.net/temurin/releases/?version=17) for your operating system. On Windows, enable **Add to PATH** if the installer offers it.

- **Windows** — Double-click **`start.bat`** in the extracted folder.
- **macOS or Linux** — Open a terminal in the extracted folder and run `sh start.sh`.

When the window says **OOP Practice Lab is ready**, open [the practice lab](http://localhost:8765) in your browser. Keep the launcher window open while you practice.

### 3. Try one question

- **Java** — Open **Workspace Rental**, choose a Java file with a TODO, and edit it. **Run Samples** gives quick feedback. **Submit solution** runs the full structural and functional tests through `Tester.java`.
- **SQL** — Choose **SQL practice → Training academy → Practice individual questions**, then open **Matching registrations**. Expand a sample to see its input tables and expected output. Type a query and select **Run Samples**. When you're ready, **Submit solution** runs the hidden tests too. Choose **Start two-hour set** when you want to attempt a whole paper.

Drafts save automatically. To resume, start the app again and use the same browser, address, and profile. Press **Ctrl+C** in the launcher window when you're finished.

**If the app won't open**

- **“JDK required” or “javac not found”** — Install the JDK from step 2, close the launcher window, and start it again.
- **“Address already in use”** — The lab might already be running. Try [opening it](http://localhost:8765) first.
- **A blank page after opening an HTML file** — Start the launcher and use the address it prints.

<details>
<summary>More help with installation, backups, using an IDE, and development</summary>

## Contents

1. [Requirements](#1-requirements)
2. [Install and verify Java](#2-install-and-verify-java)
3. [Prepare the project folder](#3-prepare-the-project-folder)
4. [Start on Windows](#4-start-on-windows)
5. [Start on macOS or Linux](#5-start-on-macos-or-linux)
6. [Verify your first run](#6-verify-your-first-run)
7. [Write and test a solution](#7-write-and-test-a-solution)
8. [Understand test results](#8-understand-test-results)
9. [Import, export, and use an IDE](#9-import-export-and-use-an-ide)
10. [Profiles, backups, and moving computers](#10-profiles-backups-and-moving-computers)
11. [Share with friends](#11-share-with-friends)
12. [Troubleshooting](#12-troubleshooting)
13. [Developer setup](#13-developer-setup)
14. [Local execution and limits](#14-local-execution-and-limits)
15. [SQL practice with HSQLDB](#15-sql-practice-with-hsqldb)

## 1. Requirements

| Requirement | Details |
|---|---|
| Java | A **Java Development Kit (JDK) 17 or newer**. Both `java` and `javac` must be available. |
| Browser | A current desktop browser with JavaScript enabled. A desktop screen is easiest for coding; smaller screens use stacked panels. |
| Project folder | Extracted onto a local drive in a folder you can write to. |
| Network | Internet is needed to obtain Java and the project initially. Practice works offline after setup. |
| Permissions | Ordinary local file access and a loopback connection to the app. Running the app does not require administrator privileges. |

No Node.js, npm, Python, Maven, Gradle, Docker, database installation, account, or API key is required for normal practice. Python is only needed for the optional development tasks later in this guide.

**Validated environment:** Windows with Java 17. The project supports JDK 17+ APIs and includes a macOS/Linux launcher, but those other operating systems were not tested in this workspace. JDK 21 is also a suitable target; Java 17 is the version used for the completed verification.

## 2. Install and verify Java

### Check whether Java is already installed

Open a new PowerShell window on Windows, or Terminal on macOS/Linux:

```text
java -version
javac -version
```

Both commands should report major version **17 or higher**, preferably from the same JDK installation. Version strings can contain additional patch/build numbers; they do not need to match the example exactly.

```text
openjdk version "17.0..."
javac 17.0...
```

If both commands work and point to the intended JDK, skip installation. A JRE without the compiler is insufficient: the platform compiles the server and your submitted code.

### Install a JDK if needed

One option is Eclipse Temurin. Follow the [official Adoptium installation guide](https://adoptium.net/installation), choose a JDK version of at least 17, and select the package matching your operating system and CPU architecture.

For Windows, the [official Windows installer instructions](https://adoptium.net/installation/windows) describe the MSI installer. Keep the option that adds Java to `PATH` enabled. Setting `JAVA_HOME` is optional for this app; its launchers resolve `java` and `javac` from `PATH`.

After installing, close and reopen your terminal, then run the two version commands again. An already-open terminal may still have the old environment variables.

### Resolve multiple Java installations

On Windows PowerShell:

```powershell
Get-Command java, javac | Select-Object Name, Source
where.exe java
where.exe javac
```

On macOS/Linux:

```sh
command -v java
command -v javac
java -version
javac -version
```

If an older Java appears first, update `PATH` so the intended JDK's `bin` directory comes first. On Windows, use **Edit environment variables for your account → Path**. Point to the actual installed `bin` folder, not its parent JDK folder.

The server uses the running Java installation's own `bin/java` and `bin/javac` for judging, so launching it with a complete JDK matters even if another compiler is on `PATH`.

## 3. Prepare the project folder

If you received `OOP-Practice-Lab.zip`, extract the **entire archive**. Do not run `start.bat` from inside the ZIP viewer.

Choose an ordinary writable folder, for example `D:\MockPrac` or a folder under your Documents directory. Avoid installing the app under a protected system folder such as `Program Files`.

Open the extracted folder containing `start.bat`. The release layout is:

```text
OOP-Practice-Lab/
├── start.bat
├── start.sh
├── README.md
├── setup.md
├── src/
│   └── PracticeServer.java
├── web/
│   ├── index.html
│   ├── app.js
│   └── style.css
└── problems/
    ├── index.json
    └── ... eight problem folders ...
```

Keep these files and directories together. The following directories appear during use:

| Directory | Purpose |
|---|---|
| `build/` | Compiled server classes, regenerated by the launcher. |
| `data/` | Profiles, drafts, submission history, and solved status. Back this up. |
| `tmp/jobs/` | Temporary source and compiled files while judging a submission. |

The full development workspace also contains `scripts/`, `solutions/`, and `dist/`. They are not required to run the clean release copy.

## 4. Start on Windows

### Option A: double-click the launcher

1. Double-click `start.bat` in the extracted folder.
2. Wait while it compiles the local server.
3. Look for this ready message:

```text
OOP Practice Lab is ready: http://localhost:8765
Java ... | 8 problems | Ctrl+C to stop
```

4. Open [http://localhost:8765](http://localhost:8765) in your browser. The launcher prints the address; it does not automatically open a browser.
5. Keep the terminal window open while you practice.

Do not open `web/index.html` directly: the editor needs the local Java server to load problems, save work, and run tests.

### Option B: start from PowerShell

For the current workspace:

```powershell
Set-Location -LiteralPath 'D:\MockPrac'
.\start.bat
```

If your project is elsewhere, replace the folder path with your extracted project folder. In PowerShell, the `.\` prefix tells it to run the file in the current directory.

In Command Prompt, the equivalent is:

```bat
cd /d "D:\MockPrac"
start.bat
```

### Use a different port

If another application is using port 8765:

```powershell
.\start.bat 8766
```

Open [http://localhost:8766](http://localhost:8766) instead. Choose an unused port between 1024 and 65535. Always use the address printed by the ready message.

Java progress stays in the project folder when you change ports. SQL progress is saved per browser address. Use the original port to see earlier SQL drafts and scores.

### Stop and restart

Wait for **All changes saved** in the editor, then press **Ctrl+C** in the server terminal. If Command Prompt asks whether to terminate the batch job, confirm it. Closing the browser alone does not stop the Java server.

Run `start.bat` again to restart. Drafts and submission history remain in `data/`.

## 5. Start on macOS or Linux

Install a JDK 17 or newer and verify both Java commands as described above. Extract the project and open Terminal in its folder:

```sh
cd "/path/to/OOP-Practice-Lab"
sh start.sh
```

Replace the example path with your actual folder. Using `sh start.sh` does not require changing the executable permission on the script.

Open [http://localhost:8765](http://localhost:8765) after the ready message. To use another port:

```sh
sh start.sh 8766
```

Keep Terminal open. Stop the server with Ctrl+C after your draft has saved. The supplied shell launcher follows the same compile-and-run steps as Windows; Windows is the environment verified for this project.

## 6. Verify your first run

Check the following before beginning a full solution:

1. The library displays **eight problems** and the **My practice** profile.
2. Open **Workspace Rental**.
3. Confirm the editor shows four file tabs:

```text
WorkspaceRental.java
OfficeForRent.java
ShopForRent.java
Tester.java
```

4. Confirm the statement and class diagram load. Use **Open full class diagram** for a larger view.
5. Click **Run Samples** with the untouched starter code.
6. Results should appear. Functional errors are expected at this stage: TODO methods deliberately throw `UnsupportedOperationException` until implemented. A sample run returning test results demonstrates that compilation and judging are connected; it does not mean the starter solves the problem.

For a minimal implementation check, replace only the TODO body of `OfficeForRent.validateSeats()` with:

```java
return seats > 0 && seats < 51;
```

Run Samples again. The two sample `validateSeats` checks should pass, while unfinished calculation methods still fail. Use **Reset** if you want to return to the original starter afterward.

## 7. Write and test a solution

1. Read the scenario, diagram, assumptions, initial tables, and rules for each method.
2. Identify which classes are supplied and which methods are marked TODO.
3. Edit the corresponding class file. Keep its name, signature, visibility, and superclass as specified.
4. Use **Run Samples** for a small selection of examples and boundaries.
5. Use **Submit solution** for the complete structural and functional suites.
6. Review expected results for unsuccessful checks, revise your code, and resubmit.

Every class has a separate file. `Tester.java` is the supplied entry point: the judge compiles it alongside your classes and runs `Tester`. You do not need to write another `main` method.

Fully supplied classes and `Tester.java` are read-only in the editor. The server restores its original supplied files for every judged submission. Do not add packages, rename classes, or add extra fields/methods where the statement prohibits them.

| Control | Behavior |
|---|---|
| Run Samples | Executes selected sample checks; does not mark the problem solved. |
| Submit solution | Runs the full suite. All checks must pass to mark the problem solved. |
| Reset | Replaces editable files with starter code after confirmation. History remains available. |
| History | Shows the latest 30 runs for the selected problem/profile. View results or restore submitted code. |
| Ctrl+S / Cmd+S | Saves the current draft immediately. |
| Ctrl+Enter / Cmd+Enter | Runs sample checks. |
| Tab in the editor | Inserts four spaces. |

Drafts also autosave after editing. Wait for **All changes saved** before closing the page. Results belong to the version submitted for that run; edits made afterward do not change those historical results.

## 8. Understand test results

Structural tests inspect class relationships, fields, method signatures, access modifiers, static members, constructors, and extra members. Some explicit superclass calls are checked in the source.

Functional tests call the required methods and verify return values and state changes, including object references, shared arrays, stock, discounts, and counters. Independent cases start with fresh static state; multi-step cases preserve state within that scenario.

| Status | Meaning and next step |
|---|---|
| Passed | The check met its expected conditions. |
| Failed | A result or structure did not match. Read the expected value or declaration. |
| Blocked | A dependency is missing, or an earlier execution limit prevented this check. Fix the first relevant issue and rerun. |
| Runtime error | The method threw an exception or execution could not finish normally. Inspect indexing, null handling, and remaining TODOs. |
| Time limit | A check or the submission ran too long. Look for infinite loops or recursion. |
| Output limit | Captured process output exceeded its limit. Remove unnecessary printing. |
| Compilation error | Fix the displayed Java file/line diagnostics before tests can run. |

Unsuccessful checks show the **expected** return value, object state, or structural declaration. Judged results do not show actual values, program console output, raw exception messages, or stack traces. Compilation diagnostics remain available.

For example:

```text
identifyShopCharge: A
Expected: 45000
Failed
```

Use the Structural, Functional, and Needs attention filters to focus on relevant checks. Numeric assertions allow an absolute difference of 0.001; follow the exact types and comparison rules in the statement.

## 9. Import, export, and use an IDE

### Download a problem's Java files

Click **Download files** to obtain a ZIP containing all required class files, the supplied `Tester.java`, and `RUN.txt`. This ZIP exports the current code for one problem, not the entire platform or your profile history.

Extract it into its own folder. Keep different problems in different folders so their `Tester.java` files do not conflict.

### Work in an IDE

Use a plain Java project with JDK 17 or newer. Keep the classes in the default package and preserve file names. External libraries are not needed. Configure `Tester` as the main class and use `all` or `samples` as its argument.

The tester's superclass-call checks read source files from the working directory. Set the run configuration's working directory to the folder containing the exported `.java` files. The compiled classes still need to be on the run configuration's classpath.

### Compile and run in a terminal

Open a terminal in the exported folder:

```text
javac -encoding UTF-8 *.java
java Tester samples
java Tester all
```

You can run either sample or full tests; both commands are shown for reference. Keep the source files alongside the compiled files when using these commands. Tester prints statuses and expected values for unsuccessful checks and suppresses ordinary solution stdout/stderr.

### Upload your changes

In the browser, open the matching problem and choose **Upload .java**. Select only the editable solution class files, with the exact required names.

For Workspace Rental, upload `OfficeForRent.java` and/or `ShopForRent.java`. Do not include the supplied `WorkspaceRental.java`, `Tester.java`, `.class` files, or the ZIP itself. After import, verify the editor content, wait for the save indicator, and submit again.

## 10. Profiles, backups, and moving computers

### Local profiles

Use the profile selector in the top bar. The **+** button creates another local profile with separate drafts, history, and solved status. Profiles have no passwords and are not access-control boundaries.

Saved work lives on disk, not solely in the browser. Switching browsers may reset which profile is selected, but the profiles remain available from the same running project copy.

### Back up your work

1. Wait for **All changes saved** and finish any active submission.
2. Stop the server.
3. Copy the entire `data/` directory to a separate backup location.
4. Retain `profiles.json` and every profile subdirectory together.

Copying only Java downloads does not preserve profile names, solved status, or submission history. Backing up the whole project folder also works, but `data/` is the essential progress directory.

### Restore or move to another computer

1. Install Java and extract a clean platform copy on the destination.
2. Keep the destination server stopped.
3. Back up any existing destination `data/` folder before replacing it.
4. Copy your backed-up `data/` folder into the destination project root.
5. Start the destination app and select your existing profile.

Do not merge individual profile JSON files by hand. Restoring a full backup replaces the destination's saved state, so retain both copies if each contains useful work.

### Install an updated release

Stop the app, back up the existing folder, extract the updated release into a new folder, and copy your existing `data/` into it. Then start the new copy and verify your profiles and drafts. Keep the old copy until this check succeeds. If a future release changes problem IDs or class contracts, follow its migration notes before restoring old drafts.

## 11. Share with friends

Share the clean **`OOP-Practice-Lab.zip`** from `dist/` in the development workspace. The archive includes this guide and the files needed to run the platform. It excludes saved progress and reference solutions.

Each friend should:

1. Install a JDK 17 or newer.
2. Extract the ZIP into their own writable folder.
3. Run their local launcher.
4. Open the localhost address printed on their computer.

Their code, profiles, and results remain independent. A localhost URL refers to the computer where it is opened; sending your localhost link does not share your running server.

If running two copies on one computer, give them different ports and keep their folders separate. Do not run two servers against the same `data/` directory, even with different ports.

## 12. Troubleshooting

| Symptom | What to check |
|---|---|
| `java` or `javac` is not recognized | Install a complete JDK, enable its `PATH` entry, reopen the terminal, and rerun both version commands. |
| Java works but the app cannot find the compiler | `java` may point to a JRE or a different installation. Check the resolved executable paths and use a complete JDK. |
| `UnsupportedClassVersionError` or missing language/API features | `java` and `javac` may be different versions, or one is older than 17. Correct `PATH` and relaunch; the launcher recompiles the server. |
| Double-clicking the batch file fails or closes a window | Open PowerShell in the project folder and run `.\start.bat` so you can read the message. |
| `start.bat` is not recognized in PowerShell | Use `.\start.bat`, including the current-directory prefix, from the extracted project folder. |
| `Address already in use` / `BindException` | Another server may already be running. Use its browser address, stop that server in its terminal, or start this copy on a different port. |
| Browser cannot connect | Wait for the ready message, keep the terminal open, and use the printed `http://localhost:PORT` address. Try `http://127.0.0.1:PORT` if localhost resolution is the problem. |
| The app rejects the address | Use `localhost` or `127.0.0.1` with the correct port. LAN IP addresses, custom hostnames, and `https://` are not configured. |
| Blank or incomplete UI when opening HTML | Start the Java server and use its HTTP address. Do not open `web/index.html` as a local file. |
| Missing `problems/index.json`, web files, or source | Extract the full ZIP and preserve the directory structure. Launch from the folder containing `start.bat`/`start.sh`. |
| Access denied when creating `build/`, `data/`, or jobs | Move the extracted project to a folder owned by your user and check that the files are writable. |
| Reload requested before saving or running | The server may have restarted, invalidating the page's session token. Copy any unsaved code somewhere safe, then reload and retry. |
| Another submission is running | Wait for the current submission to complete, then retry. There is one judge slot per server. |
| Starter code produces runtime errors | This is expected until TODO methods are implemented. Test counts should still appear. |
| Upload rejects a file | Select only editable `.java` files belonging to the current problem. Preserve exact file names and omit Tester/supplied classes. |
| Draft did not save | Keep a local copy of the text. Check the save indicator, terminal, disk space, and write permissions; retry Ctrl+S after resolving the issue. |
| Progress looks missing | Check the selected profile and which extracted project folder you launched. Independent folders have independent `data/` directories. |
| Tests pass in your own `main`, but fail here | Tester invokes methods directly and inspects structure/state. Follow the specified signatures, initial values, boundaries, and side effects. |
| Standalone tester cannot inspect source | Run it from the folder containing the `.java` files, or correct the IDE working directory. Compiled files alone are insufficient for source checks. |
| UI changes do not appear during development | Reload the browser. Restart the server for changed Java code or regenerated problem packs. |

If a failure is not covered here, collect the Java versions, operating system, launcher message, selected problem, and test status. Compilation diagnostics are useful; raw actual outputs are intentionally unavailable from the judge.

## 13. Developer setup

This section requires the **full development workspace**. The clean release ZIP intentionally omits the content-generation scripts and reference solutions.

Normal startup still only requires Java. To regenerate content or run the supplied verification scripts, use Python 3.10 or newer. The scripts use Python's standard library; no `pip install` step is needed.

### Regenerate problem packs

From the project root:

```text
python scripts/build_content.py
python scripts/verify_content.py
```

`build_content.py` and `render_content.py` generate statements, diagrams, starters, reference solutions, and testers from the authored definitions and `tester.template`. Regeneration overwrites generated problem and solution files, so put content changes in the authoring scripts/template rather than only in generated files.

`verify_content.py` compiles all reference solutions and runs their testers. The current collection contains **531 checks: 281 structural and 250 functional**, covering **37 required implementation methods**.

### Verify the running platform

Start the development copy normally, then use a second terminal in that same project folder:

```text
python scripts/verify_platform.py
```

For a non-default port or the shorter smoke suite:

```text
python scripts/verify_platform.py 8766
python scripts/verify_platform.py 8765 --smoke
```

These scripts create temporary QA profiles, submit reference and intentionally broken solutions, check expected-only responses and failure handling, then remove their own profiles. Run them against the server launched from the **same workspace** as the script: cleanup uses that workspace's `data/` folder. Avoid practicing in that server during the verification run.

### Build the shareable ZIP

```text
python scripts/package.py
```

This rebuilds `dist/OOP-Practice-Lab.zip`, including `README.md`, `setup.md`, launchers, server source, web files, and generated problem packs. It excludes progress, temporary files, developer scripts, and reference solutions.

### Manual server startup

The launchers already perform these steps. For debugging, create `build/` if needed and run from the project root:

```text
javac -encoding UTF-8 -sourcepath src -d build src/PracticeServer.java
java -cp build PracticeServer
```

Append a port to the second command if needed, for example `java -cp build PracticeServer 8766`. Restart after server-source changes. Problem metadata is loaded at startup; web assets are read on request.

## 14. Local execution and limits

The platform binds to `127.0.0.1` and is designed for independent local practice. It is not configured as a shared LAN or public service.

Submitted Java runs in child processes with the permissions of the user running the server. Process separation and limits handle common practice mistakes; they are **not a security sandbox** for untrusted code.

| Limit | Current setting |
|---|---|
| Concurrent submissions | One per server |
| Compilation timeout | 20 seconds |
| Compiler Java heap | 192 MB |
| Overall execution timeout | 25 seconds |
| Individual check timeout | 1.5 seconds |
| Submission Java heap / metaspace | 128 MB each |
| Captured process output | Execution is stopped when the monitored log exceeds 1 MiB |
| Editable source size | 100,000 characters per file through the API; browser upload also limits files to 100,000 bytes |
| Request body size | 600,000 bytes |
| Saved submission history | Latest 30 runs per problem/profile |
| Local profiles | Up to 50 |

No hosted compiler or external API is used. After initial installation, all normal problem loading, editing, saving, compilation, testing, and export happen on your computer.

## 15. SQL practice with HSQLDB

Start the app as usual and select **SQL practice** in the top bar, or open [the SQL library](http://localhost:8765/sql/). All ten generated papers, four supplied papers, the four topic playlists, and the HSQLDB 2.7.4 driver ship with the project. The launcher starts the SQL judge alongside Java practice. Friends can use their own copy without sharing a database, credentials or a `.env` file.

1. Pick **Start two-hour set** for a 120-minute practice attempt worth the marks shown on the card. The timer starts immediately and continues while the page is closed. Pick a question title instead for untimed practice with separate drafts.
2. Open **Table schema** for the column types and keys. In **Problem statement**, expand each sample to inspect its input tables and expected output.
3. Enter one HSQLDB `SELECT` or `WITH` query. Type `sel` to see the `SELECT` suggestion. Press **Enter** or click the suggestion to accept it, or press **Esc** to dismiss it. With no suggestion visible, **Enter** starts a new line. **Tab** inserts four spaces. Click **🪄 Format SQL** above the editor to lay out your query. Date columns use the SQL `DATE` type. Use `DATEDIFF('day', start_date, end_date)` for elapsed days and `YEAR(date_column)` for the calendar year.
4. Select **Run Samples** (Ctrl/⌘ + Enter in the editor). Each sample has a **Compare outputs** section with your query's actual table and the expected table. Failed sample comparisons open automatically. **Submit solution** also runs the question's hidden cases. Each hidden case shows only **Passed** or **Failed**. The judge compares column names, values and duplicate counts, plus row order when specified. A full submission earns the question's marks when every check passes. Sample runs leave the submitted score intact.
5. Select **Focus mode** in the query editor to work fullscreen. Type in the editor on the right and use **Run Samples** or **Submit solution** below it. The left pane shows sample comparisons and the full submission score. Expand the score to see each test's verdict. Use the dropdown to switch sample cases, or expand **Problem statement**, **Table schema** or **Input tables** for reference. Press **Esc** or select **Exit focus mode** to return to the regular workspace. The timer continues during a timed set.
6. Use **Previous** and **Next** at the top of the query editor to move through a paper, including in focus mode. SQL drafts save as you type. Editing an answer clears its previous score. Submit it again to earn marks. **Finish set** or timer expiry locks the score and leaves the queries available for review. **Start a new attempt** replaces that paper's timed attempt after confirmation.

The server runs each query against a fresh in-memory HyperSQL database with a read-only practice account. Only sample output tables and test verdicts return to the browser. Saved drafts and past scores are retained. Rerun a draft to grade it on HSQLDB.

### Supplied sample papers

The **Supplied sample papers** section starts with the original **Har-Ghar Portal** housing paper. The scan cuts off the Project table, so Sample 1 uses placeholder details for P006. The other papers are Gift-on-Click (sets 1, 4 and 5), the four-question gift-order mock (set 2), and Finch Street Pizza Corner (set 3). Sample 1 uses the rows from the corresponding paper. Sample 2 and the hidden cases use additional practice data. Gift-on-Click and Finch Street Pizza Corner ask for a correlated subquery in the final question. The HSQLDB judge checks the resulting columns and rows, so an equivalent query can also pass.

### Practice joins or subqueries

Under **Topic playlists**, choose **Self joins**, **Outer joins**, **Independent subqueries**, or **Dependent (correlated) subqueries**. Each has 20 questions. Expand **Practice individual questions** to choose one, or select **Start shuffled playlist** for an untimed run through all 20. **Previous** and **Next** follow the shuffled order. **Resume playlist** returns to your position. **Reshuffle** gives you a fresh order and keeps your answers.

Every topic question has two samples. Join questions have 25 hidden tests and subquery questions have 27. In **Independent subqueries**, the inner query can run on its own. In **Dependent (correlated) subqueries**, the inner query references the current outer row. Each subquery playlist has a **Start two-hour set** button for a separate 50-mark attempt.

Sets 4–10 cover libraries, rail reservations, museums, studios, clinics, freight and observatories. In each paper, questions 1–2 use one table. Questions 3–4 use two tables for a lookup, comparison, or short summary. All four are worth two marks each. Questions 5–8 are worth three marks each. The judge supports `NVL(value, fallback)`, `USER()` (the practice user is `PRACTICE`), and numeric date formats for `TO_DATE` and `TO_CHAR`. For example, `TO_DATE('29/02/2024','DD/MM/YYYY')` returns the ISO date `2024-02-29`. Both helpers accept `YYYY-MM-DD`, `DD-MM-YYYY` and `DD/MM/YYYY`. For output, `TO_CHAR` also accepts `YYYY-MM`, `YYYY`, `MM` and `DD`.

SQL progress lives in browser storage for the current site address and selected practice profile. Use the same browser, address and port to resume. Clearing site data removes SQL progress. Backups of the Java `data/` folder cover Java progress only.

### Host the SQL judge

Use the [single-VM deployment](deploy/README.md) for a shared site. The Java server handles SQL submissions and account progress. Include the `lib/` and `sql-data/` folders. Rebuild the judge container and restart the service when migrating an existing installation.

### Verify the SQL content during development

The question-specific datasets live in `scripts/sql_edge_cases.py`. Run `python scripts/build_sql.py` after editing the questions or datasets, then `node scripts/verify_sql.cjs`. Verification submits the reference queries and deliberately incorrect alternatives for every question through the bundled judge. It also checks the sample output tables and verifies that hidden cases return only verdicts. Development verification uses the JDK, Python and Node.js.

</details>
