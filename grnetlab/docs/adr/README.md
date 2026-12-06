# Architecture decision records

One file per decision that shapes the code, committed in the same pull request as the code it
describes. Copy [0000-template.md](0000-template.md), take the next number, and add a line below.
An ADR is never rewritten after it is accepted: a later ADR supersedes it, and its status says so.

| ADR | Decision | Status |
| --- | --- | --- |
| [0001](0001-rebased-series-with-hooks.md) | Our changes are a rebased series on each upstream release, with a few hooks | accepted |
| [0002](0002-core-and-adapters.md) | Core modules, adapters and screens | accepted |
| [0003](0003-pull-requests-open-and-merge-themselves.md) | Pull requests open and merge themselves; flagged changes are merged by hand | accepted |
