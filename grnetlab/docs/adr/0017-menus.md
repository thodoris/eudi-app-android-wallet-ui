# 0017. The side menu holds what is used, Settings what is set

- Status: accepted (replaces the menu of ADR-0014; its language, restart and log decisions stand)
- Date: 2026-12-24

## Context
- Upstream's side menu had three items, and everything of ours was in Settings, behind "Wallet
  setup". Upstream's own Settings also mixes settings with switches for tests, the log and the
  changelog. What a presenter opens most was three taps away, among things that are not settings.
- The maintainer's limits: what is used most first, and at most five or six entries in a menu, so
  that a menu stays short on a small screen.
- Hook H5 gave one entry with one route. The side menu had no hook.
- Upstream changes these screens often: 2 to 13 times per file in the last 12 months.

## Decision
- **The side menu:** Profile (with the open profile's name), "Explain what just happened", "What
  they know about me", Demos; a stronger line; Settings, "About EUDI Wallet".
- **Settings:** Change PIN, biometrics, Notifications (since 2026-12-26, ADR-0019), Language, Advanced, Reset wallet. Where Android keeps no
  language per app (before Android 13) there is no Language.
- **Advanced** (`GRNETLAB_ADVANCED`): upstream's switches for registration certificates, for requests
  from apps and websites and for the batch counter, then Diagnostics, which has the log. The switches
  are upstream's own rows and changes, made through upstream's interactor.
- **About EUDI Wallet** (`GRNETLAB_ABOUT`): the way to upstream's page of the Trust Mark, unchanged,
  and upstream's changelog.
- **The hooks carry a route, not our menus.** An item of either menu may have a `route`; upstream's
  code opens it. H5 changes to that, and H6 does the same for the side menu, with `endsGroup` for
  the stronger line. Which items there are, their order and texts are in our two wrappers
  (`VariantDashboardInteractor`, `VariantSettingsInteractor`), so a new entry needs no upstream line. The
  hooks' lines sit where upstream does not add its own, not at the end of its lists.
- **An update of upstream's shows, and is noticed.** The wrappers move or leave out the items they
  know by kind and pass every other through, so a new item of upstream's appears where upstream puts
  it. A test of each wrapper lists the kinds that were given a place, and fails at the port that adds
  one, so that its place is chosen. Our wrappers let Koin find what upstream's functions take, so a
  new dependency there changes nothing here.
- **The seventh entry** of the side menu joins an existing screen or replaces an entry; the list is
  in `BuildTools.kt`.

## Consequences
- One more hook, in three files: 12 lines at most. H5 has 6 at most, before 7, and leaves
  `SettingsInteractor`; it adds one line to `SettingsScreen`. Both are "ours only" now: a route on an
  item can still be offered upstream.
- One more upstream binding is replaced, `DashboardInteractor`.
- "Wallet setup" (`GRNETLAB_SETUP`) is gone. The profiles and the diagnostics keep their screens.
- After Change PIN the wallet goes to its home screen, as before, and not back to Settings.
- Upstream's Settings says that the registration check needs a restart in a message after the
  change; on Advanced the row always says it.
- That a tap sends the route is one line in each of two upstream screens. A test draws Settings and
  taps a row; the side menu's screen is internal to upstream's module, so there the guard and the
  port keep the line and the phone shows that it works.
- Two routes and three switches repeat what upstream's view models do on a tap. `UpstreamTapsTest`
  asks those view models, so an update that changes a tap (upstream put a PIN check before the
  biometrics switch on 2026-10-29) fails there and does not pass unseen.
- By their sizes, the six entries fit a phone 800 dp tall; on one of 640 dp the menu scrolls to
  Settings.
- The Language row is read when Settings opens. After a change in Android's own settings while
  Settings is open, it shows the old language until Settings is opened again (ADR-0014).
- Upstream draws a row's icon in one colour, so a drawing with a filled background becomes a block:
  our items take only icons of one colour. `MenuIconsTest` checks those in the side menu and Settings.

## Alternatives
- **Only our own order inside "Wallet setup":** what is used most stays three taps away.
- **Our own side menu and Settings screens instead of upstream's:** no hook lines there, but we would
  carry copies of screens that upstream changes often, and miss its changes.
- **One hook method per entry**, as H5 had: more upstream lines with every entry.
- **All in Settings, in sections:** nine rows or more, and what is not a setting stays there.
