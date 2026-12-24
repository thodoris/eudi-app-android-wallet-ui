# 0013. What each organisation received, computed from upstream's history

- Status: accepted
- Date: 2026-12-23

## Context
- Upstream's history lists transactions one by one. It answers "what happened on 12 December", not
  "what does this shop know about me by now".
- Read at tag 44: `WalletCoreTransactionLogController.getTransactionLogs()` gives every entry. A
  presentation has the party, its purpose, the claims presented and whether the party's
  registration was verified. Values are never stored (ARF v3.0.0, Topic 19, DASH_03a).
- A presentation that failed may have shared data all the same (upstream's note on
  `canRequestDataDeletion`).
- wallet-core also records a registration certificate that failed its checks, so its name and
  identifier may be another party's (`hasUnverifiedRegistration`).
- Upstream's setting "Check Registration Certificates" is off by default
  (`RegistrationCheckEnabled`). Then nothing comes from a registration certificate: wallet-core
  records the name in the certificate the party signed its request with, only if it trusted that
  one, and otherwise "Unidentified Relying Party". Upstream's consent screen shows a party with a
  trusted certificate as verified (`RelyingPartyDomain.isFullyVerified`).
- ARF v3.0.0 (main document, 7.4.3.5.1) describes relying party linkability: a party can recognise
  a user by what stays the same in an attestation, not only by the attributes. The history does
  not say which copy of a document was presented.

## Decision
- **Computed, not stored:** `:grnetlab-known-data-core` groups the history by party each time the
  screen is read. We keep no copy, so an entry the user deletes is gone from here too, and each
  profile shows its own history (ADR-0012).
- **What counts** is the data presented, not the transaction's result.
- **Who it was** has three levels (`Identity`). `REGISTERED`: its registration was verified.
  `CERTIFICATE`, the usual one: the name is the trusted certificate's; the screen says so without
  a warning. That stays so with the setting on when a request has no registration, although
  upstream then shows no verified badge: the name is still the trusted certificate's.
  `UNVERIFIED`: the name comes from a registration that was not verified, or there is none; only
  this has a warning.
- **One party** is one registered identifier at the level `REGISTERED`. Otherwise the name
  decides, and levels are never joined. Without a name, all are one unknown party.
- **A document shown without any optional data** counts, as "The document itself": the party still
  received its type and its signature.
- **"Could it recognise you again?"** has two answers. "Yes": one sharing had data that is one
  person's alone (a personal or document number, an e-mail address, a phone number, a photo, a
  signature), or the family name with the date of birth. Received in two sharings, the wallet
  cannot tell whether the party could join these two, so that is a "possibly". "Possibly":
  anything else. Never "no", because of the linkability above.
- **Two screens** in `:grnetlab-known-data-feature`: the parties, and one party with its data, its
  purposes and its sharings. Each sharing opens upstream's own details, where the deletion request
  and the report to an authority already are. The party's screen is given the id of a sharing, not
  a name or an identifier.
- **Tools** (since [ADR-0017](0017-menus.md) in the side menu, as `MenuTools`): the setup screen lists `SetupTools`, which the app's wiring fills (`BuildTools.kt`).
  A screen module depends on no other screen module, so the setup screen can name no tool; a
  derived or lab tool joins with one entry there.

## Consequences
- No hook, no upstream binding replaced and no storage of ours.
- The names of the data are a table of ours (`KnownDataNames`), in English and Greek, for the PID
  and the driving licence. Other data shows the document's own name for it. The document's
  metadata is not used: the document may be gone while the history stays.
- Two parties with the same name and no verified registration show as one. For doubtful names the
  screen says so.
- A user who turns the registration check on sees a party twice: as it was known before and after.
- The deletion request and the report need contacts from a registration certificate (upstream's
  rule), and so does "Why it asked". With the setting off, both buttons in upstream's details are
  disabled.
- Upstream deletes an entry it can no longer read whenever the history is read, here as in its own
  list.
- Upstream's route `DashboardScreens.TransactionDetails` and its argument `transactionId` are
  relied on; `KnownDataScreensTest` fails at a port that changes them, and
  `SharingHistoryImplTest` when wallet-core rewords its name for a party without one.

## Alternatives
- **A record of our own, per party.** A second copy of a sensitive history, which could disagree
  with upstream's and would have to be deleted with it.
- **Grouping by the identifier alone.** Anyone can send another party's certificate, and would
  then show up under its name.
- **A filter in upstream's history screen.** Upstream's file, so a hook, for a question its list
  is not made for.
- **A module of its own for `SetupTool`.** One user today; it moves when a second screen needs it.
