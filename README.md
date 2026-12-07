# AETHER SMP

Ein eigenständiges Fantasy-Survival-SMP-Projekt für **Paper 26.2**, bestehend aus einem modularen Java-Plugin und einem maßgeschneiderten Pixel-Art-Resourcepack rund um **Gems**.

> **Zielversion:** Minecraft Java Edition **26.2** (`Paper API 26.2.build.135-stable`, **Java 25**, Resourcepack **`min_format`/`max_format`: `[88, 0]`**).

---

## 1. Projektstruktur

```text
AETHER-SMP/
├── plugin/
│   ├── pom.xml
│   ├── target/AetherSMP-1.0.0.jar
│   └── src/
│       ├── main/java/de/aethersmp/core/
│       └── main/resources/
│           ├── plugin.yml
│           ├── config.yml
│           ├── artifacts.yml
│           ├── abilities.yml
│           ├── messages.yml
│           └── quests.yml
├── resourcepack/
│   ├── pack.mcmeta
│   ├── pack.png
│   ├── AETHER-Resourcepack.zip
│   └── assets/aether/
│       ├── items/*.json
│       ├── models/item/*.json
│       └── textures/item/*.png
├── README.md
└── CHANGELOG.md
```

---

## 2. Features & Gem-System

### Zufälliger Gem beim ersten Beitritt
Jeder Spieler erhält beim ersten Beitritt automatisch einen **zufälligen Gem** (`selection.mode: RANDOM_ON_FIRST_JOIN` in `config.yml`). Ein kostenloser Wechsel ist standardmäßig deaktiviert (`allow-switch: false`). Admins können Gems per `/aether admin give <Spieler> <Gem|RANDOM>` vergeben oder mit `/aether admin reset <Spieler>` zurücksetzen.

### Die sieben Aether-Gems
| Gem | Element | Passiv (Stufe 1) | Aktiv 1 (Stufe 2, nur Cooldown) | Ultimate (Stufe 5, nur Cooldown) |
| :--- | :--- | :--- | :--- | :--- |
| **DASH** | Wind | **Doppelsprung** (2x Leertaste in der Luft + leichter Sturzschutz) | **Wind-Dash** (Vorwärts-Dash durch die Luft, 6s Cooldown) | **Orkansprung** (AoE-Druckwelle + Super-Sprung + Doppelsprung-Reset, 35s Cooldown) |
| **INFERNO** | Feuer | Glutpanzer (reduzierter Feuer-/Lavaschaden) | Feuerwelle (Rückstoß + Brand, 12s) | Flammenausbruch (AoE-Explosion, 45s) |
| **TIDAL** | Wasser | Meeresstrom (Schwimmtempo & Unterwasseratmung) | Wasserstoß (Impuls + Verlangsamung, 11s) | Tsunami (Flutwelle im Bereich, 45s) |
| **VERDANT** | Natur | Waldatem (sanfte Regeneration bei Sättigung/Natur) | Wurzelfalle (AoE-Verlangsamung & Schwäche, 13s) | Natursegen (Gruppenheilung & Schutz, 48s) |
| **VOLT** | Blitz | Statischer Schritt (nicht stapelbarer Tempo-Vorteil) | Kettenfunken (elektrischer Blitzbogen + Schock, 10s) | Gewitter (visuelle Blitze + Flächenschaden, 45s) |
| **UMBRA** | Schatten | Schattenfeder (reduzierter Fallschaden) | Schattenmantel (kurze Tarnung + Tempo, 18s) | Schattenriss (abgesicherter Sichtlinien-Teleport, 40s) |
| **SOLIS** | Licht | Sternensicht (Nachtsicht bei Dunkelheit) | Lichtimpuls (Blendung + Leuchten + Rückstoß, 13s) | Sonnenaura (Absorption & Regeneration für Verbündete, 50s) |

**Bedienung im Spiel:**
- **Offhand-Start:** Dein Gem wird beim ersten Erhalt (und nach Respawn) automatisch zuerst in die **Offhand** gelegt.
- **Dash-Gem Doppelsprung:** In der Luft erneut **Leertaste** drücken.
- **Rechtsklick** mit deinem Gem in Offhand oder Haupthand: **Aktiv 1** *(Truhen/Türen werden in der Offhand nicht blockiert)*
- **Shift + Rechtsklick** mit deinem Gem in Offhand oder Haupthand: **Ultimate**

