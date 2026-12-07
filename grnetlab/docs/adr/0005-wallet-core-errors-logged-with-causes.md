# 0005. Wallet Core's errors are logged with their causes

- Status: accepted
- Date: 2026-12-07

## Context
On a OnePlus 12 (OxygenOS 16.0.10), issuance fails in our app and in the official app alike
("Oops! Something went wrong"). The wallet's log file shows only "Error creating key", after
"Creating DPoP key of algorithm: ES256". That message is multipaz 0.101.0's
`AndroidKeystoreSecureArea.createKey`, which wraps the keystore's exception as its cause. Wallet
Core 1.0.0 passes the exception on (`issue/openid4vci/Utils.kt`: `l.e(TAG, "$result",
result.cause)`), and upstream's `WalletCoreLogControllerImpl` hands it to
`LogControllerImpl.e(tag, exception)`, which writes `exception.message` only
(`business-logic/.../controller/log/LogController.kt`, tag 44). The reason of a failure is lost,
in the file and in logcat. Upstream issue #568 shows the same message with no reason.

Upstream's code stays as upstream wrote it (Principle 1). A piece of it is replaced only when a
feature of ours needs it to behave differently, or for a security reason, and then by our own
class behind upstream's interface, bound by a Koin override that the composition test lists
(A5). Here our diagnostics need the reason, and upstream's interface `WalletCoreLogController`
is the place to do it without a hook.

## Decision
`CauseLoggingWalletCoreLogController` in `:grnetlab-upstream-adapter` implements upstream's
`WalletCoreLogController` and wraps upstream's own, made by upstream's
`provideWalletCoreLogController`. An error record with an exception goes on with the stack trace,
every "Caused by" included, in its message; every other record goes on unchanged, so upstream's
level filter and outputs stay. `upstreamAdapterModule` replaces upstream's binding, and the
composition test lists it as an allowed replacement (A5). No upstream file changes.

Upstream's logger is made at the first record. Making it reads the whole wallet configuration,
and resolving our bindings must not: the composition test resolves every one of them with inert
preferences. The `LogController` and the configuration it needs are resolved when Koin makes
ours, so the first record needs no Koin scope: the logger lives as long as its wallet, which can
outlive the Koin scope that made it, and Wallet Core also hands it to multipaz's process-wide log
printer.

## Consequences
- Every Wallet Core error from now on shows its reason in the file that Settings shares and in
  logcat. Log files are written only in debug builds (upstream's `shouldWriteLogFile`), but
  upstream sends its log to logcat in every build, and release builds keep error records, so a
  release build's logcat gets the stack traces too. A cause's message can carry part of a
  server's answer. Accepted for now: the fork ships debug builds only, to test phones, whose log
  already holds HTTP bodies at the debug level. A release build for other users needs a decision
  on this first (for example a log-level setting).
- Errors the app logs itself through `LogController.e(exception)` still lose their causes; that
  needs a hook in upstream's file, which nothing requires yet.
- `upstream-paths.toml` watches upstream's `WalletCoreLogController.kt`, `LogController.kt` and
  `LogicCoreModule.kt`, so a port sees any change to them. When upstream's `LogControllerImpl`
  logs the stack trace itself, the wrapper, its binding and this ADR go (superseded).
- Checks: the wrapper's unit tests, `UpstreamAdapterModuleTest` (an error with a cause reaches
  upstream's `LogController` with "Caused by"), `CompositionTest` (A5).

## Alternatives
- Change `LogControllerImpl.e` in upstream's file: one line, but a change to an upstream line,
  which G1 refuses; a hook would need its own entry and a bypass merge for a diagnostics fix.
- Ask for a bug report each time: the keystore's own log line is often there, but not the
  wallet's stack, and it needs the phone's whole system log.
- Offer the one-line fix upstream: worth doing, and then this wrapper goes; not ours to wait on.
