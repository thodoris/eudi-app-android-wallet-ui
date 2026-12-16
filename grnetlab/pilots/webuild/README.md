# The WE BUILD profile

Settings, "Wallet setup", "WE BUILD": the wallet as a participant of the Large Scale Pilot WE BUILD.
For test identities only. It is data in one module, `webuild-core`; the app puts it in the build in
`app/src/grnetlab/java/gr/grnet/eudiwallet/app/BuildProfiles.kt`. How a profile states its trust:
[ADR-0010](../../docs/adr/0010-a-profile-states-its-whole-trust.md).

| What | Value | Where |
| --- | --- | --- |
| Issuers | WE BUILD's Interoperability Test Bed (ITB), Moldova's test issuer | `WeBuildServers.kt` |
| Wallet provider | GRNET's, `https://demo.eudiw.grnet.gr/wallet-provider` | `WeBuildServers.kt` |
| Trusted CAs | the 20 on WE BUILD's six lists, and nobody else | one `...Cas.kt` file for each list |
| Attestation types and their rules | four rules | `WeBuildTrust.kt` |
| PIDs | reusable: the ITB issues one at a time | `WeBuildProfiles.kt` |
| Signing service | upstream's | not stated |

All of this is in the app: a change is a commit, a new build and an update of the app. Nothing can be
changed on the phone. Files named below are in
`webuild-core/src/main/kotlin/gr/grnet/eudiwallet/webuild/`.

## Change or add a server
**A server moves.** Change its line in `WeBuildServers.kt`. The profile keeps its id, so wallets that
use it take the new address with the app's update, without a reset:
- The wallet provider: the next document is issued with the new one. The wallet asks it at each
  issuance and stores nothing from it; its documents stay. Check first that the new server sends a
  certificate that is on WE BUILD's list of wallet providers (below), and that it signs for the
  wallet's client id, `eudiw-abca` (upstream's; `BuildProfilesConfigTest` holds it).
- An issuer: documents from the old address stay and can be shown, but the wallet cannot renew them,
  and refuses offers from an issuer that the profile does not list.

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
The user moves between the two in "Wallet setup", which resets the wallet. An id never changes
afterwards: phones keep it, and a wallet whose profile is missing stops (ADR-0007). An issuer more is
not a second profile: add it to the profile's `issuers`, in the order the wallet shows them.

**The wallet provider's certificate.** WE BUILD's issuers accept the wallet while the certificate that
the wallet provider sends is on WE BUILD's list of wallet providers,
`https://tl-api.dev.idunion.info/api/v1/8djrdSZa/etsi/tl.xml`. This prints its SHA-256:

```bash
curl -s https://demo.eudiw.grnet.gr/wallet-provider/jwks | python3 -I -c 'import json,sys,hashlib,base64; print(hashlib.sha256(base64.b64decode(json.load(sys.stdin)["keys"][0]["x5c"][0])).digest().hex(":").upper())'
```

Expected, as on 2026-12-16:
`5E:FF:92:2F:39:D8:97:89:86:B7:AA:D0:57:17:7F:1D:90:1D:17:E3:19:F7:81:FA:67:D1:68:22:8D:96:41:AC`.
With another one, issuing fails at the issuer; the app cannot see why.

## Change an attestation's rule
A type is one line in `WeBuildTrust.kt`, in the set of its category, with its format (`SdJwtVc` or
`Mdoc`) and its exact name. The category is the one its
[rulebook](https://github.com/webuild-consortium/webuild-attestation-rulebooks-catalog) states; the
types here were read at its commit `436b7da` and from the two issuers' metadata on 2026-12-16.

| Category | Its issuer is not on that category's list |
| --- | --- |
| PID; the EU company certificate (PuB-EAA) | the document is refused |
| several categories possible; non-qualified | stored, shown as not confirmed |
| no rule, for example the business wallet's owner identification (`uri:eu.ebw.oid.1`) | stored, shown as not checked |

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
1. Download the list and check its XML signature. Its signer is WE BUILD's own CA for that list, the
   first in the file here; another signer has to be confirmed with WE BUILD first.
2. From the list take each certificate that is a CA (`CA:TRUE` in
   `openssl x509 -in ca.pem -noout -text`), and the signer. Certificates that are no CA are left out:
   the wallet trusts CAs only.
3. Put each in that list's file as a `CaCertificate`, with its PEM and what
   `openssl x509 -in ca.pem -noout -fingerprint -sha256` prints. A CA on two lists is in both files.
4. Update the dates above. The tests check that each can be read, is a CA and has its fingerprint,
   and that the ITB's certificates (`src/test/resources/certificates/`) lead to the right list.

## Limits
- A participant whose own certificate is on a list, without a CA of it, is not trusted.
- Revoked certificates are not noticed, and a CA stays trusted until a new build drops it.
- With upstream's setting "Check Registration Certificates" on (it starts off), both issuers are
  refused: neither has a registration certificate.
- A verifier whose access certificate leads to none of the five CAs is refused.
- A reusable PID is shown again as it is, so verifiers can recognise the same wallet by it.
- A non-qualified attestation whose signature fails under a listed CA is stored and shown as not
  confirmed, where the ARF asks to delete it: wallet-core gives one answer for both cases.
