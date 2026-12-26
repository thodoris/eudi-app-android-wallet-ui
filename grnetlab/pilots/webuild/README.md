# The WE BUILD profile

The menu, Profile, "WE BUILD": the wallet as a participant of the Large Scale Pilot WE BUILD.
For test identities only. It is data in one module, `webuild-core`; the app puts it in the build in
`app/src/grnetlab/java/gr/grnet/eudiwallet/app/BuildProfiles.kt`. How a profile states its trust:
[ADR-0010](../../docs/adr/0010-a-profile-states-its-whole-trust.md).

| What | Value | Where |
| --- | --- | --- |
| Issuers | WE BUILD's Interoperability Test Bed (ITB), Moldova's test issuer | `WeBuildServers.kt` |
| Wallet provider | GRNET's | `WeBuildServers.kt` |
| Trusted CAs | the 20 on WE BUILD's six lists, and no others | one `...Cas.kt` file for each list |
| Attestation types and their rules | four rules | `WeBuildTrust.kt` |
| PIDs | reusable: the ITB issues one at a time | `WeBuildProfiles.kt` |
| Signing service | upstream's | not stated |

All of this is in the app: a change is a commit, a new build and an update of the app. Nothing can be
changed on the phone. Files named below are in
`webuild-core/src/main/kotlin/gr/grnet/eudiwallet/webuild/`.

## Change or add a server
**A server moves.** Change its line in `WeBuildServers.kt`, and:
- for the wallet provider, the command and the fingerprint below;
- for an issuer, its file in `webuild-core/src/test/resources/issuers/` and the address it is renewed
  from (next section): `WeBuildProfilesTest` fails until the two agree.

The profile keeps its id, so wallets that use it take the new address with the app's update, without a
reset.

