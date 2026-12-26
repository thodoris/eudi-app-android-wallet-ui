# Architecture decision records

One file per decision that shapes the code, committed in the same pull request as the code it
describes. Copy [0000-template.md](0000-template.md), take the next number, and add a line below.
An accepted ADR is not rewritten. A later ADR supersedes it, and its status says so; a change
that keeps the decision (a budget set, a consequence seen in practice) is a dated
"Update YYYY-MM-DD" section at its end.

| ADR | Decision | Status |
| --- | --- | --- |
| [0001](0001-rebased-series-with-hooks.md) | Our changes are a rebased series on each upstream release, with a few hooks | accepted |
| [0002](0002-core-and-adapters.md) | Core modules, adapters and screens | accepted |
| [0003](0003-pull-requests-open-and-merge-themselves.md) | Pull requests open and merge themselves; flagged changes are merged by hand | accepted |
| [0004](0004-module-build-rules.md) | Our modules: found by folder, built with upstream's recipe and our plugin | accepted |
| [0005](0005-wallet-core-errors-logged-with-causes.md) | Wallet Core's errors are logged with their causes | accepted |
| [0006](0006-key-protection.md) | Keys go to the TEE when the phone's StrongBox fails a check | accepted |
| [0007](0007-unknown-profile-stops-the-wallet.md) | A stored profile this build does not have stops the wallet | accepted |
| [0008](0008-profile-switch.md) | A profile switch resets the wallet with upstream's reset and restarts the app | profiles as data and the restart: accepted; the switch: superseded by 0012 |
| [0009](0009-our-identity.md) | Our identity: art replaced by name, Greek for our screens, upstream's Trust Mark kept | accepted; "upstream's screens stay English" superseded by 0011 |
| [0010](0010-a-profile-states-its-whole-trust.md) | A profile that changes trust states all of it, as our own types | accepted |
| [0011](0011-greek-for-upstreams-screens.md) | Greek for upstream's screens, from our flavour | accepted |
| [0012](0012-a-wallet-for-each-profile.md) | Each profile keeps its own wallet on the phone, and a switch deletes nothing | accepted |
| [0013](0013-what-each-organisation-received.md) | What each organisation received is computed from upstream's history | accepted; its list of tools is now the side menu's, 0017 |
| [0014](0014-setup-menu-and-language.md) | "Wallet setup" is a menu; the app's language changes there, with a restart | accepted; the menu replaced by 0017 |
| [0015](0015-explain-a-request.md) | A request for data is explained in plain words, and no text says more than the history proves | accepted |
| [0016](0016-demos.md) | A demo is data, and the wallet ticks only what it can check | accepted |
| [0017](0017-menus.md) | The side menu holds what is used, Settings what is set; an item carries its route (H5, H6) | accepted |
| [0018](0018-server-check.md) | The open profile's servers are checked by reading an offer, and nothing is kept | accepted |
| [0019](0019-status-notices.md) | The user is told of a revoked or suspended document where upstream records it | accepted |
