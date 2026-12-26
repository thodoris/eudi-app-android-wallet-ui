# 0010. A profile that changes trust states all of it, as our own types

- Status: accepted; updated 2026-12-25 and 2026-12-26 (at the end)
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
- wallet-core reads lists as signed JSON. The first pilot's lists are XML; others publish JSON
  too. Such a list names several CAs, and here and there a single certificate without its CA.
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
  nobody is trusted, and a category that a rule names must have its list.
- **A rule per attestation type** (`AttestationRule`): the categories the type may have, and
  whether an attestation of an unknown issuer is refused or stored and shown as not confirmed.
  The answer belongs to the type, so two rules never mix. A type without a rule has no issuers to
  check against; when it is stored, the app says that its issuer was not checked.
- **Our own types in a core module**, `:grnetlab-trust-core`, which knows no profile, upstream or
  wallet-core; **one function in an adapter**, `trustOnly` in `:grnetlab-trust-adapter`, which
  replaces wallet-core's source in all six places and puts a source without lists behind them.
  Upstream keeps what is not about whom to trust: whether an unknown verifier is refused, the
  user's setting for registration certificates, that issuer metadata must be signed, and that a
  status list of an unknown signer is accepted and only logged.
- **The chain check is the library's** (PKIX), behind its public interface. Our part is small
  (`TrustedCas`): it picks the CAs of the purpose and cuts the chain before the trusted CA.
  Every signature up to that CA is still checked.
- **CA certificates are text until used**, each with its SHA-256. The catalogue of profiles is
  made at every start, so a certificate that cannot be read must not stop other profiles. It is
  left out and logged, and the wallet then trusts fewer people.
- **A profile may have its own issuers** (`IssuersChoice.Replace`), with the settings upstream
  gives its own, **and reusable PIDs** (`PidUseChoice.Reusable`), which follow upstream's policy
  for every other document. How often a PID is shown is the issuer's to say, under every profile,
  when its metadata states a reuse policy that this wallet supports; `Reusable` applies only where
  it does not.
- **The wiring point joins the profiles** (ADR-0008): `BuildProfiles.kt` in `app/src/grnetlab/`
  lists the platform's and each pilot's. A pilot that needs no code of its own is data in one core
  module, so core modules join the app too (ADR-0004, update 2026-12-15).

## Consequences
- A new context is data as long as its trust is a set of CAs: a pilot's folder with its profile, and
  one line in `BuildProfiles.kt`. Reading a pilot's signed JSON lists is a later addition to the two
  trust modules, made with the first profile that needs it.
- A profile that wants the EU's test issuers and one verifier more states the EU's CAs again, as
  copies that can grow old. That is the price of a complete statement.
- The trust adapter uses classes of the EU's trusted-list library directly, an alpha version;
  wallet-core has no other public way to give it a trust source. A port that changes them breaks
  the adapter's build. `WalletCoreTrustApiTest` fails on each trust setting that a new wallet-core
  adds under a new name.
- wallet-core takes no empty list of CAs for registration certificates. A profile that trusts no
  provider of those relies on upstream naming none; `BuiltInProfilesConfigTest` fails when a
  release names one.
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
| PID, QEAA or PuB-EAA of an unknown issuer | ISSU_07, ISSU_08, ISSU_09, ISSU_11b: delete | follows when its rule refuses; upstream's demo refuses only PIDs |
| What makes a QEAA qualified | ISSU_08: validate the qualified signature | the chain to a listed CA only; marks in a certificate that name its category are not read |
| Type with several categories | ISSU_08, ISSU_09, ISSU_10 | any of them is accepted; kept when unknown, since it may be non-qualified |
| Non-qualified attestation, its issuer's CA not held | ISSU_10: no check required | kept, shown as not confirmed |
| The same, failing under a CA that is held | ISSU_10, ISSU_11b: delete | kept, shown as not confirmed: wallet-core gives one answer for both |
| Type that no rule names | ISSU_08, note b: the wallet knows the category | kept, shown as not checked, unless the profile refuses such types |
| Who signed a status list | PPNot_02, PPNot_05: trust anchors of their own, if notified | the issuers' CAs; an unknown signer is accepted and only logged, as upstream |
| Registration certificate of an issuer or a verifier | ISSU_23c, ISSU_24a, ISSU_34a, ISSU_34b, RPRC_17, from 24 months after the amending Regulation enters into force | checked only when the user's setting is on, as upstream |
| CAs read from the lists and kept current | ISSU_10a, ISSU_10b | a copy in the profile, renewed by a new build; until then a CA whose own time is over stays trusted, since PKIX does not check its dates |
| Only, and all, listed access CAs | ISSU_23, RPA_04 | the CAs; a certificate that a list names by itself is not supported |
| Revoked certificates | "valid at the time of validation": ISSU_24, ISSU_34 | not checked: most certificates of the first pilot's lists carry no address for it, and checking would refuse them |
| Unknown verifier | RPA_06a: refuse, or let the user choose | refused, as upstream |
| How often one PID credential is shown | ISSU_39, ISSU_39a: as the issuer's metadata says | follows for the policies wallet-core supports. Where the issuer says nothing: once, or with `Reusable` as often as needed (ISSU_48 and ISSU_49 allow it), and verifiers can then recognise the user, so for test identities. A used-up PID is not shown again while no new batch can be had, against ISSU_47, as upstream |

