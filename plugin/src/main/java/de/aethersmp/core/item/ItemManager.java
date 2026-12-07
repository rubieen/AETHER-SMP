package de.aethersmp.core.item;

import de.aethersmp.core.AetherSMP;
import de.aethersmp.core.artifact.ArtifactDefinition;
import de.aethersmp.core.artifact.ArtifactType;
import de.aethersmp.core.config.ConfigManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Erzeugt, verifiziert und schützt alle eigenen Aether-Items und Artefakte.
 * Verwendet PersistentDataContainer-Tags sowie 1.21.4 item_model-Keys.
 */
public final class ItemManager {

    private final AetherSMP plugin;
    private final ConfigManager configManager;

    private final NamespacedKey itemIdKey;
    private final NamespacedKey itemSignatureKey;
    private final NamespacedKey ownerUuidKey;
    private final NamespacedKey uniqueTokenKey;
    private final NamespacedKey guiButtonKey;

    private static final String VALID_SIGNATURE = "AETHER_SMP_V1";

    public ItemManager(AetherSMP plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.itemIdKey = new NamespacedKey(plugin, "item_id");
        this.itemSignatureKey = new NamespacedKey(plugin, "signature");
        this.ownerUuidKey = new NamespacedKey(plugin, "owner_uuid");
        this.uniqueTokenKey = new NamespacedKey(plugin, "unique_token");
        this.guiButtonKey = new NamespacedKey(plugin, "gui_action");
    }

    public ItemStack createMaterialItem(AetherItemType type, int amount) {
        if (type.isArtifactItem()) {
            throw new IllegalArgumentException("Artefakte müssen über createArtifactItem erzeugt werden.");
        }
        ItemStack stack = new ItemStack(type.getBaseMaterial(), Math.max(1, Math.min(type.getMaxStackSize(), amount)));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(configManager.parse("<" + type.getRarity().getHexColor() + "><bold>" + type.getDisplayName() + "</bold>"));
            List<Component> lore = new ArrayList<>();
            lore.add(configManager.parse("<dark_gray>Seltenheit: <" + type.getRarity().getHexColor() + ">" + type.getRarity().getLabel()));
            lore.add(Component.empty());
            for (String line : type.getDefaultLore()) {
                lore.add(configManager.parse("<gray>" + line));
            }
            meta.lore(lore);
            meta.setItemModel(type.getModelKey());
            meta.setMaxStackSize(type.getMaxStackSize());
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);

            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(itemIdKey, PersistentDataType.STRING, type.getId());
            pdc.set(itemSignatureKey, PersistentDataType.STRING, VALID_SIGNATURE);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public ItemStack createArtifactItem(ArtifactDefinition def, UUID ownerUuid, int level, String levelTitle) {
        AetherItemType type = AetherItemType.forArtifact(def.type());
        ItemStack stack = new ItemStack(type.getBaseMaterial(), 1);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(configManager.parse(
                    "<gradient:" + def.primaryColor() + ":" + def.secondaryColor() + "><bold>" + def.displayName() + "</bold></gradient>"
            ));
            List<Component> lore = new ArrayList<>();
            lore.add(configManager.parse("<dark_gray>Element: <white>" + def.element() + " <dark_gray>| <gold>Stufe " + level + " – " + levelTitle));
            lore.add(Component.empty());
            for (String line : def.description()) {
                lore.add(configManager.parse("<gray>" + line));
            }
            lore.add(Component.empty());
            lore.add(configManager.parse("<aqua>Rechtsklick: <white>Aktive Fähigkeit"));
            lore.add(configManager.parse("<gold>Shift + Rechtsklick: <white>Ultimate (Stufe 5)"));
            lore.add(configManager.parse("<dark_gray>Seelengebunden an deinen Aether-Kern"));
            meta.lore(lore);

            meta.setItemModel(new NamespacedKey(AetherSMP.RESOURCE_NAMESPACE, def.modelId()));
            meta.setMaxStackSize(1);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);

            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(itemIdKey, PersistentDataType.STRING, type.getId());
            pdc.set(itemSignatureKey, PersistentDataType.STRING, VALID_SIGNATURE);
            if (ownerUuid != null) {
                pdc.set(ownerUuidKey, PersistentDataType.STRING, ownerUuid.toString());
            }
            pdc.set(uniqueTokenKey, PersistentDataType.STRING, UUID.randomUUID().toString());
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public ItemStack createGuiIcon(String modelId, String miniMessageName, List<String> loreLines, String actionTag) {
        ItemStack stack = new ItemStack(Material.PAPER, 1);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(configManager.parse(miniMessageName));
            if (loreLines != null && !loreLines.isEmpty()) {
                List<Component> lore = new ArrayList<>(loreLines.size());
                for (String line : loreLines) {
                    lore.add(configManager.parse(line));
                }
                meta.lore(lore);
            }
            meta.setItemModel(new NamespacedKey(AetherSMP.RESOURCE_NAMESPACE, modelId));
            meta.setMaxStackSize(1);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            if (actionTag != null) {
                meta.getPersistentDataContainer().set(guiButtonKey, PersistentDataType.STRING, actionTag);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public Optional<AetherItemType> identifyItem(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) {
            return Optional.empty();
        }
        ItemMeta meta = stack.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String sig = pdc.get(itemSignatureKey, PersistentDataType.STRING);
        String id = pdc.get(itemIdKey, PersistentDataType.STRING);
        if (!VALID_SIGNATURE.equals(sig) || id == null) {
            return Optional.empty();
        }
        return AetherItemType.fromId(id);
    }

    public boolean isGuiButton(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return false;
        }
        return stack.getItemMeta().getPersistentDataContainer().has(guiButtonKey, PersistentDataType.STRING);
    }

