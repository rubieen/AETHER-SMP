# AETHER SMP

Ein eigenständiges Fantasy-Survival-SMP-Projekt für **Paper 26.2**, bestehend aus einem modularen Java-Plugin und einem maßgeschneiderten Pixel-Art-Resourcepack.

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
│       │   ├── AetherSMP.java
│       │   ├── ability/
│       │   ├── artifact/
│       │   ├── command/
│       │   ├── config/
│       │   ├── energy/
│       │   ├── event/
│       │   ├── gui/
│       │   ├── item/
│       │   ├── leveling/
│       │   ├── listener/
│       │   ├── playerdata/
│       │   └── quest/
│       ├── main/resources/
│       │   ├── plugin.yml
│       │   ├── config.yml
│       │   ├── artifacts.yml
│       │   ├── abilities.yml
│       │   ├── messages.yml
│       │   └── quests.yml
│       └── test/java/de/aethersmp/core/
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

## 2. Features & Spielsysteme

### Die sechs Artefakte
Jeder Spieler besitzt regulär genau ein seelengebundenes Hauptartefakt (Auswahl beim ersten Beitritt via GUI oder über Admin-Befehl, konfigurierbar über `selection.mode` in `config.yml`).

| Artefakt | Element | Passiv (Stufe 1) | Aktiv 1 (Stufe 2) | Ultimate (Stufe 5) |
| :--- | :--- | :--- | :--- | :--- |
| **INFERNO** | Feuer | Glutpanzer (reduzierter Feuer-/Lavaschaden) | Feuerwelle (Rückstoß + Brand) | Flammenausbruch (AoE-Explosion) |
| **TIDAL** | Wasser | Meeresstrom (Schwimmtempo & Unterwasseratmung) | Wasserstoß (Impuls + Verlangsamung) | Tsunami (Flutwelle im Bereich) |
| **VERDANT** | Natur | Waldatem (sanfte Regeneration bei Sättigung/Natur) | Wurzelfalle (AoE-Verlangsamung & Schwäche) | Natursegen (Gruppenheilung & Schutz) |
| **VOLT** | Blitz | Statischer Schritt (nicht stapelbarer Tempo-Vorteil) | Blitzsprung (Vorstoß + Funkenentladung) | Gewitter (visuelle Blitze + Flächenschaden) |
| **UMBRA** | Schatten | Schattenfeder (reduzierter Fallschaden) | Schattenmantel (kurze Tarnung + Tempo) | Schattenriss (abgesicherter Sichtlinien-Teleport) |
| **SOLIS** | Licht | Sternensicht (Nachtsicht bei Dunkelheit) | Lichtimpuls (Blendung + Leuchten + Rückstoß) | Sonnenaura (Absorption & Regeneration für Verbündete) |

**Bedienung im Spiel:**
- **Rechtsklick** mit dem Artefakt in der Haupthand: **Aktiv 1**
- **Shift + Rechtsklick** mit dem Artefakt in der Haupthand: **Ultimate**
- Optional auch direkt aus dem Fähigkeiten-Menü (`/artifact abilities`) auslösbar.

### Energiesystem & Entwicklung (Stufen 1–5)
- **Energie (0–100):** Regeneriert langsam automatisch und wird durch Mob-Kills, Quests, neue Biome, Server-Events sowie **Energiekerne** aufgefüllt. PvP-Energie ist standardmäßig deaktiviert und durch einen Anti-Farming-Cooldown pro Ziel-UUID abgesichert.
- **Anzeige:** Übersichtliche Actionbar beim Halten des Artefakts bzw. nach Energieänderungen sowie optionale Bossbar (`/energy bar`).
- **5 Entwicklungsstufen:** `1 ERWACHT` → `2 ERFAHREN` → `3 VERSTÄRKT` (-10% Energiekosten + Passiv-Boost) → `4 ERWECKT` (+20% Stärke, -15% Abklingzeit) → `5 MEISTER` (Ultimate).
- **Getrennte XP:** Artefakt-XP sind unabhängig von regulären Minecraft-XP.

### Eigene Items & Materialien
1. **Aether-Splitter** (`aether_shard`) – Ungewöhnlich
2. **Uralte Rune** (`ancient_rune`) – Selten
3. **Energiekern** (`energy_core`) – Selten (stellt per Rechtsklick Energie wieder her)
4. **Reliktfragment** (`relic_fragment`) – Episch

Alle Items nutzen das moderne **Minecraft `item_model`-System** (`aether:<id>`) und werden intern über signierte `PersistentDataContainer`-Tags verifiziert. Gefälschte Items, Crafting-Missbrauch, Amboss-Umbenennung und das Weitergeben seelengebundener Artefakte werden blockiert.

