# GRNET Wallet Lab: a fork of the EUDI reference wallet (Android)

An **unofficial** fork of the European Commission's EUDI Wallet reference implementation
([eu-digital-identity-wallet/eudi-app-android-wallet-ui](https://github.com/eu-digital-identity-wallet/eudi-app-android-wallet-ui)),
kept as close to upstream as possible. It is used to test EUDI Wallet scenarios in the Large
Scale Pilots GRNET takes part in (WE BUILD, APTITUDE) and for experiments. It is not the
official app and is not published in any app store.

Upstream's own documentation is unchanged: [README.md](../README.md) and [wiki/](../wiki/).

## What works today
- Branch `grnetlab/2026.12.46` is upstream's release `2026.12.46` (tag
  `Wallet/Demo_Version=2026.12.46-Demo_Build=46`). Upstream's wallet behaves as in that release;
  marked hooks in upstream's wallet code let our flavour add its own Koin modules (H3),
  navigation graphs (H4), rows in Settings (H5) and items in the side menu (H6).
- Its own flavour `grnetlab` (app ID `gr.grnet.eudiwallet.lab`, name "GRNET Wallet Lab", its own
  icon and logos: a wallet holding a lab flask, drawn by `grnetlab/art/make_logo.py`) installs
  beside the official app and behaves like upstream's `demo` flavour: its default profile,
  "Upstream demo", passes every setting of upstream's configuration through. A second profile,
  "Upstream dev", uses upstream's dev servers instead (the issuers, the wallet provider and the
  signing service of upstream's `dev` flavour). Both apps handle the same links (`openid4vp://`,
  `openid-credential-offer://`, the issuer's return link), so with both installed Android asks
  which app opens one. Where it works differently: it logs Wallet Core's errors with their causes,
  where upstream's log keeps only the message (ADR-0005); and on a phone that declares StrongBox
  it checks whether StrongBox works, again after each OS update. Where it does not (and the TEE
  does), and until a first check has finished, the document and DPoP keys are made in the TEE
  instead of StrongBox; the first start waits for that check up to 5 s
  ([ADR-0006](../grnetlab/docs/adr/0006-key-protection.md)). Upstream's `demo` and `dev` flavours
  are unchanged.
- **The menus** (our flavour only; [ADR-0017](../grnetlab/docs/adr/0017-menus.md)). The side menu:
  Profile, "Explain what just happened", "What they know about me", Demos, then Settings and "About
  EUDI Wallet" (the Trust Mark and the changelog). Settings: Change PIN, biometrics, Notifications,
  Language, Advanced, "Reset wallet". Advanced: upstream's switches for registration certificates, for
  requests from apps and websites and for the batch counter, and Diagnostics.
- **Profile** (the menu) names the open profile and lists them all. Tap another one to switch: the
  app starts again with it (a few seconds later if a document is being renewed) and you unlock it as
  usual. Nothing is deleted: each profile keeps its own documents and history on the phone, and
  going back shows them again ([ADR-0012](../grnetlab/docs/adr/0012-a-wallet-for-each-profile.md)).
  "Check", beside the open profile, asks its issuers and its wallet provider whether they answer and
  fit the profile's settings; it keeps nothing ([ADR-0018](../grnetlab/docs/adr/0018-server-check.md)).
  A profile is empty the first time it is opened. The PIN and the settings are shared. "Reset
  wallet" deletes the documents of every profile. A closed profile's documents are not renewed or
  checked until it is opened. If the app is sent to the background during the switch, it closes and
  opens with the new profile the next time it is shown. If a switch fails, the screen says so and
  closing it closes the app.
- **Notifications** (Settings): the phone tells you when an issuer revokes or suspends one of your documents, and when you
  can use it again, with the document's name (a phone that hides private content on its locked screen hides it there). On
  Android 13 and later they are off until you tap "Turn on". Only the open profile's documents are checked, about every
  15 minutes while you use the wallet often; if it was not opened for about a week, Android allows at most about one check a
  day, perhaps without a network, and after some months none
  ([ADR-0019](../grnetlab/docs/adr/0019-status-notices.md)).
- **Language** (Settings; Android 13 and later): English, Greek or the phone's language. It
  is the setting Android itself shows for the app (Android Settings, Apps, the wallet, Language).
  The app starts again in the new language, as after a switch of profile (a few seconds later if a
  document is being renewed; from the background, the next time it is shown), and you unlock it.
  Nothing is deleted.
- **Diagnostics** (Settings, Advanced) has "Retrieve logs", which upstream keeps in Settings, and
  shows what the wallet uses: the active profile, the issuers, the wallet provider and where new
  keys are made (StrongBox or the TEE, and why). On a phone that declares StrongBox, "Check again"
  repeats the StrongBox check. A check that did not pass is also repeated by itself at later starts
  of the app, once after an hour and once more after a day. A new result applies to the issuers'
  DPoP keys from the next document issued and to the documents' keys from the next start of the app;
  the result and its reason go to the app's log (in builds that keep one). Logs exported from our
  flavour keep upstream's name, "EUDI Wallet DEMO-...".
- **"Explain what just happened"** (our flavour only; the menu) says in plain words
  what became of the newest request for your data: who asked and how sure the wallet is of that,
  what was sent, what was asked for and not sent, and what the organisation can do now. "Other
  requests" lists those in the history, also the ones you refused. It says only what the history
  proves ([ADR-0015](../grnetlab/docs/adr/0015-explain-a-request.md)).
- **"What they know about me"** (our flavour only; the menu) lists the organisations that received
  data from the open profile's wallet: which data, when last, why they asked, and whether they could
  recognise you again. Each sharing opens upstream's own details; the deletion request and the
  report there need the organisation's registration certificate, and so does why it asked: upstream
  reads it only with Settings, Advanced, "Check Registration Certificates", which is off by default.
  A name that comes from a registration the wallet did not verify is marked. It is computed from
  upstream's history, so an entry you delete there no longer counts, and nothing new is stored
  ([ADR-0013](../grnetlab/docs/adr/0013-what-each-organisation-received.md)).
- **Demos** (our flavour only; the menu) are ready scripts for
  showing the wallet: prove who you are, prove your age, say no, what they know about me. Each says
  what must be ready, and the wallet ticks the profile and the documents itself; then what to press
  and what the audience should notice, with buttons that add the document, open the test page and
  open our screens. They use the EU's test issuer and test verifier, with the profile "Upstream
  demo" and invented data. After each request the wallet is at its home screen, and the demo is
  opened again from the menu; nothing is stored ([ADR-0016](../grnetlab/docs/adr/0016-demos.md)).
- **Greek** (our flavour only; to choose it, see Language above). Greek covers our screens (the
  menus, "Explain what just happened", "What they know about me", the demos, "This app cannot open
  this wallet") and upstream's. Text written in upstream's code (not in its resources), an error's
  own message, the names and fields that issuers send with a document, and the profiles' names stay
  English. On Android 10 to 12, Greek shows only when the phone's language is Greek
  ([ADR-0009](../grnetlab/docs/adr/0009-our-identity.md),
  [ADR-0011](../grnetlab/docs/adr/0011-greek-for-upstreams-screens.md); terms:
  [greek.md](../grnetlab/docs/greek.md)).
- **The Trust Mark** on the first start and under "About EUDI Wallet" is upstream's demo content,
  unchanged. Its claim that the app is certified does not hold for this wallet, which is not
  certified.
- **"This app cannot open this wallet"** (our flavour only): the wallet was set up with a
  profile this build does not have, for example when an older build is installed over a newer
  one. The app stops at that screen and its background work does nothing, so no profile's
  documents are used with another profile's settings
  ([ADR-0007](../grnetlab/docs/adr/0007-unknown-profile-stops-the-wallet.md)). The ways out:
  install a build that has the profile, and the wallet stays as it was; or switch there to a
  profile of this build, which deletes nothing.
- The safeguards come first (2026-12): every change arrives by pull request with checks; see
  "How changes get in" below.
- **The profile "WE BUILD"** (our flavour only): the pilot's test issuers (its Interoperability Test
  Bed and Moldova's), GRNET's wallet provider, and the CAs on WE BUILD's trusted lists in place of
  upstream's. For test identities. What it trusts, its limits, and how to change a server, a rule or
  a certificate: [grnetlab/pilots/webuild/README.md](../grnetlab/pilots/webuild/README.md).
- Planned, not built yet: more profiles (APTITUDE, Lab).

## Branches
| Branch | What it is |
| --- | --- |
| `main` | Mirror of upstream `main`, unchanged |
| `grnetlab/<release>` | One upstream release tag plus our short series of commits; a new branch for each upstream release, made by rebasing the series onto it. Old branches stay. |
| `feat/<topic>` | Work in progress, merged into the current `grnetlab/<release>` by pull request (rebase) |
| `port/<release>` | A port in progress: our series moved onto a new upstream release by the port routine ([grnetlab/docs/PORT-ROUTINE.md](../grnetlab/docs/PORT-ROUTINE.md)), merged into the new `grnetlab/<release>` by the maintainer |

Our changes are always `git log --oneline <upstream tag>..grnetlab/<release>`. Everything of
ours lives in `grnetlab/`, `app/src/grnetlab/`, `app/src/testGrnetlab/` and a few small marked
changes in upstream files, listed in [grnetlab/upstream-paths.toml](../grnetlab/upstream-paths.toml).

## How changes get in
- Every change is a pull request into the current `grnetlab/<release>`; nobody pushes there
  directly (a GitHub ruleset refuses it). Required checks: build, unit tests, and the guard.
- Pushing a `feat/` branch opens its pull request. Once the branch requires its checks, a
  routine change merges itself when they pass; changes to the checks, a new upstream file or a
  new library fail the guard until the maintainer merges them with the ruleset's bypass
  (ADR-0003).
  If no pull request appears, the run of "grnetlab open PR" in the Actions tab says why.
- Commit and pull request rules: [grnetlab/docs/COMMITS.md](../grnetlab/docs/COMMITS.md).
- Run the guard on your branch before pushing (Python 3.11 or newer, no build needed):
  `python3 grnetlab/tools/guard.py`; `--help` explains each result. Its tests:
  `python3 -m unittest grnetlab/tools/test_guard.py`. detekt on our Kotlin (Java 17 or newer):
  `grnetlab/tools/detekt.sh`, see `--help`.
- Claude Code sessions here run hooks that apply the same rules while working (asking before
  an upstream file outside the hook list is edited, detekt after each Kotlin edit, a review
  before each push):
  `python3 .claude/hooks/grnetlab_hooks.py --help`. They are set up for the maintainer's
  sessions and refuse edits without his private notes; `--help` says how to turn them off.
- Architecture, rules and the checks that enforce them:
  [grnetlab/docs/ARCHITECTURE.md](../grnetlab/docs/ARCHITECTURE.md); decisions:
  [grnetlab/docs/adr/](../grnetlab/docs/adr/).

## Build it yourself
You need:
- JDK 17 or newer to start Gradle. Gradle itself and the unit tests run on JDK 21, which Gradle
  downloads if it is missing.
- The Android SDK with command-line tools; Gradle installs the platform it needs when the SDK
  licences are accepted (`sdkmanager --licenses`).
- About 10 GB of free RAM: the project asks Gradle for 8 GB (`gradle.properties`).

Get the code (one command at a time):
```bash
git clone https://github.com/thodoris/eudi-app-android-wallet-ui.git
```
```bash
cd eudi-app-android-wallet-ui
```
```bash
git switch grnetlab/2026.12.46
```

Build the debug APK of our flavour:
```bash
./gradlew :app:assembleGrnetlabDebug
```
Expected: `BUILD SUCCESSFUL` after several minutes; the APK is in
`app/build/outputs/apk/grnetlab/debug/`. Upstream's own app: `:app:assembleDemoDebug`.

Run the unit tests (upstream's, the app's in our flavour, and our checks):
```bash
./gradlew testDemoDebugUnitTest :app:testGrnetlabDebugUnitTest grnetlabCheck
```
```bash
./gradlew -p grnetlab/build-logic check
```
Expected: `BUILD SUCCESSFUL` for both. Reports: `*/build/reports/tests/*/index.html`.
`grnetlabCheck` runs the tests of each of our modules, with their coverage minimum; the second
command tests our build logic (`grnetlab/docs/adr/0004-module-build-rules.md`).

The same commands run on every push in GitHub Actions (`.github/workflows/grnetlab-ci.yml`),
once per commit (not again for the pull request), except on a `feat/` push that touches only
files the app build never reads (documentation, ADRs, the guard's tools and tests, the session
hooks; list in `grnetlab/tools/build_needed.py`): then the check passes without a build and
keeps no APK. A merge into `grnetlab/<version>`, and a push to a `port/` branch, always builds
and keeps its APK. CI's Gradle commands are in `grnetlab/ci/build-and-test.sh`.
There the build adds `--init-script grnetlab/ci/abi-arm64.init.gradle`, so its APK carries
native code for `arm64-v8a` phones only (about 270 MB smaller; an x86_64 emulator cannot run it).

Every Monday the drift job (`.github/workflows/grnetlab-drift.yml`) moves our series onto
upstream's `main` in a throwaway clone and builds and tests the result, so a coming conflict
or failure shows before a port ([grnetlab/docs/PORT-ROUTINE.md](../grnetlab/docs/PORT-ROUTINE.md),
"When"). In a fork GitHub runs it on schedule only once the maintainer has turned it on
(Actions tab, "grnetlab drift", "Enable workflow"); "Run workflow" works at any time.

Common errors:
- `Java heap space` or the build is killed: less than about 10 GB of RAM is free.
- `SDK location not found`: set `ANDROID_HOME` or write `sdk.dir=...` into `local.properties`.

## Licence
EUPL-1.2, as upstream ([LICENSE.txt](../LICENSE.txt), [NOTICE.txt](../NOTICE.txt)).
