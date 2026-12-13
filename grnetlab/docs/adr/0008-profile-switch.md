# 0008. A profile switch resets the wallet with upstream's reset and restarts the app

- Status: accepted
- Date: 2026-12-13

## Context
A wallet's documents and keys belong to the profile that made them (ADR-0007), and the profile is
read once per process, before Koin starts: the wallet's configuration, the signing library's
configuration (`EudiRQESUi.setup` keeps it from `Application.onCreate`) and Koin's singles are
built from it. "Upstream dev" is the first profile besides "Upstream demo": upstream's dev
servers in the demo build (the two issuers, the wallet provider and the signing service, the
addresses in which upstream's `dev` flavour differs from `demo`).

## Decision
- **Profiles as data, in one catalogue:** `ProfileCatalog` holds this build's profiles and the
  profile of a first start; it is bound once and read by the store, the switch rules and the
  screens, so none of them knows a profile the others do not. Its ids are unique and made of
  lowercase words and hyphens (they are kept on the phone and travel in screen routes). Today its
  profiles are the built-in ones in profile-core; the first pilot's profile moves the catalogue's
  binding to the wiring point (`GrnetlabContribution`), which joins the platform's profiles with
  the pilots' so that a pilot adds its profile without editing platform code. A profile
  moves upstream's issuers (`IssuersChoice.Moved`) and signing services
  (`SigningServiceChoice.Moved`) to other addresses, keeping every other field, and may replace
  the wallet provider's host. Moves are checked both ways (`AddressMoves`): every upstream address
  must be moved and every move must match one, so an address upstream adds or renames fails the
  profile's test (`BuiltInProfilesConfigTest`, on upstream's real configuration) instead of being
  used unmoved. `ProfileConfigLogic` wraps upstream's `ConfigLogic` by delegation for the signing
  services, as `ProfileWalletCoreConfig` wraps `WalletCoreConfig`.
- **The switch is upstream's reset plus our two writes, then a restart.** `ProfileSwitcherImpl`
  decides whether a switch runs: the switch rules (`ProfileSwitchRule`: a profile of this build,
  not the active one), and when the wallet has a PIN an unlocked session, checked in the same
  step that starts the switch (`SessionController.runIfUnlocked`, as upstream's reset checks the
  session). One switch runs at a time, in the switcher's own scope, so leaving the screen ends
  only the wait; a second call for the same profile waits for it. `SwitchSteps` runs it: the
  switch is marked, upstream's `WalletCoreResetController.resetWallet()` runs, the new profile is
  saved with the mark removed in one `commit()`, and `AndroidAppRestarter` (one per app) ends the
  process (in the foreground it first starts the app's task again from its launcher; in the
  background, the screen off included, Android forbids that, and the app starts afresh when it
  is next shown: opened, from Recents, or at unlock). It logs which way it took before the
  process ends: on the phone the two look alike, and upstream's reset deletes the log files, so
  the log starts at the switch's line.
- **Every failure ends on the switch step**, exceptions included, with a stage that says what the
  disk holds: whether Retry can help, and whether leaving the step must end the process so that
  the next start reads the disk (a failed `SharedPreferences` write has already changed this
  process's memory). After any failed write, every later outcome in that process ends it on
  Close and offers no Retry. A failed reset clears the mark and keeps the stored profile, as
  upstream's own reset failure leaves the wallet; a mark that cannot be saved is removed again.
  A cancelled switch is not a failure: its mark stays.
- **A process that ends during the switch** leaves the mark; the start gate sends it to the
  switch step, which finishes the switch without asking again: the PIN was given before the reset
  started, and upstream's reset can run again. While finishing, a failed reset keeps the mark,
  since that confirmed switch is still due; so does a switch still running that the step joins,
  unless its reset had already failed and removed the mark (the step then reports the reset
  failure, as the switch's own screen does; so does a step that comes just after such a switch
  ended). A finishing step reads the mark again just before it starts, so it never runs a reset
  without one. A reset that fails at every start keeps the
  app on the step until the app's storage is cleared (the README says how).
- **The flow:** the setup screen (and the blocking screen of ADR-0007) → a sheet that says what
  is deleted → upstream's PIN screen when the wallet has a PIN (from the blocking screen it also
  unlocks the session, for the switch step only) → our switch step `GRNETLAB_PROFILE_SWITCH`,
  which takes its place. Our `ConfigUILogic` counts the step as a login screen (a start reaches
  it while locked) and as a protected flow (as upstream's reset screen).

## Consequences
- One more upstream binding is replaced (`ConfigLogic`); `CompositionTest` lists it and
  `UpstreamAdapterModuleTest` checks our wrapper (the composition test keeps an inert
  `ConfigLogic`, since upstream's reads preferences).
- Our profile file survives the reset, which clears only upstream's own preferences; the mark
  and the id are ours alone. A start never stops at a write to it: a first start whose write of
  the default fails runs with the default and writes it at the next start, and a mark to a
  profile this build lacks is forgotten best effort (`ProfileStore`).
- Keys the switch leaves: ARF v3.0.0 asks a factory reset to have the WSCA/WSCD and keystores
  delete all cryptographic assets of the wallet unit (WIAM_13 in
  `annexes/annex-2/annex-2.02-high-level-requirements-by-topic.md` §A.2.3.23, Topic 40; the same
  text in `main/06-trust-model.md` §6.5.5). Upstream's reset deletes the documents with their
  keys, but not the wallet attestation keys and DPoP keys that wallet-core 1.0.0 keeps in their
  own stores (`wallet-attest.bin` and `dpop_metadata` in `noBackupFilesDir`; the reset clears
  `cacheDir`). The attestation key's alias is derived from the authorization server's URL
  (`SecureAreaWalletKeyManager`), so a switch back to a profile reuses that profile's earlier key
  with its servers, profiles that share an authorization server share its key (even toward
  different wallet providers), and within one profile a reset keeps the key, so its provider can
  link the wallet unit before and after the reset. Profiles with different servers use different
  keys. This is upstream's gap, inherited by the switch; to raise with upstream.
- A link kept for after login is lost with the process: after a switch the wallet starts afresh.
- Under a stored profile this build does not have, the reset builds upstream's wallet with
  upstream's values only to delete; it contacts no server (ADR-0007's update).
- Not closed by the switch: ADR-0007's NFC point (a reader's tap under an unknown profile).
- Checks: `ProfileCatalogTest`, `AddressMovesTest`, `ProfileSwitchRuleTest`, `ProfileStoreTest`,
  `ProfileWalletCoreConfigTest`, `ProfileConfigLogicTest`, `BuiltInProfilesConfigTest`,
  `ProfileStorageImplTest`, `ProfileSwitcherImplTest`, `AndroidAppRestarterTest`, the switch
  step's and the screens' view model, interactor and screen tests, `SwitchRoutesTest`,
  `StartGateSplashInteractorTest`, `VariantConfigUILogicTest`, `GrnetlabGraphsTest`,
  `UpstreamAdapterModuleTest`, `SetupFeatureModuleTest`, `CompositionTest` (A5).

## Alternatives
- Change the profile in the running process: Koin's singles, wallet-core's wallet and the
  signing library's configuration are built once per process; rebuilding them in place means
  replacing upstream's lifecycles. The restart costs one relaunch.
- Reset without a mark: a process that ends after the reset started would leave a half-reset
  wallet under the old profile, with nothing to finish it.
- One app per profile (a flavour each): one app with named profiles keeps one build, one
  release and one test matrix, and lets a tester move between servers without reinstalling.
