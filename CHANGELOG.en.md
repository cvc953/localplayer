# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/).

## [Unreleased]

## [1.1.7] - 2026-12-14

### Added

- 🎵 The squiggly progress bar now has a circular indicator at the current position, and tapping or dragging it lands exactly where you marked
- 🌐 TTML lyrics show the translation below the original line, read from the translations embedded in the file itself (Apple Music style)
- 🔤 Pronunciation (romanization) of lyrics written in another alphabet appears synchronized word by word as a smaller secondary line, shown only when it differs from the original

### Changed

- ⚡ Synced lyrics are drawn without recomposing the whole screen on every frame: syllable progress only invalidates the text drawing, so the player does less work and the lyrics respond faster

### Fixed

- 🐛 Lyric lines sung at the same time (duets or choruses) now highlight each at its own moment: the fill no longer depends on which line is active
- 🐛 TTML lyrics with one block per voice no longer show lines out of order: they are sorted by timestamp before being displayed
- 🐛 The app no longer crashes when a media button (Bluetooth or headset) is pressed while the app is closed: a broadcast receiver that only the system used in that case and that had no associated service was removed
- 🐛 Short songs appear in the library again: the 30-second minimum duration filter was removed from the scan, which had applied it again even though it had been deleted before
- 🐛 The app no longer crashes on Android 12 or lower when opening an album, artist, genre, or playlist: decoding the navigation parameters used a Java API only available from Android 13
- 🐛 The widget no longer crashes on Android 7.0 and 7.1 when refreshing or tapping a control: the service intent is now created with the API available on that version

## [1.1.6] - 2026-11-18

### Fixed

- 🐛 F-Droid detects updates again: the APK version is now written as a literal value its checker can read, instead of an expression it cannot evaluate
- 🐛 Dragging in the play queue changes the actual order of the following songs again: the new order now reaches the player, not just the displayed list

## [1.1.5] - 2026-11-09

### Added

- 🛡️ Crash reporting: when the app closes due to an uncaught exception, it saves the details and shows them on the next launch with a copy option, so the problem can be reported without developer tools
- 🔍 Static analysis with CodeQL on every pull request and every push to `master`, to catch security issues before merging

### Fixed

