# 0018. The open profile's servers are checked by reading an offer, and nothing is kept

- Status: accepted
- Date: 2026-12-26

## Context
- Before a demo nobody knows whether the pilot's servers answer and still fit the wallet. Moldova's test issuer stopped "Add
  document" twice, for lack of pushed requests and of encrypted answers, each time with a general error.
- The check must need no cleanup when a profile changes or goes (the maintainer's condition).
- Read in wallet-core 2.0.0 and openid4vci 1.0.1: reading a credential offer (`OpenId4VciManager.resolveDocumentOffer`) checks the
  issuer's signed data against the configuration's CAs, its sign-in server, encryption and DPoP. It makes no key and writes nothing.
  Pushed requests (`AuthorizationEndpointClient`) and the wallet's attestation (`Issuer.kt`,
  `ensureSupportedByAuthorizationServer`) are checked only when a document is requested.
- An issuer that is not trusted and a list of trusted CAs that could not be downloaded give the same answer
  (`EtsiCertificateChainTrust`).

## Decision
- **"Check" stands on the open profile's row in the list of profiles**, and its answers open under it. It has no screen of its own
  and runs only when tapped. Every profile has it once it is open.
- **It reads the configuration the wallet runs with and has no list of its own.** No code, text or test of it names a pilot's
  profile or a server.
- **For each issuer the wallet reads an offer that it writes itself** (`readOwnOffer`), as if its QR code had been scanned, for the
  first document type the issuer names. The two later rules are read from the same data (`misfitWith`); the registration
  certificate is judged by upstream's own rule, when the user has turned that check on.
- **The wallet provider** is asked for one attestation, for a key in memory.
- **It keeps nothing**: no result, key, history entry or file. wallet-core writes its usual log lines, and its usual cache of
  downloaded trusted lists.
- **It never says "ready".** An issuer "fits"; what is not checked stands under the answers. An error it does not know is "could not
  finish", never good and never a misfit.

## Consequences
- A changed, added or removed profile needs no edit in the check (`BuildProfilesServerCheckTest`).
- Our copies of two library rules can fall behind: `LibraryRulesTest` holds them against openid4vci. wallet-core's own half of the
  attestation rule (`SecureAreaWalletKeyManager`) is internal, so a server without ES256 is "could not finish". A check
  that a later version applies only after the offer is read would not show, until it is added here.
- An issuer whose address answers with an ordinary page, such as "back soon", "does not fit": wallet-core does not tell it from one
  that signs nothing.
- It cannot see whether the issuer trusts the wallet provider, whether it issues only from its own page (both WE BUILD issuers do),
  or what comes after the sign-in. It does not ask verifiers or the signing service.
- No hook, no upstream binding replaced, no new library.
- To take it out: `:grnetlab-server-check-adapter`, its line in `GrnetlabContribution`, `BuildProfilesServerCheckTest`; in
  `:grnetlab-setup-feature` `ServerTexts`, `ServerAnswers`, `ServerUi`, `ChoiceRow`'s `action`, the texts `grnetlab_check*` and
  what `grnetlab_setup_profiles_note` and `_explanation` say of it; its watched file and its lines in ARCHITECTURE and the
  README. The compiler finds the rest. Nothing is left on phones.

## Alternatives
- **A real request that stops before the sign-in page.** It checks more, as the issuer would judge the attestation. But it leaves a
  key for each issuer on the phone, also after the profile is gone, and an unfinished request at the issuer.
- **A command on the computer.** It runs without the phone, but needs the profile's exceptions and CAs and the library's rules a
  second time, kept in step by hand.
- **Checking a profile that is not open.** wallet-core takes a wallet's trust from the configuration it was built with, so it needs
  a second wallet beside the open one.
- **A core module** for the answers. What decides here is wallet-core's own types; the core would hold one list of answers
  (ADR-0002, step 2, lets such code stay in the adapter).
