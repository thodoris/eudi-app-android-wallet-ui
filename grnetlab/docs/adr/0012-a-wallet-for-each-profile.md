# 0012. Each profile keeps its own wallet on the phone, and a switch deletes nothing

- Status: accepted
- Date: 2026-12-23

## Context
Until now a switch reset the wallet (ADR-0008): a wallet's documents belong to the profile that
made them (ADR-0007), and the app had room for one wallet. Moving between two profiles meant a
confirmation, the PIN, a new PIN and every document issued again, with a login at each issuer.
wallet-core cannot issue again without that login once a document is deleted: its refresh token
goes with it.

Three files hold what belongs to one profile, and all three can be placed from our modules
(wallet-core 1.0.0, upstream's tag 44):
- the documents with the records of their keys (`EudiWalletConfig.configureDocumentManager`);
- the issuance records, with the refresh tokens
  (`OpenId4VciManager.Config.issuanceMetadataStorage`);
- upstream's database: history, bookmarks, revoked documents, deferred issuances. Room and
  SQLCipher ask the context for its path, and `provideAppDatabase` takes the context.

## Decision
- **Each profile has its own three files.** The home profile keeps upstream's own files: the
  default one on a first start, or the one an earlier build had last switched to. Every other
  profile's have the same names with the prefix `grnetlab-<id>.` (`WalletFolder`). So an update
  moves no file, and "Upstream demo" as home runs on upstream's configuration untouched. The key
  that earlier builds wrote, `active_profile`, names the home profile; the new `open_profile`
  names the open one (`ProfileStore`). An earlier build installed again reads only the first, and
  so opens the right wallet.
- **A switch is one write and a restart** (`ProfileSwitcherImpl`): the tapped profile is saved as
  the open one and the app starts again, locked. No confirmation and no PIN before it: they
  protected a deletion, and nothing is deleted or shown now. One write leaves no half-done switch.
  When it fails, the screen says so and closing it ends the app, whose next start reads the disk.
  Before the restart, upstream's `WalletWorkScheduler.stop()` lets a running renewal end, for at
  most 5 s: cut off between the issuer's new token and its save, that document would need a login
  again. A switch that an earlier build did not finish opens its target at the first start.
- **One PIN, one app.** The PIN, biometrics, settings and the database key are shared. So is the log
  that debug builds keep: it has data of every profile's documents, Diagnostics says so beside it,
  and "Reset wallet" deletes it.
- **The attestation and DPoP keys stay in one store each, and must.** The alias of an attestation
  key depends only on the authorization server (`SecureAreaWalletKeyManager`), and all aliases
  share the app's one Android keystore. With a store for each profile, the second profile would
  find no record, make the key again and overwrite the first one's.
- **"Reset wallet" deletes every profile's wallet** (ARF v3.0.0 WIAM_13):
  `AllWalletsResetController` deletes the closed ones, document by document so that their keys go,
  then runs upstream's reset of the open one. Upstream's is last because it removes the PIN. If a
  closed wallet cannot be deleted, the reset stops there and says so; the way out of a lasting
  failure is to clear the app's storage. "Reset wallet" in Settings says that it is for every
  profile. The ids come from multipaz's store, because wallet-core's `getDocuments` answers with
  an empty list when the documents cannot be read.
- **The documents Android offers to websites** (Digital Credentials API) are one list for the app,
  kept outside it. A switch empties it, best effort. Every later start on a phone that has
  switched fills it with the open profile's documents (`BrowserListRefill`): upstream fills it
  only when a document or the setting changes, and hides a failure, so filling it once could leave
  it empty or another profile's.

## Consequences
- Going back to a profile shows its documents, history and refresh tokens as they were; the first
  time a profile is opened it is empty.
- The switch step, its sheet, the way through upstream's PIN screen, the switch's mark and the
  finishing step are gone.
- Two more upstream bindings are replaced, `DatabaseService` and `WalletCoreResetController`
  (`CompositionTest`). `BuiltInProfilesConfigTest` fails if upstream's configuration starts to
  name files of its own.
- A closed profile's documents are neither renewed nor checked for revocation until it is opened.
  If its refresh token has expired by then, renewing needs a login.
- If the database key is lost, upstream deletes its database; every profile's goes then, since no
  one of them could be opened.
- The ARF treats several wallet units on one device as separate, each with its own keys (main text
  section 4, WIAM_09). Here the profiles share one app, one PIN and the attestation key of a
  server they both use, so that server can link them. Accepted for test identities.
- ADR-0008's gap stays: the reset leaves wallet-core's attestation and DPoP keys.
- The profile that is open stays open after "Reset wallet".
- The closed wallets are deleted before upstream checks that its workers have stopped. If they
  have not, its reset fails with the open wallet whole and the closed ones gone; running it again
  is safe.
- A documents file that SQLite finds corrupt is deleted by Android when it is opened, and with it
  the only record of its keys' names: those keys stay in the keystore, unusable.
- An earlier build installed again resets upstream's files when it switches, removes the PIN and
  renames the home profile. The other closed wallets stay and open under the PIN set next. A
  profile that had files of its own by then uses upstream's instead, and its earlier documents
  stay out of reach until "Reset wallet" deletes them.
- wallet-core's two file names are repeated in `WalletFolder`: read them again when it changes.
- Tried on a phone, 2026-12-23: the maintainer reported no fault. Which cases were tried is not
  recorded.
- Checks: `ProfileStoreTest`, `WalletFolderTest`, `WalletEraserTest` (real files and documents),
  `ProfileDatabaseContextTest` (upstream's database through Room),
  `AllWalletsResetControllerTest`, `ProfileSwitcherImplTest`, `BrowserListRefillImplTest`,
  `ProfileWalletCoreConfigTest`.

## Alternatives
- One store with each document tagged by its profile (wallet-core's document manager identifier):
  upstream's database has no such tag and must be split anyway, and a wallet could not be deleted
  as files.
- Move the files aside and back at a switch: three databases, moved while the app runs; a process
  that ends midway leaves a mix. Nothing is gained over files that stay.
- Keep a list of the deleted documents and add them again: a login at every issuer, every switch.
- One app for each profile: rejected in ADR-0008.
