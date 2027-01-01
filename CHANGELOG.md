# Changelog

## v1.5.0 (2027-01-01)

Rolls in the unpublished `1.4.4` unresponsive-stream retry fix (#33) alongside accessibility and ease-of-use updates (#35, #36).

### Added
- Favorites-Only Mode ("Benim Kanallarım" / "My Channels") with a safe fallback that shows all channels when no favorites are set (#35)
- Audio Boost (`LoudnessEnhancer`, capped at +6 dB) (#35)
- Touch option to auto-play the last watched channel on launch (#35)
- Top-right `⏻ Kapat` button: closes directly from the touch channel list, shows a confirmation dialog on the touch player, and uses a D-pad exit confirmation on TV (#36)
- Large UI Mode ("Büyük Görünüm" / "Large View") for larger text, buttons, and channel card spacing (#36)
- Optional Corner Clock overlay while watching (#36)
- TV remote `1–9` number keys mapped to the first 9 favorite channels (#36)

### Changed
- Calm, human-readable loading, offline, and unavailable status copy (#36)

### Fixed
- Automatic retry for unresponsive stream requests (rolled in from unpublished `1.4.4`, #33)
