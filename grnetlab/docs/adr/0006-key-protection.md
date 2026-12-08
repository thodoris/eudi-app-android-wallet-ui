# 0006. Keys go to the TEE when the phone's StrongBox fails a check

- Status: accepted
- Date: 2026-12-09

## Context
Upstream's configuration asks wallet-core 1.0.0 for StrongBox whenever the phone declares it:
document keys through `configureDocumentKeyCreation(strongBox = IfSupported)`
(`core-logic/src/demo/.../config/WalletCoreConfigImpl.kt`, tag 44), and the DPoP key through
`DPopConfig.Default`, which uses StrongBox whenever the phone declares it and keeps its keys in
`noBackupFilesDir/dpop_metadata`. A phone can declare StrongBox and fail to use it: on a OnePlus
12 every StrongBox key fails after about 36 s (`SECURE_HW_COMMUNICATION_FAILED`, -49), so the
wallet can make no PID, in our app and in the official one.

Upstream builds the wallet once per app session, reading `WalletCoreConfig.config` at that
moment; wallet-core reads the configuration before it initialises multipaz. On a first start,
the route after the splash already builds the wallet (it reads the documents,
`SplashInteractorImpl`), and onboarding and the first PID follow in that session. A PID asks
for 10 keys, made one after another.

ARF v3.0.0 `main/04-high-level-architecture.md` §4.3.2 counts the TEE and a secure element as
keystores of different levels of security; the TEE is the lower one. Upstream's wallet provider
receives only public keys, so it cannot tell where a key was made.

## Decision
Where wallet-core makes the document keys and the DPoP key is a property of the phone, not a
profile choice. Two modules (ADR-0002): `:grnetlab-key-protection-core` (the rule, the check's
results, the rules of its stored record) and `:grnetlab-key-protection-adapter` (the check on the
phone, its record, wallet-core's settings, the Koin module).

- **The check** (`StrongBoxCheckImpl`): through multipaz's `AndroidKeystoreSecureArea`, with key
  settings as wallet-core makes them, a control key in the TEE (create, sign, verify with its
  public key, delete), then the same in StrongBox. PASSED: both work. FAILED: the control works
  and StrongBox does not. INCONCLUSIVE: the control fails, our code fails before the keystore, or
  3 attempts started without a result. It runs once per OS build (`Build.FINGERPRINT`) when the
  phone declares StrongBox, or on "Check again"; the attempt is saved before it starts. It runs
  in an app-wide scope on IO and is never cancelled (a keystore call blocks its thread). Its
  record is in our own preferences file (`commit()`), which upstream's reset does not clear.
  One log line through upstream's `LogController` names the outcome and the exception.
- **The rule** (`KeyProtectionRule.placement`): not declared, PASSED or INCONCLUSIVE: upstream's
  settings. FAILED, or no result yet: the TEE. After an OS update the previous result applies
  until the new check finishes.
- **Where it applies** (no hook): `KeyProtectionWalletCoreConfig`, the outer layer of our one
  `WalletCoreConfig` binding (key protection around the profile around upstream's). It reads the
  rule at every read: for the TEE, `strongBox = Disabled` only where upstream's policy is
  `IfSupported`, and an issuer with `DPopConfig.Default` gets the same DPoP settings with
  StrongBox off over `TeeDpopSecureArea` (wallet-core's own storage file and partition, so DPoP
  keys made before still resolve). Everything else passes through.
- **The first-start wait** (`StartGateSplashInteractor` in `:grnetlab-setup-feature`, a replaced
  `SplashInteractor` binding): it starts the check and, on a first start (StrongBox declared, no
  result ever stored), waits for it at most 5 s before upstream's route builds the wallet. It
  never cancels the check. Later starts never wait.

## Consequences
- A phone whose StrongBox works keeps upstream's behaviour from its first key; a failing one
  waits 5 s once and then makes every key in the TEE. The log line shows which one, and why.
- A fault of ours (INCONCLUSIVE) keeps upstream's settings: it shows as upstream's failure,
  never as a quiet move to a lower level of security.
- Not covered: a StrongBox that passes the check and fails later; upstream's biometric key
  (`KeystoreController` falls back only on `StrongBoxUnavailableException`), so biometric unlock
  stays off on such a phone, and the PIN works.
- `TeeDpopSecureArea` copies `DPopConfig.Default`'s settings: `TeeDpopConfigTest` compares them
  with wallet-core's own on the classpath, so a wallet-core that changes them fails in CI.
  `upstream-paths.toml` watches `gradle/libs.versions.toml`, `SplashInteractor.kt` and
  `FeatureStartupModule.kt`.
- Checks: the core tests (the rule, the store's rules, a run's outcomes), the adapter's tests
  (the check with fake key operations, the record under Robolectric, the decorator on one shared
  instance, `TeeDpopSecureArea`), the gate's tests in virtual time, `CompositionTest` (A5). The
  real keystore is proven on the phone only: Robolectric declares no StrongBox.

## Alternatives
- Try StrongBox at every key creation and fall back on any failure (Italy's IT-Wallet): ~36 s
  per key on a failing phone, 10 keys per PID, and for document keys it needs upstream's wallet
  construction rebuilt (`provideEudiWallet` uses an `internal` class: a copy or a hook).
- The TEE on every phone: it would move healthy phones off StrongBox too.
- A profile choice: the failure belongs to the phone, not to the issuers or the trust list.
- multipaz's `testKeyAttestationsAndEcdsaSigning`: it also requires a locked bootloader and
  Google's root, so it would send a developer's healthy phone to the TEE.
- Starting the check when Koin starts, without a gate: it would overlap the activity's first
  keystore use, and the order would rest on an unverified race.
