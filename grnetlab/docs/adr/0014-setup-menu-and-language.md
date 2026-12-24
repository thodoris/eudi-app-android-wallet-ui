# 0014. "Wallet setup" is a menu, and the app's language changes there

- Status: accepted; its menu is replaced by [ADR-0017](0017-menus.md) (2026-12-24): the language, the restart and the log stand
- Date: 2026-12-24

## Context
- The setup screen held the profiles, a list of tools and the card "About this wallet", and every
  new tool makes it longer. "Retrieve logs" was in upstream's Settings, away from the card that
  explains what the wallet uses.
- Hook H5 gives us one entry in upstream's Settings, with one route (`getVariantSetupRoute`).
- Our flavour offers English and Greek (ADR-0009, ADR-0011), but only Android's own settings could
  change them.
- Read in Android's source (2026-12-24): from Android 13 on, `LocaleManager` lets an app read and set its
  own language, without a library or a permission. The system has stored it when the call returns, and
  gives it to every later process of the app (`LocaleManagerService`, `PackageConfigPersister`).
  Android then makes the open activity again.
- Read at upstream's tag 44: many texts are read once into view models, which outlive that
  activity (`SettingsViewModel.setInitialState`, `OncePerViewModelEffect`). Parts of the open
  screens would stay in the old language.

## Decision
- **A menu** (`GRNETLAB_SETUP`) with a screen for each subject: the profiles, the language, and the
  diagnostics. This build's tools (ADR-0013) stay between them, in sections that the app's wiring
  names (`BuildTools.kt`), now one, "My data". Hook H5 is unchanged.
- **The log moves to the diagnostics screen.** `VariantSettingsInteractor` leaves upstream's item
  out. A card that cannot be read shows its error in its own place, so the log, which explains it,
  stays in reach.
- **The language is Android's own setting for the app**, not one of ours: `AppLanguage` in
  `:grnetlab-upstream-adapter` reads and writes it. The choices are the languages of the app's locale
  config, so a new translation joins by itself, and the phone's language.
- **A change restarts the app**, as a profile switch does. Both end with `CleanRestart`, which first
  waits up to 5 s for a renewal of a document that is running. The app starts locked. Nothing is
  deleted.
- **Before Android 13** there is no such setting, and the menu has no row for it.

## Consequences
- No new hook, library, permission or storage of ours. No further upstream binding is replaced.
- The language is shared by all profiles, as Android keeps one for the app.
- A change made in Android's settings while the app is open does not restart it, so open screens
  can stay partly in the old language until the next start, as before.
- The test library does not read the app's locale config from the manifest. `IdentityResourcesTest`
  checks the config's content, `AndroidAppLocalesTest` the setting; that the menu offers both
  languages is seen on the phone.

## Alternatives
- **AppCompat's per-app languages**, which also cover Android 10 to 12: they need an
  `AppCompatActivity`, and upstream's is a `FragmentActivity`; and a new library.
- **No restart:** screens in two languages at once.
- **Clearing the open screens and going to the login, in the same process:** it would need a hold on
  upstream's navigation, for what the switch's restart already does and leaves nothing behind.
- **A second hook for more entries in Settings:** more to carry at every port for what a menu gives.
