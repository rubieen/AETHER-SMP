package de.aethersmp.core;

import de.aethersmp.core.item.AetherItemType;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.*;

class ResourcePackAlignmentTest {

    private static final List<String> GUI_ICONS = List.of(
            "icon_energy",
            "icon_xp",
            "icon_abilities",
            "icon_upgrade",
            "icon_quests",
            "icon_info",
            "icon_locked",
            "icon_unlocked",
            "icon_back",
            "icon_close",
            "gui_filler"
    );

    @Test
    void everyPluginItemAndGuiIconHasMatchingResourcePackAssetsAndZipEntries() throws IOException {
        Path packRoot = Path.of("..", "resourcepack").normalize();
        assertTrue(Files.isDirectory(packRoot), "Resourcepack-Ordner fehlt: " + packRoot.toAbsolutePath());
        assertTrue(Files.isRegularFile(packRoot.resolve("pack.mcmeta")));
        assertTrue(Files.isRegularFile(packRoot.resolve("pack.png")));

        String mcmeta = Files.readString(packRoot.resolve("pack.mcmeta"));
        assertTrue(mcmeta.contains("\"min_format\""), "min_format für 26.2 erwartet");
        assertTrue(mcmeta.contains("88"), "Format 88 für 26.2 erwartet");

        Path zipPath = packRoot.resolve("AETHER-Resourcepack.zip");
        assertTrue(Files.isRegularFile(zipPath), "AETHER-Resourcepack.zip fehlt");

        try (ZipFile zip = new ZipFile(zipPath.toFile())) {
            assertNotNull(zip.getEntry("pack.mcmeta"));
            assertNotNull(zip.getEntry("pack.png"));

            for (AetherItemType type : AetherItemType.values()) {
                assertAssetExists(packRoot, zip, type.getId());
            }
            for (String iconId : GUI_ICONS) {
                assertAssetExists(packRoot, zip, iconId);
            }
        }
    }

    private void assertAssetExists(Path packRoot, ZipFile zip, String id) throws IOException {
        String itemJsonRel = "assets/aether/items/" + id + ".json";
        String modelJsonRel = "assets/aether/models/item/" + id + ".json";
        String texPngRel = "assets/aether/textures/item/" + id + ".png";

        assertTrue(Files.isRegularFile(packRoot.resolve(itemJsonRel)), "Fehlt: " + itemJsonRel);
        assertTrue(Files.isRegularFile(packRoot.resolve(modelJsonRel)), "Fehlt: " + modelJsonRel);
        assertTrue(Files.isRegularFile(packRoot.resolve(texPngRel)), "Fehlt: " + texPngRel);

        String itemJson = Files.readString(packRoot.resolve(itemJsonRel));
        assertTrue(itemJson.contains("aether:item/" + id), "Falsche Modellreferenz in " + itemJsonRel);

        assertNotNull(zip.getEntry(itemJsonRel), "Fehlt in ZIP: " + itemJsonRel);
        assertNotNull(zip.getEntry(modelJsonRel), "Fehlt in ZIP: " + modelJsonRel);
        assertNotNull(zip.getEntry(texPngRel), "Fehlt in ZIP: " + texPngRel);
    }
}
