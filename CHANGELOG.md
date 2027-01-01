# Changelog

## [1.0.0] - 2026-12-30

### Added
- Offline Tehran map (z10-z14) in four variants: light, medium, full, nomap
- Station search with AutoComplete
- Station card with routes, ETA, timetable, facilities, POI
- Full routing with colored polylines and station markers
- Favorites (stations + routes + history)
- Day/night mode
- GPS location + compass
- Timetable fallback (371 routes, 1103 rows)
- USSD fallback (`*137*22#`) for ETA
- Menu button (⋮) for devices without hardware MENU key

### Known limitations
- On Android 2.3 (API 10), live ETA is unavailable because the server requires TLS 1.2+ and API 10 only supports TLS 1.0
- Live ETA works on Android 4.1+ (API 16+)