    public Optional<String> getGuiAction(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return Optional.empty();
        }
        return Optional.ofNullable(stack.getItemMeta().getPersistentDataContainer().get(guiButtonKey, PersistentDataType.STRING));
    }

    public Optional<UUID> getArtifactOwner(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return Optional.empty();
        }
        String raw = stack.getItemMeta().getPersistentDataContainer().get(ownerUuidKey, PersistentDataType.STRING);
        if (raw == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(raw));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    /**
     * Erkennt gefälschte Items (z. B. Items mit identischem Custom-Model-Key oder kopiertem Namen ohne gültige Signatur).
     */
    public boolean isForgedAetherItem(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) {
            return false;
        }
        if (identifyItem(stack).isPresent() || isGuiButton(stack)) {
            return false;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta.hasItemModel() && meta.getItemModel() != null
                && AetherSMP.RESOURCE_NAMESPACE.equals(meta.getItemModel().getNamespace())) {
            return true;
        }
        if (meta.getPersistentDataContainer().has(itemIdKey, PersistentDataType.STRING)) {
            return true;
        }
        return false;
    }

    public int countMaterial(Player player, AetherItemType type) {
        int total = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            Optional<AetherItemType> detected = identifyItem(item);
            if (detected.isPresent() && detected.get() == type) {
                total += item.getAmount();
            }
        }
        return total;
    }

    public boolean hasMaterials(Player player, Map<AetherItemType, Integer> required) {
        for (Map.Entry<AetherItemType, Integer> entry : required.entrySet()) {
            if (countMaterial(player, entry.getKey()) < entry.getValue()) {
                return false;
            }
        }
        return true;
    }

    public void consumeMaterials(Player player, Map<AetherItemType, Integer> required) {
        for (Map.Entry<AetherItemType, Integer> entry : required.entrySet()) {
            int remaining = entry.getValue();
            ItemStack[] contents = player.getInventory().getContents();
            for (int i = 0; i < contents.length && remaining > 0; i++) {
                ItemStack item = contents[i];
                Optional<AetherItemType> detected = identifyItem(item);
                if (detected.isPresent() && detected.get() == entry.getKey()) {
                    int take = Math.min(remaining, item.getAmount());
                    if (item.getAmount() - take <= 0) {
                        player.getInventory().setItem(i, null);
                    } else {
                        item.setAmount(item.getAmount() - take);
                    }
                    remaining -= take;
                }
            }
        }
    }

    /**
     * Aktualisiert das gebundene Artefakt-Item im Inventar eines Spielers (z. B. nach Level-Up)
     * oder gibt es aus, falls es fehlt und eindeutig dem Spieler gehört.
     */
    public void syncOrGiveArtifactItem(Player player, ArtifactDefinition def, int level, String levelTitle) {
        AetherItemType targetType = AetherItemType.forArtifact(def.type());
        ItemStack fresh = createArtifactItem(def, player.getUniqueId(), level, levelTitle);

        ItemStack[] contents = player.getInventory().getContents();
        boolean replaced = false;
        for (int i = 0; i < contents.length; i++) {
            ItemStack stack = contents[i];
            Optional<AetherItemType> id = identifyItem(stack);
            if (id.isPresent() && id.get().isArtifactItem()) {
                if (id.get() == targetType && !replaced) {
                    player.getInventory().setItem(i, fresh);
                    replaced = true;
                } else {
                    // Entferne doppelte oder alte Artefakte
                    player.getInventory().setItem(i, null);
                }
            }
        }

        if (!replaced) {
            ItemStack currentOffHand = player.getInventory().getItemInOffHand();
            if (currentOffHand.getType().isAir()) {
                player.getInventory().setItemInOffHand(fresh);
            } else {
                player.getInventory().setItemInOffHand(fresh);
                Map<Integer, ItemStack> overflow = player.getInventory().addItem(currentOffHand);
                for (ItemStack drop : overflow.values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), drop);
                }
            }
        }
    }

    public void removeArtifactItems(Player player) {
        ItemStack[] contents = player.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            Optional<AetherItemType> id = identifyItem(contents[i]);
            if (id.isPresent() && id.get().isArtifactItem()) {
                player.getInventory().setItem(i, null);
            }
        }
    }

    public boolean isOwnArtifact(Player player, ItemStack stack) {
        Optional<AetherItemType> type = identifyItem(stack);
        if (type.isEmpty() || !type.get().isArtifactItem()) {
            return false;
        }
        Optional<UUID> owner = getArtifactOwner(stack);
        return owner.isEmpty() || owner.get().equals(player.getUniqueId());
    }

    public Optional<ArtifactType> getArtifactType(ItemStack stack) {
        return identifyItem(stack).flatMap(AetherItemType::toArtifactType);
    }
}
