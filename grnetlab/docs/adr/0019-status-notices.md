# 0019. The user is told of a revoked or suspended document where upstream records it

- Status: accepted
- Date: 2026-12-26

## Context
- ARF v3.0.0, annex 2.02, VCR_19: a Wallet Instance SHOULD regularly check the revocation status of its PIDs and attestations, and
  "In case of any revocation, the Wallet Instance SHALL notify the User accordingly".
- Upstream checks (`RevocationWorkManager`: about every 15 minutes, once after the first unlock of a started app, after some
  renewals), records what changed (`RevokedDocumentDao`) and tells only its own open screens.
- Its check writes each document's record inside its pass, with a network call for each document, and sends its messages after it.
- Only that check calls the DAO's `store`. `delete` is called by it, when a document works again, and by
  `WalletCoreDocumentsController` once a document was deleted or replaced.
- Android 13 and later show an app's notifications only after the user allowed them. An app cannot tell "never asked" from "refused"
  or "switched off in the settings".

## Decision
- **Our binding of `RevokedDocumentDao` wraps upstream's and tells at the two writes** (`TellingRevokedDocumentDao`); the rule is
  plain Kotlin (`noticeStep`). It tells four things: revoked, suspended, a status the wallet does not know, works again.
- **First tell, then write.** If the app ends in between, the next check finds the same change and tells it again, without a sound
  while the same notice still shows. The other way round the notice would be lost. A notice that fails never stops the write.
- **One notice for each document**, named and with the profile's name. A new one replaces it; it goes when the document does. On a
  locked screen that hides private content it names neither.
- **The permission is asked only from our page in Settings, "Notifications"** (`GRNETLAB_NOTIFICATIONS`). Android's is the only
  switch. The row in Settings says what they are for and not whether they are on, since upstream's Settings reads its rows once.
- **A tap uses the launcher's own intent.** Upstream shows an open signing again only for that one (`showOpenSigning`).
- **"Reset wallet" removes the notices last, whatever its result**, and nothing is told while upstream's reset runs.

## Consequences
- No hook, no new library, and no list or setting of ours to clean when a profile changes or goes.
- One more upstream binding is replaced (`CompositionTest`). That test puts a stand-in over it, so `NoticesAdapterModuleTest` checks
  the real wiring, and `TellingRevokedDocumentDaoTest` runs upstream's own worker through it.
- New code of upstream's that calls `store` or `delete` would be told too: the two callers and the DAO are watched files.
- Limits: only the open profile is checked. An app that was not opened for about a week gets about one check a day, and after some
  months none, with its permission taken back (Android's app standby and hibernation). Changes found while notices are off are
  never told. When an update recreates upstream's database, old revocations are told once more.
- Whether the wallet itself, its keys or their hardware were revoked, which VCR_19 also names, is not checked: upstream does not.
- With the home screen open, upstream's own message shows beside the notice.
- To take it out: `:grnetlab-notices-core`, `:grnetlab-notices-adapter` and its line in `GrnetlabContribution`; `removeNotices` in
  `AllWalletsResetController`; in `:grnetlab-setup-feature` the package `ui/notifications`, `NotificationsInteractor`, the row in
  `VariantSettingsInteractor` and the texts `grnetlab_notifications*`; `RevokedDocumentDao` in `CompositionTest` and
  `upstream-paths.toml`; its lines in ARCHITECTURE and the README. On phones Android keeps the kind "Status of your documents" in the
  app's settings until the app is installed anew.

## Alternatives
- **A wrapper of upstream's worker that compares the table before and after.** It tells only after the whole pass: when the app ends
  before that, or restarts for another profile, the notice is lost for good. It also needs a lock against overlapping runs.
- **Upstream's messages to its screens.** Also sent after the pass; they do not say which status it is.
- **A worker of ours.** It would ask each issuer a second time and could disagree with upstream's.
- **"About to expire".** The ARF does not ask for it. The wallet renews by itself, most documents in their last 24 hours, so an early
  warning would often be false; and it needs a list of what was already told, for each profile.
- **Asking for the permission after the first document.** Everybody would see it, but it needs a hook in upstream's screens.
