# 0011. Greek for upstream's screens, from our flavour

- Status: accepted; updated 2026-12-26 (at the end)
- Date: 2026-12-18

## Context
Read at upstream's tag 44 (`267e08b`).
- Upstream's visible texts are in one file, `resources-logic/src/main/res/values/strings.xml`:
  535 strings (49 of them only point to another, `@string/...`) and 4 plurals, English only.
  Upstream's other modules have no texts of their own.
- ADR-0009 gave Greek to our screens and left upstream's English. The maintainer asked for the
  whole app in Greek (2026-12-18), in everyday Greek where the official term sounds stiff, and
  left the text written in upstream's Kotlin as it is.
- Android merges resources by name; our flavour's source set wins over every library
  (ADR-0009, Context). A `values-el` in our flavour therefore gives Greek to a text of
  `resources-logic` without changing upstream's file.
- ADR-0009's source checks did not allow this: a translation in our flavour had no English beside
  it, and its names did not start with `grnetlab_`.

## Decision
1. Upstream's texts and plurals are translated in our flavour,
   `app/src/grnetlab/res/values-el/grnetlab_upstream_texts.xml`, in upstream's order and
   regions. A text that only points to another is left out: it follows that text. Upstream's
   files do not change.
2. Terms and tone are in [greek.md](../greek.md): polite plural, everyday terms with the
   regulation's term kept for reference, the word chosen by its use on the screen.
3. The checks (`app/src/testGrnetlab`):
   - `IdentitySourcesTest` reads upstream's texts as the English of our flavour: every text that
     is not a pointer and every plural of upstream's has a Greek one, with the same placeholders
     (each plural item against English's item of the same quantity), and the Greek file has no
     other name. It first checks that it found upstream's texts and plurals, so a file upstream
     moves fails here instead of passing empty.
   - `IdentitySourcesTest` also compares upstream's texts with `app/src/testGrnetlab/upstream-english/`,
     a copy of upstream's `strings.xml` as it was when the Greek was made from it (without its
     `tools:ignore` attributes, which the guard's G3 would read as ours; the test reads texts only),
     and names every text upstream has reworded, added, removed or turned into a pointer (or
     back) since. Names and placeholders alone do not show a rewording.
   - The prefix check skips the texts and plurals in our flavour's translation folders: their
     names are upstream's, and the checks above hold them to upstream's or ours. Every other
     resource in those folders is still held to our prefix.
   - `IdentityResourcesTest` reads the merged app: a text, a pointer and a plural's two forms
     of upstream's show in Greek, with exact values of ours.
   - `OurSourcesTest` shows each new check finding the mistake it is there for.

## Consequences
- A port that adds, renames, removes or rewords an upstream text fails `IdentitySourcesTest`,
  naming each one; translating it and copying upstream's file into `upstream-english/` again
  is a fix during the port (PORT-ROUTINE, "Fixes during a port"). Upstream's `strings.xml` is not
  on the port's watch list (`upstream-paths.toml`, a check file): the test is what tells.
- A new language in any of our modules (for example `values-de`) now needs all of upstream's
  texts in that language too: our flavour's English includes upstream's, so the check names
  the flavour as not translated until it is.
- Still English in Greek: text written in upstream's Kotlin (for example a duration or an
  error's own message), document names and fields from issuers (they come with the document),
  and the profiles' names. Not seen by the tests: whether a translation fits its screen (length,
  wrapping); the phone check sees it.
- Not verified: a release build's lint. CI builds the debug variant, which runs no lint.
  Upstream's lint convention checks dependencies (`checkDependencies = true`,
  `AndroidLintConventionPlugin.kt`), so `ExtraTranslation` (fatal in `lintVital`) should find
  upstream's English in `resources-logic`; whether `MissingTranslation` reports the 49 pointer
  texts the Greek file leaves out is not known (not run, not read in lint's source).
- Supersedes ADR-0009's "upstream's screens stay English" only; the rest of ADR-0009 stands.

## Alternatives
- A `values-el` file in `resources-logic`: a new upstream file, watched at every port and
  merged by hand (G1, G8); the flavour reaches the same without touching upstream.
- A library module of ours with the translation: between two libraries the dependency order
  decides (ADR-0009, Alternatives); the flavour always wins.
- Translating only the screens seen most: every port would leave a mix of languages, and no
  check could tell a forgotten text from an intended one.

## Update 2026-12-26: a new upstream text fails a port, not the weekly rehearsal
Upstream changes texts in most releases (15 lines of its file at tag 45, 98 at 44, 146 at 43). The
weekly drift job failed for each one, and GitHub mailed the maintainer, although nothing was wrong: the
phone shows English for a text without Greek, and only a port can translate it.
- `IdentitySourcesTest` holds the Greek to the English it was made from (`upstream-english/`), not to
  upstream's current file, so a mistake of ours fails everywhere and a change of upstream's does not
  show up as one. That upstream's English is still that copy is the other test. Where both pass, the Greek
  matches upstream's file, as before.
- Only that second test knows the rehearsal: when `GRNETLAB_TEXTS_REPORT` names a file, it adds the
  changed texts there and passes (`NewUpstreamTexts`). The drift workflow alone sets it, to the
  run's summary. In a pull request and on a `port/` branch the test fails as before, so no release has
  a mix of languages.
- The weekly run can still fail on a text: `BuildDemosTest` and `IdentityResourcesTest` name a few of
  upstream's by their exact English: the buttons our demos tell the presenter to press, and samples
  that show which language wins.
- Not done: translating ahead of a port (the Greek of a text that the release does not have is refused,
  rightly), and a job that translates and merges by itself (a credential and a merge for minutes of
  the port's work).
