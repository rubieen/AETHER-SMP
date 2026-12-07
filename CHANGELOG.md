# Changelog – AETHER SMP

## [1.1.0] - 2026-12-07
### Geändert & Hinzugefügt
- Gesamtes System auf **Gems** umgestellt (inkl. `/gem`-Alias für `/artifact`, Gem-GUIs und `*_gem`-Resourcepack-Assets).
- **Zufällige Erstvergabe (`RANDOM_ON_FIRST_JOIN`)** als Standard beim ersten Serverbeitritt implementiert (inkl. `/aether admin give <Spieler> RANDOM`).
- Neuen **Dash-Gem (`DASH`)** mit **Doppelsprung** (Passiv über `PlayerToggleFlightEvent`), **Wind-Dash** (Aktiv 1) und **Orkansprung** (Ultimate) sowie eigener `dash_gem.png`-Pixel-Art-Textur hinzugefügt.
- **Fähigkeiten ohne Energiekosten:** Fähigkeiten nutzen ausschließlich Cooldowns; **Energie ist nun der Level-Fortschritt** (Stufen 1–5) und wird aktiv über Mobs, Quests, Biome, Events und Energiekerne gesammelt.

## [1.0.0] - 2026-12-07
### Hinzugefügt
- Vollständige Plugin-Grundlage für Paper 26.2 / Java 25 (`de.aethersmp.core.AetherSMP`).
- SQLite-Persistenz (mit YAML-Fallback), GUI-Anti-Dupe-System, Quests, Events und 26.2-Resourcepack.
