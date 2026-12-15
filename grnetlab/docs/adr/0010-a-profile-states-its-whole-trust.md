# 0010. A profile that changes trust states all of it, as our own types

- Status: accepted
- Date: 2026-12-16

## Context
A profile is the context the wallet works in: the EU's test environment, a Large Scale Pilot, or
its maintainer's own verifiers. Each trusts other people. Read at upstream's tag 44 (`267e08b`),
wallet-core 1.0.0, the EU's trusted-list library 0.5.1-alpha.1 and ARF v3.0.0 (annex 2.02).
- wallet-core asks whom to trust in six places: who issued an attestation, who signed its status
  list, who signed an issuer's metadata, a verifier's request, and the registration certificates
  of issuers and of verifiers. Each place without a source of its own falls back silently to the
  central one, which in upstream's demo is the EU's test lists.
- Upstream sets the policy for issuers' registration certificates inside its issuer trust block. A
  wallet that replaces the block loses it, and wallet-core's default is to require the
  certificate.
- Pilots publish lists that wallet-core cannot read: it reads signed JSON, and they serve XML. A
  list names a CA for each issuer or verifier, not one CA for all.
- Some verifiers send the listed CA along with their own certificate. Java's PKIX check refuses
  such a chain when that CA is not self-signed.
- An attestation's rulebook gives its type one legal category, or leaves several open. Upstream
  refuses only PIDs of an unknown issuer, and stores and marks everything else.
- An issuer may give one PID credential at a time. Upstream presents a PID credential once, so
  that PID is used up by its first presentation.

## Decision
- **A profile keeps upstream's trust or states all of its own** (`TrustChoice`: `Inherit` or
  `Replace`). `TrustSettings` has no default values and no "add to upstream's": CAs for each
  category of attestation, for access certificates and for registration certificates, a rule for
  each attestation type, and what happens to types without a rule. Where a list of CAs is empty,
  nobody is trusted.
- **A rule per attestation type** (`AttestationRule`): the categories the type may have, and
  whether an attestation of an unknown issuer is refused or stored and shown as not confirmed.
  The answer belongs to the type, so two rules never mix.
- **Our own types in a core module**, `:grnetlab-trust-core`, which knows no profile, upstream or
  wallet-core; **one function in an adapter**, `trustOnly` in `:grnetlab-trust-adapter`, which
  replaces wallet-core's source in all six places and puts a source without lists behind them.
  Upstream keeps what is not about whom to trust: whether an unknown verifier is refused, the
  user's setting for registration certificates, and that issuer metadata must be signed.
- **The chain check is the library's** (PKIX), behind its public interface. Our part is small
  (`TrustedCas`): it picks the CAs of the purpose and cuts the chain before the trusted CA.
  Every signature up to that CA is still checked.
- **CA certificates are text until used**, each with its SHA-256. The catalogue of profiles is
  made at every start, so a certificate that cannot be read must not stop other profiles. It is
  left out and logged, and the wallet then trusts fewer people.
- **A profile may have its own issuers** (`IssuersChoice.Replace`), with the settings upstream
  gives its own, **and reusable PIDs** (`PidUseChoice.Reusable`), which follow upstream's policy
  for every other document.
- **The wiring point joins the profiles** (ADR-0008): `BuildProfiles.kt` in `app/src/grnetlab/`
  lists the platform's and each pilot's. A pilot that needs no code of its own is data in one core
  module, so core modules join the app too (ADR-0004, update 2026-12-15).

## Consequences
- A new context is data: a pilot's folder with its profile, and one line in `BuildProfiles.kt`.
- The trust adapter uses classes of the EU's trusted-list library directly, an alpha version;
  wallet-core has no other public way to give it a trust source. A port that changes them breaks
  the adapter's build. `WalletCoreTrustApiTest` names each trust setting a new wallet-core adds.
- wallet-core does not show what it was configured with, so the tests record the blocks, run them
  on mocks of its builders and ask the sources found there. They show what each chain leads to,
  not that wallet-core asks; a phone check shows that.
- `trustOnly` changes upstream's one shared configuration. A process has one profile, and a switch
  restarts the app, so nobody needs upstream's back.
- With registration certificates checked (a setting of upstream's, off by default), issuers
  without one are refused, whatever the profile.
- Where a profile with its own trust follows the ARF, and where not:

| Point | ARF v3.0.0, annex 2.02 | Here |
| --- | --- | --- |
| Issuer metadata signed under a trusted access CA | ISSU_23, ISSU_24, ISSU_34 | follows |
| PID or PuB-EAA of an unknown issuer | ISSU_07, ISSU_09, ISSU_11b: delete | follows when its rule refuses; upstream's demo refuses only PIDs |
| Type with several categories | ISSU_08, ISSU_09, ISSU_10 | any of them is accepted; kept when unknown, since it may be non-qualified |
| Non-qualified attestation, its issuer's CA not held | ISSU_10: no check required | kept, shown as not confirmed |
| The same, failing under a CA that is held | ISSU_10, ISSU_11b: delete | kept, shown as not confirmed: wallet-core gives one answer for both |
| CAs read from the lists and kept current | ISSU_10a, ISSU_10b | a copy in the profile, renewed by a new build |
| Only, and all, listed access CAs | ISSU_23, RPA_04 | the CAs; a certificate that a list names by itself is not supported |
| Revoked certificates | "valid at the time of validation": ISSU_24, ISSU_34 | not checked: most certificates of the pilots' lists carry no address for it, and checking would refuse them |
| Unknown verifier | RPA_06a: refuse, or let the user choose | refused, as upstream |
| One PID credential shown more than once | ISSU_47 to ISSU_49 allow it | only with `Reusable`; verifiers can then recognise the user, so for test identities |

## Alternatives
- **Add a profile's CAs to upstream's lists:** a pilot's wallet would accept the EU's test issuers,
  and a test would pass for the wrong reason.
- **Wrap wallet-core's types in the profile:** profile-core would depend on wallet-core, against A1.
- **Our own chain check with `java.security`:** security code of our own to maintain.
- **Convert the pilots' XML lists, on a server or in the app:** a service to run, or a list parser
  and signature check of our own. Not now; a profile's lists can come later as one more source
  for a category, without changing the rules.
- **Certificates as files in a module's resources:** a unit test reads them from the module, and
  would not notice one missing from the app.