---

## 3. Build & Installation

### Voraussetzungen
- **Java 25** (zwingend erforderlich für Paper 26.2)
- **Apache Maven 3.9+**
- **PaperMC Server 26.2**

### Plugin bauen
```bash
cd AETHER-SMP/plugin
mvn clean package
```
Die fertige Plugin-Datei liegt danach unter:
`AETHER-SMP/plugin/target/AetherSMP-1.0.0.jar`

### Server-Installation
1. Kopiere `AetherSMP-1.0.0.jar` in den Ordner `plugins/` deines Paper-26.2-Servers.
2. Starte den Server einmal, damit die Standardkonfigurationen unter `plugins/AetherSMP/` erzeugt werden.
3. Passe bei Bedarf `config.yml`, `artifacts.yml`, `abilities.yml`, `messages.yml` und `quests.yml` an und führe `/aether admin reload` aus.

### Resourcepack installieren (Lokal & Serverseitig)
Das Resourcepack verwendet **Minecraft 26.2 (`min_format: [88, 0]`, `max_format: [88, 0]`)** und das aktuelle Item-Model-Format unter `assets/aether/items/*.json`.

- **Lokal (Client):** Kopiere `AETHER-SMP/resourcepack/AETHER-Resourcepack.zip` in deinen Minecraft-Ordner `resourcepacks/` und aktiviere es im Spiel unter *Optionen → Ressourcenpakete*.
- **Serverseitig (empfohlen für SMP):**
  1. Das fertige Resourcepack ist bereits über GitHub Releases direkt erreichbar:
     `https://github.com/rubieen/AETHER-SMP/releases/download/v1.0.0/AETHER-Resourcepack.zip`
  2. In `plugins/AetherSMP/config.yml` ist diese URL samt SHA-1-Hash (`b91015321c3a14f0156e399a34fd573ffa409ba8`) bereits aktiviert (`resourcepack.enabled: true`).
  3. Alternativ (falls du lieber `server.properties` nutzt und `resourcepack.enabled: false` in `config.yml` setzt):
     ```properties
     resource-pack=https://github.com/rubieen/AETHER-SMP/releases/download/v1.0.0/AETHER-Resourcepack.zip
     resource-pack-sha1=b91015321c3a14f0156e399a34fd573ffa409ba8
     require-resource-pack=false
     ```

---

## 4. Datenspeicherung

Standardmäßig verwendet AetherSMP **SQLite** (`plugins/AetherSMP/aether_data.db`) im WAL-Modus (mit automatischem **YAML-Fallback** unter `plugins/AetherSMP/playerdata/<uuid>.yml`).

**Begründung:**
- SQLite ermöglicht transaktionale Konsistenz für Spielerprofile, aktive Cooldowns (Relog-Schutz), Quest-Fortschritt und entdeckte Biome.
- Ranglisten-Abfragen (`/energy top`) bleiben auch bei vielen Spielern schnell, ohne Hunderte Einzeldateien zu durchsuchen.
- Alle Daten sind strikt an die **Spieler-UUID** gebunden.

---

## 5. Commands & Permissions

### Spielerbefehle
| Befehl | Beschreibung | Permission |
| :--- | :--- | :--- |
| `/artifact` | Öffnet das Artefakt-Hauptmenü | `aether.player` |
| `/artifact info` | Öffnet das Informations- & Steuerungsmenü | `aether.player` |
| `/artifact select` | Öffnet die Artefakt-Auswahl (gemäß Serverregeln) | `aether.player` |
| `/artifact abilities` | Zeigt alle eigenen Fähigkeiten, Kosten & Abklingzeiten | `aether.player` |
| `/artifact upgrade` | Öffnet das Verbesserungs-Menü (Stufen 1–5) | `aether.player` |
| `/energy` | Zeigt aktuelle Artefakt-Energie | `aether.player` |
| `/energy bar` | Schaltet die Energie-Bossbar um | `aether.player` |
| `/energy top` | Zeigt die Energie-Rangliste | `aether.player` |
| `/aether quests` | Öffnet das Quest-Menü | `aether.player` |
| `/aether stats` | Zeigt persönliche Artefakt-Statistiken | `aether.player` |

