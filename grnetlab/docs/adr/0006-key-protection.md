# 0006. Keys go to the TEE when the phone's StrongBox fails a check

- Status: accepted; updated 2026-12-12 and 2026-12-23 (at the end)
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

ARF v3.0.0 `main/04-high-level-architecture.md` §4.3.2 ("Components of a Wallet Unit", item
"Keystore") gives "a Secure Element, a TPM, TEE, or secure enclave, or a remote HSM" as examples
of a keystore, each "associated with a certain level of security" depending on its
implementation; it ranks none of them. The same paragraph says that "a keystore cannot be used
for PID private keys", which need a WSCA/WSCD.
Upstream's wallet makes the PID's keys in a keystore (StrongBox or the TEE) and has no WSCA/WSCD;
this decision changes only which keystore. Upstream's wallet provider receives only public keys,
so it cannot tell where a key was made.

## Decision
Where wallet-core makes the document keys and the DPoP key is a property of the phone, not a
profile choice. Two modules (ADR-0002): `:grnetlab-key-protection-core` (the rule, the check's
results, the rules of its stored record) and `:grnetlab-key-protection-adapter` (the check on the
phone, its record, wallet-core's settings, the Koin module).

- **The check** (`StrongBoxCheckImpl`): through multipaz's `AndroidKeystoreSecureArea`, with key
  settings as wallet-core makes them, a control key in the TEE (create, sign, verify with its
  public key, delete), then the same in StrongBox. PASSED: both work. FAILED: the control works
  and StrongBox does not. INCONCLUSIVE: the control fails, our code fails before the keystore, or
  3 attempts started without a result; an inconclusive outcome replaces no earlier PASSED or
  FAILED (`StrongBoxCheckStore.resultAfter`), since it says nothing about StrongBox. It runs once
  per OS build (`Build.FINGERPRINT`) when the phone declares StrongBox, or on "Check again"; the
  attempt is saved before it starts. Its keys have aliases of their own
  (`grnetlab_strongbox_check_tee`, `..._strongbox`): multipaz uses an alias as the Android
  Keystore alias, beside wallet-core's keys. It runs
  in an app-wide scope on IO and is never cancelled (a keystore call blocks its thread). Its
  record is in our own preferences file (`commit()`), which upstream's reset does not clear.
  One log line through upstream's `LogController` names the outcome and the exception.
- **The rule** (`KeyProtectionRule.placement`): not declared, PASSED or INCONCLUSIVE: upstream's
  settings. FAILED, or no result yet: the TEE. After an OS update the previous result applies
  until the new check finishes, and still after it when that check is inconclusive.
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
- A phone whose StrongBox works keeps upstream's behaviour from its first key if the check
  (two keys with attestation, signed with and verified) finishes within the 5 s wait. That time
  is not measured yet on a healthy phone: when the check takes longer, the keys of that first
  session, the first PID's included, are made in the TEE and stay there; later sessions use
  StrongBox. A failing phone waits 5 s once and then makes every key in the TEE (its StrongBox
  took about 36 s to fail). The log line shows which one, and why.
- A fault of ours (INCONCLUSIVE, without an earlier result) keeps upstream's settings: it shows as
  upstream's failure, never as a quiet move from StrongBox to the TEE.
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

## Update 2026-12-12: seen on a phone whose StrongBox works
- A OnePlus 12 whose StrongBox failed on Android 16 (security patch 2026-10) attests from
  StrongBox after its update to Android 17 (patch 2026-11), read from its key attestation
  records. The check logged PASSED before wallet-core's first log line, so it ended inside the
  5 s wait and the first keys went to StrongBox; its duration is still not logged.
- The PID from the EU issuer asked for more keys than the Context's 10: its mandatory reuse
  policy is `OnceOnly(batchSize=30)` for each of its 3 documents, and wallet-core makes a
  document's keys before its first request (`DocumentCreator`, `createDocument`). In StrongBox
  the 90 keys took about 60 s (about 0.7 s each) of the 90 s between the issuer's return and the
  documents. Upstream's settings ask for StrongBox the same way, so the official app pays the
  same.
- That PID, its keys in StrongBox, was presented at the EU's development verifier as SD-JWT: the
  app's log has "Verifier accepted the response" (the maintainer chose the HAIP profile there;
  the log does not name it). Later starts used the stored result and logged no new check, as
  decided (once per OS build).
- The TEE fallback (a FAILED check) has not been seen on a phone since; its tests cover it.
- A new result reaches the issuers' DPoP keys from the next issuance (upstream makes a documents
  controller per use, and each reads the issuers' settings again) and the documents' keys from
  the next start (their settings are read once per wallet build).
- Key protection acts only where upstream asks for StrongBox with `IfSupported` and gives an
  issuer wallet-core's default DPoP; `UpstreamKeySettingsTest` (app) now checks upstream's
  configuration of this build for both, so a port that changes them fails.

## Update 2026-12-23: a check that did not pass runs again
The Decision's "once per OS build" made one bad moment final: a phone with no attestation keys left
for StrongBox while it is offline (Android calls this error temporary, `KeyStoreException`
`ERROR_ATTESTATION_KEYS_UNAVAILABLE`), or a TEE control that failed once, decided until the next OS
update or "Check again".

- Only a pass is final for its OS build. After FAILED or INCONCLUSIVE the check runs again at a
  later start: the second check at least an hour after the start of the first, the third at least a
  day after the second, then no more. A check that never finished counts too. While no check has
  given this OS build a result, every start tries without a wait, three times at most, as before.
  "Check again" counts from one again.
- The last result applies until the new check finishes, as after an OS update, so no start waits
  for a retry and keys move only on a result.
- A phone whose StrongBox never works pays two more checks in the background (about 36 s each on
  the phone of the Context), then none. A phone that stored FAILED or INCONCLUSIVE before this
  change pays three: one at its next start, then these two.
- A StrongBox that works only now and then may pass a retry and be used, where one FAILED kept such
  a phone on the TEE before. No simple rule tells it from a fault that is over. "Check again" moves
  it back only if that check fails, and its retries may pass again.
- Not chosen: retrying only what Android marks as temporary (`KeyStoreException.isTransientFailure`).
  It exists from Android 13, the app supports 10, and it would not cover an inconclusive check.
- Not seen on a phone: the rules are tested in the core module.
