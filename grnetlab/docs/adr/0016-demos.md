# 0016. A demo is data, and the wallet ticks only what it can check

- Status: accepted
- Date: 2026-12-24

## Context
- The wallet is shown to people who know little about wallets, months apart. The presenter must not have to remember the
  profile, the documents, the test server or its choices.
- Read in upstream's code (`EudiComponentActivity.handleDeepLink`, `AddDocumentViewModel`): a request from a website, and
  a document just added, bring the wallet to its home screen. A profile switch restarts the app (ADR-0012). So no screen
  of ours stays open through a demo.
- "Add document" takes a document type and then lists that type only (`IssuanceFlowType.ExtraDocument`).
- Proof of age. The EU's own attestation for it (`eu.europa.ec.av.1`) is offered by neither issuer of "Upstream demo"
  (their metadata, 2026-12-24), and the present PID has no "over 18". Both issuers offer a driving licence with
  `age_over_18`, and the EU's test verifier can ask for that alone.
- In the form of `issuer.eudiw.dev` (its public source, read 2026-12-24) that detail is optional, and it is not worked out
  from the date of birth. A wallet has no answer for a request that names a detail its document lacks (wallet-core 1.0.0,
  `DcqlRequestProcessor`), so a licence without it fails before the audience.
- The EU's test verifier (`verifier.eudiw.dev`) refuses a request without a registration certificate. Its page chooses
  the only one it has by itself, and that one covers the PID and the driving licence. A request for each was made on
  2026-12-24: both were signed under an authority on the list this profile trusts.

## Decision
- **A demo is data** (`Demo` in `:grnetlab-demos-core`): the profile, the documents, then the steps. A step has what to
  do, what the audience should notice, and at most one button: a page, or one of our screens. A new demo is one more
  `Demo` and one entry in the app's `BuildDemos.kt`; a pilot's stands in that pilot's module.
- **The profile and the documents are not steps** but what must be ready, so the wallet can check them.
- **The wallet ticks only what it can check, from its state at that moment.** A document counts when it has the
  details the demo asks for (their names, not their values) and a valid credential left, and is not revoked or
  suspended. In another profile the documents say "profile first", since that one's say nothing about them. A step has
  no tick.
- **Nothing is stored**, and there is no "reset": each profile keeps its own documents, and deleting them for a demo would
  be a trap. The demo's screen says how to come back to it.
- **A demo's texts stand with it, in both languages** (`LocalText`), not in Android's resources, where one demo would be
  spread over three places. The type refuses a text without one of them.
- **The wallet's labels that these demos name are checked** against the screens, in both languages (`BuildDemosTest`).
  The issuer's and the verifier's pages are not ours: only a try shows whether their labels still match.
- **Four demos on the EU's test servers**: prove who you are, prove your age (with the driving licence), say no, what they
  know about me.

## Consequences
- No hook, no upstream binding replaced, no library and no storage.
- After each request the presenter goes back to the demo through the menu. Keeping it open needs a hook in upstream's
  handling of links.
- With the driving licence, the website also learns that the person has one. The demo says so.

## Alternatives
- **A demo as code**, a screen each. Every new demo would need its own tests and texts in three files.
- **Ticks for the steps too**, from the history. The history cannot tell this demo's request from an earlier one.
- **The EU's proof of age attestation.** Its issuer (`issuer.ageverification.dev`) did not answer on 2026-12-24, and the
  profile does not know it. It would be another `Demo`, once an issuer of the profile offers it.
- **Starting a demo from a link or a QR code.** It needs a link type of its own, and care about who may use it.