### Adminbefehle
| Befehl | Beschreibung | Permission |
| :--- | :--- | :--- |
| `/aether admin give <player> <artifact>` | Verleiht einem Spieler ein Artefakt | `aether.admin.give` |
| `/aether admin giveitem <player> <item> [amount]` | Vergibt Aether-Materialien (`aether_shard`, `ancient_rune`, `energy_core`, `relic_fragment`) | `aether.admin.give` |
| `/aether admin setenergy <player> <amount>` | Setzt Energie eines Spielers | `aether.admin.energy` |
| `/aether admin addenergy <player> <amount>` | Fügt Energie hinzu | `aether.admin.energy` |
| `/aether admin setlevel <player> <1-5>` | Setzt Artefakt-Stufe (1–5) | `aether.admin.level` |
| `/aether admin reset <player>` | Setzt Artefakt-Profil eines Spielers zurück | `aether.admin.reset` |
| `/aether admin event start <event>` | Startet ein Server-Event (`AETHER_INVASION`, `CRYSTAL_RUSH`, `ANCIENT_TEMPLE`, `AETHER_BOSS`, `ARTIFACT_TOURNAMENT`) | `aether.admin.event` |
| `/aether admin event stop` | Beendet das aktive Event vorzeitig | `aether.admin.event` |
| `/aether admin reload` | Lädt alle YAML-Konfigurationen neu | `aether.admin.reload` |

*(Sammel-Permission `aether.admin` schaltet alle Admin-Unterpermissions frei.)*

---

## 6. Implementierungsstatus & Testbericht

### Vollständig implementiert
- Alle 6 Artefakte (`INFERNO`, `TIDAL`, `VERDANT`, `VOLT`, `UMBRA`, `SOLIS`) inkl. Passiv, Aktiv 1, Ultimate, Level-3/4-Skalierung und konfigurierbarem Balancing.
- Energiesystem mit Auto-Regeneration, Mob-/Quest-/Erkundungs-Quellen, PvP-Anti-Farming, Energiekern-Item sowie Actionbar/Bossbar.
- 5-Stufen-Levelsystem mit getrennter Artefakt-XP und Material-Anforderungen.
- Eigene Items mit signiertem PDC-Schutz, Fälschungserkennung und Crafting-/Amboss-Blockade.
- Komplettes GUI-System (`MAIN`, `SELECT`, `ABILITIES`, `UPGRADE`, `QUESTS`, `INFO`) mit Anti-Dupe-Schutz.
- SQLite- & YAML-Datenspeicherung pro UUID (inkl. relog-sicherer Cooldowns).
- Erweiterbares Quest- und Event-Basissystem (inkl. aller 5 Event-Typen).
- Vollständiges 26.2-Pixel-Art-Resourcepack (Pack-Icon, 6 Artefakt-Icons, 4 Material-Icons, 11 GUI-Icons, ZIP & entpackte Quellen).

### Lokal verifiziert (JUnit 5 & Maven Build)
- `mvn clean package` kompiliert ohne Fehler (Java 25 Target, Paper 26.2 API) und erstellt `AetherSMP-1.0.0.jar`.
- `PlayerDataStorageTest`: Speichern/Laden über SQLite und YAML (inkl. Artefakt, Level, XP, Energie, Cooldowns, Quests, Biome, Top-Rangliste) erfolgreich getestet.
- `ResourcePackAlignmentTest`: Automatische Prüfung aller Java-Item-IDs & GUI-Icons gegen `assets/aether/items/*.json`, `models/item/*.json`, `textures/item/*.png`, `pack.mcmeta` (`min_format`/`max_format: [88, 0]`) und `AETHER-Resourcepack.zip` bestanden.
- `ConfigurationIntegrityTest`: Syntaktische und strukturelle Validierung aller 6 YAML-Ressourcen bestanden.

### Offen / Hinweise & TODOs für Live-Server-Tests
Da in dieser Entwicklungsumgebung kein laufender Paper-26.2-Server und kein Minecraft-Client gestartet wurden, stehen folgende Live-Prüfungen noch aus:
1. Ingame-Sichtprüfung aller Texturen, GUI-Buttons und Partikeleffekte auf einem echten Paper-26.2-Client/Server.
2. Live-Tests für Spieler-Interaktionen (GUI-Klicks, PvP-Regionen, Relog-Verhalten, Event-Kampf).
3. **TODO (Optionale Erweiterungen):**
   - Direkte WorldGuard-/GriefPrevention-API-Integration in `ProtectionChecker` (aktuell unterstützt `ProtectionChecker` Welt-PvP, Spawn-Radius und frei definierbare `protection.safe-zones` in `config.yml`).
   - Erweiterte mehrstufige Rätselmechaniken im `ANCIENT_TEMPLE`-Event sowie dedizierte Arena-Regionen für `ARTIFACT_TOURNAMENT`.
   - Eigene Partikel-Texturen im Resourcepack (aktuell nutzt das Plugin performante Vanilla-Partikel).
