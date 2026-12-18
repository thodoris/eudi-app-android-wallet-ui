# 0011. Greek for upstream's screens, from our flavour

- Status: accepted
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
   - The prefix check skips our flavour's translation folders: their names are upstream's, and
     the check above holds them to upstream's or ours.
   - `IdentityResourcesTest` reads the merged app: a text, a pointer and a plural's two forms
     of upstream's show in Greek, with exact values of ours.
   - `OurSourcesTest` shows each new check finding the mistake it is there for.

## Consequences
- A port that adds, renames or removes an upstream text fails `IdentitySourcesTest`, naming each
  one; translating it is a fix during the port (PORT-ROUTINE, "Fixes during a port").
- Still English in Greek: text written in upstream's Kotlin (for example a duration or an
  error's own message), document names and fields from issuers (they come with the document),
  and the profiles' names. Not seen by the tests: whether a translation fits its screen (length,
  wrapping); the phone check sees it.
- Not verified: a release build's lint. CI builds the debug variant, which runs no lint; lint's
  translation checks (`MissingTranslation`, `ExtraTranslation`) have not been run on this file.
- Supersedes ADR-0009's "upstream's screens stay English" only; the rest of ADR-0009 stands.

## Alternatives
- A `values-el` file in `resources-logic`: a new upstream file, watched at every port and
  merged by hand (G1, G8); the flavour reaches the same without touching upstream.
- A library module of ours with the translation: between two libraries the dependency order
  decides (ADR-0009, Alternatives); the flavour always wins.
- Translating only the screens seen most: every port would leave a mix of languages, and no
  check could tell a forgotten text from an intended one.
