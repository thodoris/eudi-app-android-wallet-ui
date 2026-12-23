# 0008. A profile switch resets the wallet with upstream's reset and restarts the app

- Status: accepted for the profiles as data, their catalogue and the restart (updated 2026-12-16);
  the switch itself (reset, mark, sheet, PIN, switch step) is superseded by
  [0012](0012-a-wallet-for-each-profile.md)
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
  saved with the mark removed in one `commit()`, and `AndroidAppRestarter` ends the process (in
  the foreground it first starts the app's task again from its launcher; in the background
  Android forbids that).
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
  failure, as the switch's own screen does). A finishing step reads the mark again just before
  it starts, so it never runs a reset without one. A reset that fails at every start keeps the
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
  and the id are ours alone.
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

## Update 2026-12-13: the restart in the background, the finishing step, best-effort writes
- **Seen on a phone:** a switch whose app was sent to the background, or whose screen turned
  off, during the reset ends without the app coming back; it starts with the new profile the
  next time it is shown (opened, from Recents, or at unlock). On the phone this looks like a
  restart in the foreground, and upstream's reset deletes the log files, so the log starts at
  the switch's line. `AndroidAppRestarter`, now bound once for the app, logs which way it ends
  the process before it does (starting the app again from its launcher, only ending it, or a
  start that failed, with its cause); its logging is best effort and never decides whether the
  app starts.
- **The finishing step decides from one look at the running switch, then one read of the mark,**
  under the switcher's lock: it joins the switch running when the mark is that switch's target or
  gone, else starts the marked switch, else, with no mark, gets the outcome of this process's last
  switch (the one that removed the mark) instead of "There is no switch to finish.". The order
  keeps the Decision's guarantee that no reset runs without a mark: the switch writes the mark
  outside the lock and ends only after its writes, so a mark read after the switch was seen ended
  reflects its last write. The step's answer no longer depends on which of its reads saw the mark
  go. A finishing step can only finish what a mark holds, so it offers Retry only while the mark
  stays (a failed reset that kept it); the switch's own screen keeps its Retry, which starts the
  switch again.
- **Best-effort writes:** a first start whose write of the default fails runs with the default
  and writes it at the next start, as the removal of a mark this build does not know is best
  effort; both failures go to the app's log, and no write stops a start. "After any failed
  write" in the Decision means a write of the switch. If a later build changed the catalogue's
  default, a wallet whose id never reached the disk would start under the new default with
  documents of the old one; this needs every write of the id to have failed, and no build
  changes the default today.

## Update 2026-12-16: the catalogue is joined at the wiring point
The catalogue's binding moved from `upstreamAdapterModule` to the app's wiring point
(`BuildProfiles.kt` in `app/src/grnetlab/`), before the first pilot's profile, as the Decision
says. profile-core keeps the platform's profiles as a list (`BuiltInProfiles.ALL`); the profiles
and the one of a first start are the same as before.

## Update 2026-12-23: a switch that cannot reach its step
Whether the wallet has a PIN is read before the switch step, to choose the way into it
(`SwitchRoutes`). When that read fails, or the PIN screen cannot be configured, nothing was changed
and there is no switch step yet: the screen that asked (the setup screen or the blocking screen)
shows the error, and closing it returns there. It offers no Retry: the profile can be tapped again.
The cause goes to the app's log. "Every failure ends on the switch step" in the Decision holds from
the step on.

This is a precaution, as the same guard in `ProfileSwitcherImpl.switchTo`. A preferences store that
cannot be opened at all stops the app earlier, in upstream's activity, which writes the session's id
to it when the app opens; this change does not help there.