### Energie = Level (Keine Energiekosten für Fähigkeiten!)
- **Fähigkeiten verbrauchen keine Energie** und besitzen ausschließlich konfigurierbare **Abklingzeiten**.
- **Gem-Energie ist dein Level-Fortschritt** (Stufen 1–5: `ERWACHT` `0` → `ERFAHREN` `150` → `VERSTÄRKT` `450` → `ERWECKT` `1000` → `MEISTER` `2200`).
- Energie wird aktiv erspielt durch **Mobs**, **Quests**, **neue Biome**, **Server-Events** und **Energiekerne** (keine AFK-Autoregeneration).
- Aufwerten erfolgt über `/gem upgrade` sobald genug Energie und Materialien vorliegen.

### Eigene Items & Materialien
1. **Aether-Splitter** (`aether_shard`) – Ungewöhnlich
2. **Uralte Rune** (`ancient_rune`) – Selten
3. **Energiekern** (`energy_core`) – Selten (gibt per Rechtsklick +50 Gem-Energie für das nächste Level)
4. **Reliktfragment** (`relic_fragment`) – Episch

---

## 3. Build, Installation & Resourcepack (GitHub)

### Plugin bauen (Java 25 + Maven 3.9+)
```bash
cd AETHER-SMP/plugin
mvn clean package
```
Fertige JAR: `AETHER-SMP/plugin/target/AetherSMP-1.0.0.jar`

### Serverseitiges Resourcepack (GitHub Release)
Das Resourcepack für **Minecraft 26.2 (`min_format`/`max_format: [88, 0]`)** wird über GitHub Releases ausgeliefert und ist in `config.yml` bereits vorkonfiguriert:
- **Direktlink:** `https://github.com/rubieen/AETHER-SMP/releases/download/v1.0.0/AETHER-Resourcepack.zip`
- **SHA-1-Hash:** `730b1c59f25592c252014691f145b12f836a3154`

---

## 4. Commands & Permissions

### Spielerbefehle
| Befehl | Beschreibung | Permission |
| :--- | :--- | :--- |
| `/gem` (oder `/artifact`) | Öffnet das Gem-Hauptmenü | `aether.player` |
| `/gem info` | Öffnet das Informations- & Steuerungsmenü | `aether.player` |
| `/gem select` | Würfelt/wählt Gem gemäß Serverregeln | `aether.player` |
| `/gem abilities` | Zeigt alle eigenen Fähigkeiten & Cooldowns | `aether.player` |
| `/gem upgrade` | Öffnet das Verbesserungs-Menü (Stufen 1–5) | `aether.player` |
| `/energy` / `/energy bar` / `/energy top` | Gem-Energie, Bossbar & Rangliste | `aether.player` |
| `/aether quests` / `/aether stats` | Quest-Menü & persönliche Statistik | `aether.player` |

### Adminbefehle
| Befehl | Beschreibung | Permission |
| :--- | :--- | :--- |
| `/aether admin give <player> <gem\|RANDOM>` | Verleiht einem Spieler einen Gem (oder zufällig) | `aether.admin.give` |
| `/aether admin giveitem <player> <item> [amount]` | Vergibt Aether-Materialien | `aether.admin.give` |
| `/aether admin setenergy <player> <amount>` | Setzt Gem-Energie | `aether.admin.energy` |
| `/aether admin addenergy <player> <amount>` | Fügt Gem-Energie hinzu | `aether.admin.energy` |
| `/aether admin setlevel <player> <1-5>` | Setzt Gem-Stufe (1–5) | `aether.admin.level` |
| `/aether admin reset <player>` | Setzt Gem-Profil eines Spielers zurück | `aether.admin.reset` |
| `/aether admin event start <event>` / `stop` | Startet oder stoppt ein Server-Event | `aether.admin.event` |
| `/aether admin reload` | Lädt alle YAML-Konfigurationen neu | `aether.admin.reload` |