- 🐛 The library no longer ends up empty when the system returns null columns while reading storage: each row is processed independently, the query tries every available volume, and a failed scan keeps the previous library instead of wiping it (issue #59)
- 🐛 Updates are detected on F-Droid again: the APK version is now derived from the git tag when the build does not receive the `appVersionName` property, instead of falling back to a stale fixed value
- 🐛 The About tab shows the actual installed version instead of a hardcoded number

## [1.1.4] - 2026-10-29

### Fixed

- 🐛 Lyrics from TTML files with bare-second timestamps (`20.333` instead of `0:20.333`) are no longer frozen: the parser read them as zero, so the view stayed on the last affected line until the first fully formed timestamp

## [1.1.3] - 2026-10-26

### Fixed

- 🐛 Songs on an SD card are now detected correctly: the app only queried the internal storage volume, so folders configured on an SD card returned an empty library and a wrong song count in Settings
- 🐛 Removed the brief audio cut when the Activity is recreated while music is playing (it occurred with shuffle enabled: the queue was re-randomized and the player restarted)

### Changed

- 🔒 Reduced app permissions from 8 to 4: removed `ACCESS_NETWORK_STATE`, `WAKE_LOCK` and `RECEIVE_BOOT_COMPLETED`, which were added by an unused dependency. The app no longer declares network permissions

## [1.1.2] - 2026-10-02

### Added

- 🎵 Player widget with playback controls, current song, and album art
- ⏱️ Sleep timer to stop playback automatically
- ↕️ Configurable navigation tab reordering
- 📂 Open audio files from file managers
- 🎛️ New "Icon only" play/pause button style
- 🧠 Memory-aware album art loading with caching and downsampling
- 🔄 Real-time library synchronization: added, removed or edited songs appear immediately in Songs, Albums, Artists, Genres and Playlists, with no app restart or manual refresh
- 👁️ MediaStore change detection while the app is open (debounced) plus automatic validation when returning to the foreground (covers files copied over USB/MTP)

### Changed

- 🗂️ The library is now a single reactive source of truth shared by every category (each screen used to keep its own copy)
- 💾 The song cache is validated against MediaStore before being used (library signature) and now keeps sample rate, MIME type and modification date
- ⏱️ Uniform minimum-duration filter (30 s): first scan, automatic refresh and manual refresh return the same song set (tracks shorter than 30 s are no longer listed)
- 🔕 Background refreshes no longer show the full-screen scanning indicator

### Fixed

- 🐛 Songs from folders removed in Settings disappear from the library (the cache was not invalidated before)
- 🐛 Audio info (sample rate and MIME type) is no longer lost when the cache is reloaded
- 🧹 Removed the duplicated library observer and rescan logic in `MainViewModel`

### Acknowledgments

- 🙏 Thanks to [RGBearMD](https://github.com/RGBearMD) for sponsoring the project
- 🙏 Thanks to [LuisL16-ui](https://github.com/LuisL16-ui) for contributing through a pull request

## [1.1.0]

### Added

- ✏️ Edit song metadata and cover art (title, artist, album, genre, year, track, disc, image) from the player screen
- ✏️ Edit full album metadata and cover art from the album detail screen
- 🏷️ New Genres tab with configurable view and genre detail screen
- 🎨 Custom accent color picker with hex code input
- ⚙️ Settings and About menu in Albums, Artists, and Playlists screens
- 🔤 New sort options: Artist Z-A and Recently Added
- 🔗 TimeLyr link in synchronized lyrics
- ❌ Delete songs
- 🎤 Instrumental track detection in lyrics

### Changed

- 🔄 Navigation tabs are now configurable (show/hide each tab from Settings)
- 🔀 Shuffle and sequential play buttons now operate on the current screen (Albums, Playlists, Genres) instead of the whole library
- 🎨 Cleaned up debug logs to reduce battery usage

### Fixed

- 🔋 Reduced battery drain — fixed progress polling, coroutine leaks, and duplicate observers
- 📋 Fixed drag-to-reorder conflict with multi-song selection in playlist detail
- 🐛 Fixed color picker not applying custom hex value
- 🔄 Fixed null GENRE column handling in all scan methods
- 🗑️ Fixed song deletion on Android 11+ (scoped storage)
- 🖼️ Fixed cover art editing on Android 11+ (scoped storage)
- 📝 Fixed plain text lyrics detection (no longer shown as synced lyrics)
- 🧹 Removed non-existent skin system references from changelogs

## [1.0.11]

### Changed

- 🔎 Migrated list search bars to native Material2 SearchBar (with keyboard auto-open)
- 🧩 Extracted and reused multi-song selection component across detail screens
- 🏁 Added a new Settings option to choose the default startup tab (Songs/Albums/Artists/Playlists)
- 🎛️ Updated interface defaults: squiggly progress bar, rounded album art, and Material2 buttons

### Fixed

- 🐛 Fixed manual queue reorder while shuffle is enabled (no more unwanted reshuffle)
- 🐛 Edge-to-edge fixes for bottom nav and mini player with both gesture and 2-button navigation

## [1.0.10]

### Added

- 🔄 Song reordering in playlists via drag-to-reorder
- 🔊 Sample rate and MIME type display in song info
- 🎛️ Player customization options: progress bar styles (classic, linear, squiggly) and play button styles
- 🖼️ Custom image support for playlists (image URI)
- 📸 Additional phone screenshots for Play Store metadata

### Changed

- ♻️ LyricScreen full refactor for better maintainability
- ⚙️ Settings screen expanded with new customization options

### Fixed

- 🐛 Various UI interaction fixes in album and playlist headers

## [1.0.9]

### Added

- 📱 PlayerScreen tablet adaptation: responsive landscape/portrait layout
- 🖼️ In landscape: album art on the left, controls on the right
- 📏 BottomSheetScaffold now fills full width on tablets (sheetMaxWidth)
- 🔍 Tablet detection with scaling of fonts, buttons, and spacing

### Changed

- 📐 Landscape threshold reduced from >1.6 to >1.5 to detect 1280x800 tablets
- 🔘 Button sizing based on minOf(width, height) instead of screenWidth
- 🎨 Font and spacing adjustments in SongTitleSection and PlayerControls for tablets

### Fixed

- 🐛 Playlists with multi-word names not showing songs (URL decoding in navigation)

## [1.0.8]

### Added

- 🌐 Full localization in Spanish, English, and Italian across the app
- 🗣️ Global language preference management applied from MainActivity and SettingsScreen
- 📂 Storage permission flow and folder selection adapted for i18n
- 🖼️ Updated screenshots for the published English variants
- 📋 Expanded queue operations to add all tracks without duplicates and preserve next-up playback

### Changed

- ⚙️ Refactored MainActivity, SettingsScreen, and several core screens to support i18n
- 🎨 Cleaned up hardcoded strings in albums, artists, playlists, lyrics, equalizer, and detail screens
- 📱 Navigation and UI component adjustments for a consistent experience across languages

### Fixed

- 🐛 Remaining toasts, song counters, and action labels localized
- 🐛 Duplicates prevented when playing the next song in the queue

### Technical

- Implemented `LocaleUtil` and language persistence in `AppPrefs`
- Improved queue logic tests in `PlaybackQueueLogicTest`

## [1.0.7] - 2026-05-03

### Added

- 🇪🇸🇺🇸 Full localization in English and Spanish with metadata and images
- 📲 Updated app icons for English and Spanish
- 🍞 Toast notifications for queue actions in Albums, Artists, Playlists, and MusicScreen
- 👆 Swipe-left action in DraggableSwipeRow to add songs to the end of the queue
- 📂 Improved MusicScreen, PlaylistsScreen, PlaylistDetailScreen, and SettingsScreen
- 📋 Fastlane moved to the repository root for compatibility with F-Droid maintainers

### Changed

- ⚙️ Refactored MusicScreen and PlaylistsScreen with advanced functionality
- 🎨 Improved screen UI with additional features

### Fixed

- 🐛 Dependency metadata inclusion disabled in APK and bundle
- 🐛 Updated toast messages for consistent queue insertion
- 🐛 Optimized progress updates and lyrics position synchronization
- 🐛 Adjusted drag gesture animation duration
- 🐛 Fixed inactive lyric color opacity
- 🐛 Fixed toast message rendering on ArtistDetailScreen
- 🐛 Fixed a bug that caused Japanese lyrics to collapse into each other

### Technical

- 🏗️ Dedicated ViewModels for enhanced screen functionality

## [1.0.5] - 2026-03-25

### Added

- 🎨 Dynamic accent color selection in the settings screen
- 📱 Play Store screenshots for the app (album, library, lyrics, player) in English and Spanish
- 📄 Fastlane metadata for Play Store publishing (EN and ES)

### Changed

- 🎨 Refactored theme handling to support custom accent colors
- 💾 Persisted the selected accent color in preferences

### Fixed

- 🐛 TTML parser treated multiple words separated by `-` as a single word

### Technical

- Openspec documentation for bottom-sheet integration (planning)

## [1.0.4] - 2026-03-23

### Added

- 🎵 TTML lyric support (syllables, word-by-word sync, dot animations for instrumental gaps)
- 🎛️ Built-in equalizer with user preset management and state persistence
- 📂 Music folder management through FolderViewModel
- 🎤 Secondary vocal support in synchronized lyrics
- 🔤 Alphabet scroller in albums, artists, and songs screens
- 🎨 Player and lyric colors based on background luminance
- ⚙️ Dynamic colors toggle in the settings screen
- 🔄 Library auto-scan with debounce to avoid unnecessary rescans
- 💿 Songs loaded grouped by album and artist (AlbumViewModel)
- ▶️ Direct playback by artist (playArtist)
- 🔁 Repeat mode synchronized between PlayerController and PlaybackViewModel
- 🔊 Audio focus handling in the player
- 📋 Persisted playlist sorting preferences
- 📦 Export and import playlists to and from JSON files
- ➕ Create new playlists and add songs from the player dialog
- ⭐ Favorites functionality for songs
- 🔍 Dropdown menus in albums and artists for playback options
- 🎵 Track number and disc number in the song data model

### Changed

- 🧭 Navigation architecture refactored to Navigation Compose
- 🖥️ Player UI completely redesigned
- 📊 Playback logic delegated to PlaybackViewModel for cleaner architecture
- 🎛️ Equalizer refactored into a dedicated EqualizerViewModel
- 🎨 Theme system improved with ExtendedColors and consistent color handling
- ⚙️ Settings screen refactored with equalizer and dynamic color toggles
- 🎯 Song list drag handling improved for better responsiveness
- 📱 Status bar handling refactored in MainActivity

### Fixed

- 🐛 Gap duration calculation in the lyric dot animation
- 🐛 Kotlin compilation errors and UI responsiveness improvements
- 🐛 Aspect ratio handling on the player screen
- 🐛 Lyrics scroll not centering correctly on the current position
- 🐛 Equalizer initialization when audio session changes
- 🐛 Album name normalization for better matching

### Removed

- 🗑️ Unused Firebase Crashlytics and ExoPlayer dependencies
- 🗑️ Commented-out code and unnecessary Spacer components

### Technical

- Dedicated ViewModels: Artist, Equalizer, Folder, Lyrics, Playback, Player, Playlist, Settings
- TTML parser with continuous syllable support and line-join handling
- Library auto-scan in ViewModels with debounce
- Automated changelog extraction in GitHub Actions workflow

## [1.0.0] - 2026-01-25

### Added

- 🎵 Local music playback
- 📝 Synchronized lyrics support (LRC format)
- 📋 Playback queue management with reordering
- 🔍 Search by title and artist
- 🔀 Shuffle mode
- 🔁 Repeat modes (one song, all songs)
- 📊 Audio format and bitrate display
- 🔄 Automatic detection of new songs
- 🎨 Modern Material Design 3 UI
- 📱 Notification and lock-screen controls
- 🎯 Miniplayer for quick control
- 📂 Song sorting (A-Z, Z-A, by artist)
- ℹ️ About screen with app information
- 🔄 Manual library refresh
- 📱 Support for Android 7.0 (API 24)

### Technical

- MVVM architecture
- Jetpack Compose for UI
- Kotlin Coroutines for asynchronous operations
- ContentObserver for library change detection
- JSON cache for fast loading
- MediaSession for system multimedia controls

---

## Changelog Format

### Change Types

- `Added` for new features
- `Changed` for changes in existing functionality
- `Deprecated` for soon-to-be removed features
- `Removed` for removed features
- `Fixed` for bug fixes
- `Security` for vulnerability fixes

[Unreleased]: https://github.com/cvc953/localplayer/compare/v1.1.7...HEAD
[1.1.7]: https://github.com/cvc953/localplayer/compare/v1.1.6...v1.1.7
[1.1.6]: https://github.com/cvc953/localplayer/compare/v1.1.5...v1.1.6
[1.1.5]: https://github.com/cvc953/localplayer/compare/v1.1.4...v1.1.5
[1.1.0]: https://github.com/cvc953/localplayer/compare/v1.0.11...v1.1.0
[1.0.11]: https://github.com/cvc953/localplayer/compare/v1.0.10...v1.0.11
[1.0.7]: https://github.com/cvc953/localplayer/compare/v1.0.5...v1.0.7
[1.0.5]: https://github.com/cvc953/localplayer/compare/v1.0.4...v1.0.5
[1.0.4]: https://github.com/cvc953/localplayer/compare/v1.0.0...v1.0.4
[1.0.0]: https://github.com/cvc953/localplayer/releases/tag/v1.0.0
