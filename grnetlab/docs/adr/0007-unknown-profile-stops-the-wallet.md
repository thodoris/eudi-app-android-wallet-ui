# 0007. A stored profile this build does not have stops the wallet

- Status: accepted
- Date: 2026-12-12

## Context
The active profile's id is kept on the phone (`ProfileStorageImpl`). A build that lacks it (an
older build, or one of another series, installed over a newer one) reads
`ActiveProfile.Unknown`. Until now such a wallet ran with upstream's values: the issuers, the
wallet provider and later the trust lists of upstream's configuration, not the profile's. A
wallet's documents and keys belong to the profile that made them, so running another
profile's values on them is wrong.

Two paths reach upstream's wallet code (tag 44):
- the activity: the splash asks `SplashInteractor` for its route, and upstream's route already
  builds the wallet (it reads the documents, `SplashInteractorImpl`);
- WorkManager: the revocation and re-issuance workers (`RevocationWorkManager`,
  `ReIssuanceWorkManager`, `core-logic/.../worker/`) are scheduled by an earlier start and run
  without the splash, after an app update even before the app is opened. WorkManager makes
  them through Koin's worker factory, which asks for a `ListenableWorker` named after the
  worker's class name (`KoinWorkerFactory`, Koin 4.2.2); `workerOf` binds each worker under its
  own type and, with the same name, as a `ListenableWorker`.

## Decision
- **The activity:** the start gate (`StartGateSplashInteractor`) sends an unknown profile to our
  blocking screen `GRNETLAB_PROFILE_BLOCKED`, before upstream's route and before the StrongBox
  check. The screen names the stored profile and closes the app; switching to a profile of
  this build (which resets the wallet) comes with the profile switch. Our `ConfigUILogic`
  wrapper counts the screen among the login screens, so the lock checks leave a locked wallet
  on it. Links that arrive are kept as upstream keeps them before login; nothing there opens
  them.
- **The workers:** our adapter module replaces each worker's `ListenableWorker` binding. Under a
  known profile it resolves upstream's own definition of the worker (still bound under its own
  type) with the same worker parameters; under an unknown one it gives an
  `UnknownProfileWorker`, which logs one line and succeeds without doing the work. Nothing is
  cancelled: periodic work runs as upstream's again once a build with the profile is back; a
  one-time run (the revocation check the dashboard asks for once per process) is skipped.

## Consequences
- Through these two paths an unknown profile reaches no upstream wallet code: no issuer, wallet
  provider or status list is contacted with values that are not the profile's.
- Four more upstream bindings are replaced (`ConfigUILogic` and the two workers'
  `ListenableWorker`; `SettingsInteractor` for the Settings entry); `CompositionTest` lists them
  and makes the workers through Koin's worker factory, as WorkManager does. It also fails when
  upstream adds a worker that no binding of ours covers, so a port cannot let one through.
- Not covered: work of another kind that upstream starts in a later release outside these
  two workers, and the in-process deferred-issuance scheduler, which only the dashboard
  starts (never reached from the blocking screen).
- Open: an NFC reader's tap reaches `NfcEngagementService`, which builds the wallet with
  upstream's values from the session id that `EudiComponentActivity` sets at every start, the
  blocked one included. Answering a request needs upstream's presentation screens, which the
  blocking screen cannot reach, so nothing should be presented; not tried on a phone. To close
  with the profile switch.
- Checks: the gate's tests, the worker bindings' tests (`UpstreamAdapterModuleTest`), the
  screen's view model and interactor tests, `VariantConfigUILogicTest`, `GrnetlabGraphsTest`
  (the route is in the graph H4 adds), `CompositionTest` (A5).

## Alternatives
- Cancel upstream's periodic work from the start gate (the first design): the work can run
  before the app is opened after an update, and it would have to be scheduled again later.
- Run with upstream's values (the state before): wrong values on the profile's documents.
- Copy upstream's worker constructors into our bindings: a constructor change upstream would
  need a matching change here; resolving upstream's own definition needs none.

## Update 2026-12-13
The blocking screen has a second way out: it lists this build's profiles and switches to one,
which resets the wallet (ADR-0008); its PIN screen also unlocks the session, for the switch step
only. That reset builds upstream's wallet with upstream's values, only to delete: upstream's
reset stops the background work and deletes the documents, the database, its preferences, the
log files and the cache, and contacts no server (`WalletCoreResetController`), so the first
consequence above still holds for what reaches a server. The NFC point above stays open: the
switch does not change what a reader's tap reaches while the screen shows.

## Update 2026-12-23
Switching away from the blocking screen no longer resets the wallet (ADR-0012): the unknown
profile's wallet stays on the phone for a build that has it, and the switch needs no PIN, since it
shows and deletes nothing. The NFC point above stays open.