## Alternatives
- **Add a profile's CAs to upstream's lists:** a pilot's wallet would accept the EU's test issuers,
  and a test would pass for the wrong reason.
- **Wrap wallet-core's types in the profile:** profile-core would depend on wallet-core, against A1.
- **Our own chain check with `java.security`:** security code of our own to maintain.
- **Convert the first pilot's XML lists, on a server or in the app:** a service to run, or a list parser
  and signature check of our own. Not now; a profile's lists can come later as one more source
  for a category, without changing the rules.
- **Certificates as files in a module's resources:** a unit test reads them from the module, and
  would not notice one missing from the app.

## Update 2026-12-25: an issuer that offers no pushed authorization requests
A profile's own issuers keep upstream's settings, with exceptions that an issuer can state. The first
(`Issuer.pushedRequests`) is `PushedRequestsChoice.IfSupported`. The ARF asks for pushed authorization
requests (PAR) wherever the user is sent to the issuer's server (annex 2.02, ISSU_01: OpenID4VCI as HAIP
1.0, section 4, profiles it). Upstream requires them since its tag 45, and "Add document" then fails
at an issuer whose server has none. One of the first pilot's two issuers is such a one.
- It is a deviation from the ARF for that issuer only, stated in the pilot's profile and taken out when the
  metadata of its authorization server names a PAR endpoint. Until then the whole request travels in the
  browser's address, as it does there with upstream's setting at tag 44. When no issuer states the exception
  any more, `PushedRequestsChoice` goes too.
- Not for every issuer of a profile: the others would lose the requirement without a reason.

## Update 2026-12-26: an issuer that offers no encrypted answers
The second exception (`Issuer.responseEncryption`) is `ResponseEncryptionChoice.IfSupported`. An issuer
can encrypt the answer that carries the document, on top of https. wallet-core insists on it unless told
otherwise, upstream leaves that as it is, and the wallet then refuses an issuer that offers none before the
user signs in there. The first pilot's same issuer is such a one, as a phone showed.
- It is no deviation from the ARF: annex 2.02, ISSU_01, asks for OpenID4VCI as HAIP 1.0 profiles it.
  OpenID4VCI 1.0 (section 8.2) leaves an encrypted answer to the issuer's offer, and neither HAIP 1.0 nor
  ETSI TS 119 472-3 V1.1.1 names it. It is less than upstream asks.
- What is given up, for that issuer only: whatever ends the https connection in front of the issuer can
  read the document, and a debug build's log, which holds the answers, then shows it in the clear. The
  document stays signed by its issuer and bound to the wallet's key.
- Whether the issuer offers encryption is in its metadata, which the wallet takes only signed (above), so
  nobody on the way can take the offer out. Where it is offered with an algorithm the wallet has, the wallet
  still asks for it. An issuer that offers it has to take encrypted requests too (section 8.2): one that
  offers only the answer is refused, with this exception as without.
- In the profile, not a switch in the wallet's settings: it depends on the issuer, and a user has no way to
  judge it. It goes when that issuer's metadata names both `credential_response_encryption` and
  `credential_request_encryption`; when no issuer states it any more, `ResponseEncryptionChoice` goes too.
