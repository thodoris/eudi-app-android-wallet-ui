# 0015. A request for data is explained in plain words, from the history

- Status: accepted
- Date: 2026-12-24

## Context
- Upstream's details of a transaction list facts: a status, names of data, an identifier. They do not say what they
  mean for the user: what was not sent, or what the organisation can do now.
- Read in wallet-core 1.0.0, and again in 2.0.0 (`PresentationLogBuilder`, `PresentationLogListener`):
  - A request is recorded when it arrives, with the data the wallet had of it. So the history also has one that the
    user refused, and one that upstream blocks after that (an untrusted reader in person, a signature it cannot show,
    revoked documents), all without data sent and alike. One for which the wallet had nothing is there without data.
  - A request that wallet-core refuses at once, as from an untrusted party online, is not recorded.
  - "Claims requested" are those the wallet had. The rest of the request is not recorded.
  - "Claims presented" are read from the answer itself, without the technical ones of an SD-JWT VC.
  - An entry is completed when the answer left the wallet. If recording the answer fails, it can be completed and have
    no claims presented.
  - A refusal of an OpenID4VP request, one that came by link or QR code, is sent to the verifier (`declineRequest`,
    since upstream's tag 45); a website that asked through Android is not told this way. Upstream ends the session
    first, so the entry stays not completed, without claims presented, like any other refusal.
  - An entry with claims presented and not completed had an error, was stopped, or lost its last event.
  - The type recorded for a requested document is the first one the request names, not always the one sent.
- ARF v3.0.0: the wallet shows data only after the user approves (annex 2, RPA_07), and the log keeps no values
  (DASH_03a).

## Decision
- **After the event, from the history** (`RequestHistory`), like ADR-0013: computed at each reading, nothing stored.
- **"Explain what just happened"** opens on the newest request in the history; a list has all in the history, refused ones too.
- **No text says more than the history proves.** `Outcome` has four values: sent, possibly received (data, and not
  completed), nothing sent, and not recorded. The texts name the history as their source where it can be incomplete.
  They do not say which reason stopped a request, only the possible ones, nor that the user approved a signature. A
  note says what the history does not have. Data counts as sent if any document sent it, a part of it or the whole it
  belongs to.
- **Who asked** has the three levels of ADR-0013, and "Could it recognise you again?" its rule, for this request alone.
- **Presentations only.** Issuing, deleting and signing with a service are in upstream's details.
- **For a screen reader:** whole sentences, and the section titles are headings.
- The modules `known-data-*` have both sets of screens: one adapter reads the history as requests, and a sharing is a
  request that sent data.

## Consequences
- No hook, no upstream binding replaced, no library and no storage.
- A second document with the same data that was offered and not used is not mentioned.
- An intermediary and the reason upstream recorded for a failure are only in upstream's details, one tap away.

## Alternatives
- **During the request, or a button on the success screen.** Upstream's screens, so a hook.
- **A button that reads aloud.** Android's speech engine may work online, and the text says who received which data. The
  phone's own screen reader is the user's choice.
- **The answer's result alone** ("completed" means sent). Wrong for data sent before an error.
