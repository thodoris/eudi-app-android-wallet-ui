# 0009. Our identity: art replaced by name, Greek for our screens, upstream's Trust Mark kept

- Status: accepted; "upstream's screens stay English" superseded by [0011](0011-greek-for-upstreams-screens.md)
- Date: 2026-12-13

## Context
Read at upstream's tag 44 (`267e08b`), wallet-core 1.0.0 and ARF v3.0.0.
- The launcher icon: the manifest (`assembly-logic/src/main/AndroidManifest.xml`) names
  `@mipmap/ic_launcher` and `@mipmap/ic_launcher_round`, defined in `resources-logic`; the demo
  flavour's are adaptive icons in `src/demo/res/mipmap-anydpi-v26/`, without a monochrome layer.
  minSdk is 29, so that adaptive icon is the one every phone shows.
- The logos: `ic_logo_icon` (160 x 160 dp, the splash) and `ic_logo_icon_and_text` (161 x 52 dp,
  the headers, its text filled with `?colorOnSurface`), drawn at their own size through
  `AppIcons.LogoIcon` and `AppIcons.LogoIconAndText` (ui-logic).
- Android merges resources by name: the app's flavour source set wins over the app's main and
  over every library. A resource upstream adds later with a qualifier that fits a phone better
  (for example `-night`) still wins on that phone.
- Languages: upstream has English only. Android 13 and later offers an app's languages in "App
  languages" only when the manifest names a locale config. AGP's `generateLocaleConfig` would
  apply to every variant of the app module, upstream's `demo` and `dev` too.
- The Trust Mark: on the first start upstream shows a Trust Mark welcome until a stored flag is
  set (`SplashInteractor.kt`), and the side menu's "About EUDI Wallet" shows it again. Its
  content is upstream's demo resource ("Officially Certified And Trusted EUDI Wallet", fetched
  from `WalletCoreConfig.trustMarkSource`), and its text says the app has been certified. ARF
  v3.0.0 ties the Trust Mark to a certified Wallet Solution
  (`main/06-trust-model.md` §6.5.3.7; annex 2.02, Topic 19, DASH_09 and DASH_09b).

## Decision
1. Our flavour replaces `ic_launcher`, `ic_launcher_round`, `ic_logo_icon` and
   `ic_logo_icon_and_text` by name in `app/src/grnetlab/res`, at upstream's sizes, the launcher
   icon with a monochrome layer and the logo's text filled from the theme. Every other resource
   of ours is named `grnetlab_*`. Until the real logo is settled the art is neutral: simple
   shapes of our own and the outlines of the Roboto font the app already ships (Apache-2.0).
2. Our texts live in the module whose screens use them, translations beside them in
   `values-<lang>`. Our flavour's manifest names `res/xml/grnetlab_locales_config.xml`, which
   lists English and every language we translate. The app's name stays "GRNET Wallet Lab" in
   every language; upstream's screens stay English.
3. Two tests in `app/src/testGrnetlab` are the gate. `IdentityResourcesTest`, on the merged
   app, in light and dark, in English and Greek and at three densities: the icons resolve to
   our layers, the logos to vectors named `grnetlab_logo`, Greek changes our texts, and the
   locale config lists English and every language our sources translate (our manifest names
   it). `IdentitySourcesTest`, on our sources: every translation has every English name with
   the same placeholders; every resource of ours is named `grnetlab_*` unless our flavour
   replaces one of upstream's; upstream still has every resource we replace. Every check
   compares with a value a failed read cannot give. The manifest's, Greek's and the locale
   config's checks compare with exact values of ours; the others are seen failing: the first
   test reads other files to show that each read gives another answer and that the
   configuration decides the file Android picks, and `OurSourcesTest` runs each source check
   on folders made with the mistake it is there for.
4. Upstream's Trust Mark stays as upstream has it, the welcome and "About EUDI Wallet" included
   (the maintainer's decision, 2026-12-13). The README says it is upstream's demo content and
   that this wallet is not certified.

## Consequences
- A port where upstream renames its art, or adds a file that fits a configuration better,
  fails the tests, naming the file Android picks instead of ours; the fix is to rename our file
  or put it in a folder of the same name. If upstream moves its file to another module, that
  module's folder joins the test's list of upstream folders.
- Not seen by the tests: the art itself, a launcher's mask or tint, a resource folder for a
  newer Android than the test runs (Robolectric, SDK 37), qualifiers it does not try
  (orientation, screen width, layout direction), night matching (assumed: no file of ours or
  upstream's has a night qualifier), the name the manifest gives the round icon, a
  new upstream screen that draws another resource, and the "App languages" list itself (the
  test reads our manifest's source; the test library's manifest parser may not read
  `localeConfig`). The phone check sees them: the icon, themed too, the splash and header logos
  in light and dark, and Greek in "App languages".
- In Greek, these stay English: upstream's screens, upstream's line on the switch's PIN screen,
  an error's own message after our text, and the profiles' names (data). Android 10 to 12 has
  no "App languages": Greek shows there only when the phone's language is Greek.
- Logs exported from our flavour keep upstream's tag "EUDI Wallet DEMO-" (business-logic is
  built in its demo variant).
- Under our name and icon, the first start shows upstream's demo Trust Mark and its claim of
  certification, which this lab wallet does not have.

## Alternatives
- Override from a library module of ours: between two libraries with the same name the
  dependency order decides; the app's flavour always wins.
- A test that compares source folders: it passes when a resource upstream adds wins on the
  phone; the merged resources show what Android picks.
- AGP's `generateLocaleConfig`: it would change upstream's `demo` and `dev` variants.
- The Trust Mark: honest texts with a Trust Mark resource of ours (about eight upstream texts
  replaced and watched at each port, and a public host that is not a personal account), or no
  Trust Mark view in our flavour (two wrappers behind upstream's interfaces). Not chosen.

## Update 2026-12-18
The real art replaces the neutral one (I4). The maintainer's design: a wallet holding a lab flask,
with network nodes, in his palette (navy `#0A2E5C`, blue `#0D5EAF`, cyan `#1B8CE5`); the five
EU-like stars of his draft are left out (his decision: at icon size they vanish, and they read as
the EU's emblem). The name stays "GRNET Wallet Lab", in the header's existing Roboto lettering,
and the splash shows the symbol alone, as before. `grnetlab/art/make_logo.py` writes the four
vector drawables and the colour file from one set of shapes, keeps the launcher's symbol within
Android's 66 dp safe circle, and with `--preview` writes an HTML page of the same paths; the
files are changed there, not by hand, and `--check` names any file that differs from what the
shapes give (run by hand: no CI job runs it). The resource tests are unchanged: they check which
files Android picks, not the art, which the phone check sees.

## Update 2026-12-23
The switch no longer opens upstream's PIN screen (ADR-0012), so its English line there is gone.
