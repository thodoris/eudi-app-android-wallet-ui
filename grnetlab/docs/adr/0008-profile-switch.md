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
- **Profiles as data:** a profile moves upstream's issuers (`IssuersChoice.Moved`) and signing
  services (`SigningServiceChoice.Moved`) to other addresses, keeping every other field, and may
  replace the wallet provider's host. Moves are checked both ways (`AddressMoves`): every
  upstream address must be moved and every move must match one, so an address upstream adds or
  renames fails the profile's test (`BuiltInProfilesConfigTest`, on upstream's real
  configuration) instead of being used unmoved. `ProfileConfigLogic` wraps upstream's
  `ConfigLogic` by delegation for the signing services, as `ProfileWalletCoreConfig` wraps
  `WalletCoreConfig`.
- **The switch is upstream's reset plus our two writes, then a restart.** `ProfileSwitcherImpl`
  decides whether a switch runs: the switch rules (`ProfileSwitchRule`: a profile of this build,
  not the active one), and when the wallet has a PIN an unlocked session, checked in the same
  step that starts the switch (`SessionController.runIfUnlocked`, as upstream's reset checks the
  session); one switch at a time, in the switcher's own scope, so leaving the screen ends only
  the wait. `SwitchSteps` runs it: the switch is marked, upstream's
  `WalletCoreResetController.resetWallet()` runs, the new profile is saved with the mark removed
  in one `commit()`, and `AndroidAppRestarter` ends the process (in the foreground it first
  starts the app's task again from its launcher; in the background Android forbids that).
- **A process that ends during the switch** leaves the mark; the start gate sends it to the
  switch step, which finishes the switch without asking again (the PIN was given before the
  reset started; upstream says its reset can run again). A failed reset clears the mark and
  keeps the stored profile, as upstream's own reset failure leaves the wallet.
- **The flow:** the setup screen (and the blocking screen of ADR-0007) → a sheet that says what
  is deleted → upstream's PIN screen when the wallet has a PIN (from the blocking screen it also
  unlocks the wallet, as upstream's login) → our switch step `GRNETLAB_PROFILE_SWITCH`, which
  takes its place. Our `ConfigUILogic` counts the step as a login screen (a start reaches it
  while locked) and as a protected flow (as upstream's reset screen).

## Consequences
- One more upstream binding is replaced (`ConfigLogic`); `CompositionTest` lists it and
  `UpstreamAdapterModuleTest` checks our wrapper (the composition test keeps an inert
  `ConfigLogic`, since upstream's reads preferences).
- Our profile file survives the reset, which clears only upstream's own preferences; the mark
  and the id are ours alone.
- The switch leaves the old profile's DPoP keys and wallet attestation keys, which upstream's
  reset deletes neither; harmless, and a candidate for an upstream issue.
- A link kept for after login is lost with the process, as the plan wants after a switch.
- Not closed by the switch: ADR-0007's NFC point (a reader's tap under an unknown profile).
- Checks: `AddressMovesTest`, `ProfileSwitchRuleTest`, `ProfileStoreTest`,
  `ProfileWalletCoreConfigTest`, `ProfileConfigLogicTest`, `BuiltInProfilesConfigTest`,
  `ProfileStorageImplTest`, `ProfileSwitcherImplTest`, `AndroidAppRestarterTest`, the switch
  step's and the screens' view model and interactor tests, `SwitchRoutesTest`,
  `StartGateSplashInteractorTest`, `VariantConfigUILogicTest`, `GrnetlabGraphsTest`,
  `CompositionTest` (A5).

## Alternatives
- Change the profile in the running process: Koin's singles, wallet-core's wallet and the
  signing library's configuration are built once per process; rebuilding them in place means
  replacing upstream's lifecycles. The restart costs one relaunch.
- Reset without a mark: a process that ends after the reset started would leave a half-reset
  wallet under the old profile, with nothing to finish it.
- One app per profile (a flavour each): the plan keeps one app with named profiles (D1).