| | What happens on a wallet already set up | Check first |
| --- | --- | --- |
| Wallet provider | The next document is issued with the new one. The wallet asks it at each issuance and stores nothing from it; documents stay. | Its certificate is on WE BUILD's list of wallet providers (below). It signs for the wallet's client id, `eudiw-abca` (upstream's; `BuildProfilesConfigTest` holds it), and for the wallet name on the list, "GRNET Wallet", which the test bed compares. |
| Issuer | Documents from the old address stay and can be shown, but the wallet cannot renew them. One still waiting there never arrives. Offers from an issuer that the profile does not list are refused. | Its metadata is signed with an access certificate under one of the five access CAs, and its `credential_issuer` is our line letter by letter; otherwise its documents are missing from "Add document" without a message while the other issuer answers. Its authorization server takes wallet attestations: its metadata names `attest_jwt_client_auth` and, for the attestation and for its proof, the signing algorithms, with the wallet's among them (both issuers: ES256); otherwise issuing fails. That server's metadata also names a `pushed_authorization_request_endpoint`, and the issuer's own a `credential_response_encryption` with a `credential_request_encryption`, or the profile states the exception (next). |

**One issuer more**, after the same checks: its address in `WeBuildServers.kt`, one more entry in the
profile's `issuers` (the order is the one the wallet shows), a rule for each of its types or a place among
those without (next section), and for the tests a file in `issuers/`, a line in `IssuerMetadata.kt` and its
name in the two tests that use those.

**What an issuer may do without** is stated beside its address in `WeBuildProfiles.kt`, for each issuer by
itself. Left out, upstream's strict setting holds. Only for an issuer whose metadata lacks the field, and
taken out again once it is there; `WeBuildProfilesTest` names the same.

| In the profile | The wallet then | For metadata without |
| --- | --- | --- |
| `pushedRequests = PushedRequestsChoice.IfSupported` | sends its request in the browser's address | `pushed_authorization_request_endpoint` (authorization server) |
| `responseEncryption = ResponseEncryptionChoice.IfSupported` | takes the document under https alone | `credential_response_encryption` and `credential_request_encryption` (issuer) |

**A second server beside the first**, for example one wallet provider for WE BUILD and another for a
different list. A profile has one wallet provider, so the second is a second profile: an address in
`WeBuildServers.kt` and, in `WeBuildProfiles.kt`, a copy with its own id and name, added to `ALL`:

```kotlin
val SECOND = WE_BUILD.copy(
    id = ProfileId("webuild-second"),
    name = "WE BUILD, second provider",
    walletProviderHost = WalletProviderHostChoice.Replace(WeBuildServers.SECOND_WALLET_PROVIDER),
)
```

The tests that list the profiles' ids (`WeBuildProfilesTest`, `BuildProfilesTest`) then name it too.
The user moves between the two in the menu, Profile; each keeps its own documents (ADR-0012). An id never
changes afterwards: phones keep it, it names the profile's files, and a wallet whose profile is missing
stops (ADR-0007).

**The wallet provider's certificate** has to be on WE BUILD's list of wallet providers,
`https://tl-api.dev.idunion.info/api/v1/8djrdSZa/etsi/tl.xml`: by its public code, the test bed in trust
mode (see "Limits") refuses the wallet otherwise. This prints the SHA-256 of the one the server publishes:

```bash
curl -s https://demo.eudiw.grnet.gr/wallet-provider/jwks | python3 -I -c 'import json,sys,hashlib,base64; print(hashlib.sha256(base64.b64decode(json.load(sys.stdin)["keys"][0]["x5c"][0])).digest().hex(":").upper())'
```

Expected, as on 2026-12-16:
`5E:FF:92:2F:39:D8:97:89:86:B7:AA:D0:57:17:7F:1D:90:1D:17:E3:19:F7:81:FA:67:D1:68:22:8D:96:41:AC`.
With another one, expect an issuer to refuse the wallet, for a reason the app does not show. No document
has been issued with this profile yet, so none of this is seen in practice.

## Change an attestation's rule
`WeBuildTrust.kt` has one line for each type that the two issuers offer and whose category is known, in
the set of that category, with its format (`SdJwtVc` or `Mdoc`) and its exact name. The category is the one its
[rulebook](https://github.com/webuild-consortium/webuild-attestation-rulebooks-catalog) states, read at
its commit `436b7da`; read the attribute `attestation_legal_category` too, since some rulebooks' headings
say less than their text.

| Types | Their issuer is not on that category's list |
| --- | --- |
| PID; the EU company certificate (PuB-EAA) | the document is refused |
| several categories possible; non-qualified | stored, "Issuer trust not confirmed" |
| no rule | stored, "Issuer verification not performed", whoever signed it |

Types without a rule: the business wallet's owner identification (`uri:eu.ebw.oid.1`), whose rulebook
leaves the category open, and six of the test bed's that have no rulebook: form A2
(`VerifiablePortableDocumentA2SDJWT`), the e-passport, the photo ID, the PCD, the payment wallet
attestation and its test of signature approval.

The wallet stores the answer when a document is issued. A changed rule, or a CA added to or dropped from
the issuers' four lists, counts for new documents only: those already stored keep what they show until
they are issued again. A changed access CA counts at once, for verifiers and for the issuers' metadata.

`webuild-core/src/test/resources/issuers/` has the types that each issuer offered on 2026-12-16, and a
test fails while one has neither a rule nor a place among those without. The files leave out types in a
format that the wallet does not take (one of the test bed's). To renew a file (here the test
bed's; Moldova's address is
`https://wallet.staging.egov.md/.well-known/openid-credential-issuer/sandbox`), save what this prints:

```bash
curl -s -H 'Accept: application/json' https://dev-i4mlab.aegean.gr/.well-known/openid-credential-issuer/rfc-issuer | python3 -I -c 'import json,sys; d=json.load(sys.stdin); print(d["credential_issuer"]); print(*sorted({c["format"]+" "+(c.get("vct") or c["doctype"]) for c in d["credential_configurations_supported"].values() if c["format"] in ("dc+sd-jwt","mso_mdoc")}), sep="\n")'
```

## Renew the CAs
The app does not read the lists; it has a copy of their CAs.

| List | Address: `https://tl-api.dev.idunion.info/api/v1/<id>/etsi/tl.xml` | CAs | List issued |
| --- | --- | --- | --- |
| PID providers | `xPnOSuTc` | 6 | 2026-12-15 |
| Public bodies' attestations (PuB-EAA) | `OsVKoh6j` | 3 | 2026-12-15 |
| Qualified attestations (QEAA) | `4wdwrdSO` | 2 | 2026-12-14 |
| Non-qualified attestations (EAA) | `TwJYLuh0` | 2 | 2026-12-03 |
| Access certificates | `JZbSJAnT` | 5 | 2026-12-15 |
| Registration certificates | `DblnEVuf` | 2 | 2026-12-14 |

The lists' XML signatures were checked on 2026-12-16, and the CAs on them were these. The first CAs to
expire are walt.id's (November 2027) and wallet-connect.eu's (November 2028).

When a participant is missing, or a list has changed:
1. Download the list and check its XML signature with a tool that knows XML signatures. Its signer is the
   first CA in the file here (WE BUILD's own for that list; IDunion's for the EAA list). Another signer
   has to be confirmed with WE BUILD first.
2. From the list take each certificate that is a CA (`CA:TRUE` in
   `openssl x509 -in ca.pem -noout -text`), and the signer. Certificates that are no CA are left out:
   the wallet trusts CAs only.
3. Put each in that list's file as a `CaCertificate`, with its PEM and what
   `openssl x509 -in ca.pem -noout -fingerprint -sha256` prints. A CA on two lists is in both files.
4. Update the dates above. The tests check that each CA can be read, is a CA and has its fingerprint, and
   that the participants' certificates in `webuild-core/src/test/resources/certificates/` lead to the
   right list. If one of those was renewed too, replace its file, and the day in `TestCertificates.kt`
   if it is not valid then. No test knows the list of every other CA: compare those by eye.

## Limits
At the test bed (ITB), by its public code
([nxd-wallet-conformance-backend](https://github.com/NXD-Foundation/nxd-wallet-conformance-backend), read
in December 2026), not yet seen on a phone:
- Documents are issued from a session started at the test bed, not from the wallet's "Add document".
- The session needs `trustFramework=true` (its trust mode) and, for SD-JWT documents, `signatureType=x509`.
  Without them a document comes with a certificate that is on no list, or with none: PIDs and the company
  certificate are refused. The pilot's public
  [test suites](https://github.com/webuild-consortium/wp4-interop-test-bed) did not send the first one on
  2026-12-16.
- With them, it signs every type with its PID certificate: PIDs are verified, the company certificate is
  refused, and the others show "Issuer trust not confirmed", or "Issuer verification not performed" when
  they have no rule. That is right by WE BUILD's lists.

In general:
- Moldova's authorization server offers no pushed authorization requests (PAR): its metadata,
  `https://wallet.staging.egov.md/.well-known/oauth-authorization-server/sandbox`, names no
  `pushed_authorization_request_endpoint` (read 2026-12-25). The ARF asks for them (annex 2.02, ISSU_01:
  OpenID4VCI as HAIP 1.0, section 4, profiles it), and upstream requires them since its tag 45. For
  this one issuer the profile says `PushedRequestsChoice.IfSupported`, so that "Add document" does not stop
  there for this reason. Once that metadata names the endpoint, the wallet uses it by itself; then take the
  exception out of `WeBuildProfiles.kt` and its test.
- Moldova's issuer offers no encrypted answers: its metadata,
  `https://wallet.staging.egov.md/.well-known/openid-credential-issuer/sandbox`, has no
  `credential_response_encryption` and no `credential_request_encryption` (read 2026-12-26), and wallet-core
  insists on them by default. For this one issuer the profile says `ResponseEncryptionChoice.IfSupported`:
  the document then travels under https alone. Take it out once that metadata has both fields; with only the
  first, the wallet refuses the issuer either way. No document has been issued there yet, so what comes after the sign-in is not known.
- A participant whose own certificate is on a list without the CA that issued it is not trusted. Each list
  but the one for non-qualified attestations had one or two of those on 2026-12-16, among them one verifier.
- A verifier whose access certificate leads to none of the five CAs is refused. A nearby reader (NFC,
  Bluetooth) that sends no certificate at all is not: the wallet warns, and the user decides (upstream's
  setting).
- With upstream's setting "Check Registration Certificates" on (it starts off), both issuers are refused:
  neither has a registration certificate.
- A PID under a name that has no rule, for example another country's `urn:eudi:pid:<country>:1`, is
  stored without a check, where the ARF asks to delete what fails one (ISSU_07, ISSU_11b). Its issuer has
  to be one of the two, and the test above notices new names when the files are renewed.
- The ARF asks to delete a document that fails its check (ISSU_11b). PIDs and the company certificate are
  refused; another type with a rule is stored and shown as not confirmed even when its signature is bad,
  because wallet-core gives one answer for this and for an unknown issuer.
- A reusable PID is shown again as it is, so verifiers can recognise the same wallet by it. Moldova's
  issuer offers batches of five, which would avoid that; a profile has one policy for all its issuers.
- Revoked certificates are not noticed, and a CA stays trusted until a new build drops it.
