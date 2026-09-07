package com.arcanecore.compat.astralsorcery;

import com.arcanecore.ArcaneCore;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Mouse;

/**
 * Shows the unfinished Astral Sorcery research document from inside the
 * Thaumonomicon. Astral's language files, icons and research background are
 * resolved from Astral Sorcery at runtime; this mod does not copy them.
 */
@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = ArcaneCore.MOD_ID, value = Side.CLIENT)
public final class AstralResearchBookIntegration {
    private static final int ASTRAL_BUTTON_ID = 0xAC71;
    private static final ResourceLocation DATA = new ResourceLocation(ArcaneCore.MOD_ID, "astralsorcery.json");
    private static final ResourceLocation BACKGROUND = new ResourceLocation("astralsorcery", "textures/gui/guiresbg.png");
    private static final String FALLBACK_ICON = "packagedastral:constellation_focus";
    private static final Map<GuiScreen, BookState> STATES = new WeakHashMap<GuiScreen, BookState>();
    private static ResearchDocument document;
    private static boolean loadAttempted;

    private AstralResearchBookIntegration() {
    }

    @SubscribeEvent
    public static void onResearchGuiInit(GuiScreenEvent.InitGuiEvent.Post event) {
        if (!isResearchBook(event.getGui()) || !Loader.isModLoaded("astralsorcery")) {
            return;
        }
        for (GuiButton button : event.getButtonList()) {
            if (button.id == ASTRAL_BUTTON_ID) {
                return;
            }
        }
        int x = Math.min(event.getGui().width - 52, event.getGui().width / 2 + 76);
        int y = Math.max(4, event.getGui().height / 2 - 94);
        event.getButtonList().add(new GuiButton(ASTRAL_BUTTON_ID, x, y, 50, 20, "Astral"));
    }

    @SubscribeEvent
    public static void onResearchGuiAction(GuiScreenEvent.ActionPerformedEvent.Post event) {
        if (!isResearchBook(event.getGui()) || event.getButton() == null
                || event.getButton().id != ASTRAL_BUTTON_ID) {
            return;
        }
        BookState state = stateFor(event.getGui());
        state.open = true;
        state.chapter = 0;
        state.entry = 0;
        getDocument();
    }

    @SubscribeEvent
    public static void onResearchGuiDraw(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (!isResearchBook(event.getGui())) {
            return;
        }
        BookState state = STATES.get(event.getGui());
        if (state != null && state.open) {
            drawResearchOverlay(event.getGui(), state);
        }
    }

    @SubscribeEvent
    public static void onResearchGuiMouse(GuiScreenEvent.MouseInputEvent event) {
        GuiScreen gui = event.getGui();
        BookState state = STATES.get(gui);
        if (state == null || !state.open || !isResearchBook(gui)
                || !Mouse.getEventButtonState() || Mouse.getEventButton() != 0) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        int mouseX = Mouse.getEventX() * gui.width / minecraft.displayWidth;
        int mouseY = gui.height - Mouse.getEventY() * gui.height / minecraft.displayHeight - 1;
        int left = (gui.width - 236) / 2;
        int top = (gui.height - 190) / 2;
        int right = left + 236;
        if (mouseX >= right - 54 && mouseX <= right - 7 && mouseY >= top + 5 && mouseY <= top + 24) {
            state.open = false;
            consume(event);
            return;
        }
        if (mouseX >= left + 7 && mouseX < left + 78 && mouseY >= top + 31 && mouseY < top + 166) {
            int chapter = (mouseY - top - 31) / 22;
            List<ResearchNode> chapters = getDocument().chapters;
            if (chapter >= 0 && chapter < chapters.size()) {
                state.chapter = chapter;
                state.entry = 0;
            }
            consume(event);
            return;
        }
        if (mouseX >= left + 80 && mouseX < right - 7 && mouseY >= top + 31 && mouseY < top + 166) {
            ResearchNode chapter = selectedChapter(state);
            int entry = (mouseY - top - 31) / 22;
            if (chapter != null && entry >= 0 && entry < chapter.children.size()) {
                state.entry = entry;
            }
            consume(event);
        }
    }

    private static void consume(GuiScreenEvent.MouseInputEvent event) {
        if (event.isCancelable()) {
            event.setCanceled(true);
        }
    }

    private static BookState stateFor(GuiScreen gui) {
        BookState state = STATES.get(gui);
        if (state == null) {
            state = new BookState();
            STATES.put(gui, state);
        }
        return state;
    }

    private static boolean isResearchBook(GuiScreen gui) {
        if (gui == null) {
            return false;
        }
        String name = gui.getClass().getName().toLowerCase(Locale.ROOT);
        return name.contains("thaumcraft")
                && (name.contains("research") || name.contains("thaumonomicon"));
    }

    private static ResearchDocument getDocument() {
        if (!loadAttempted) {
            loadAttempted = true;
            document = loadDocument();
        }
        return document == null ? ResearchDocument.empty() : document;
    }

    private static ResearchDocument loadDocument() {
        try (Reader reader = new InputStreamReader(
                Minecraft.getMinecraft().getResourceManager().getResource(DATA).getInputStream(),
                StandardCharsets.UTF_8)) {
            return parseDocument(new JsonParser().parse(reader));
        } catch (Exception exception) {
            System.err.println("[Arcane Core] Unable to load Astral Sorcery research data: "
                    + exception.getMessage());
            exception.printStackTrace();
            return ResearchDocument.empty();
        }
    }

    private static ResearchDocument parseDocument(JsonElement root) {
        List<ResearchNode> chapters = new ArrayList<ResearchNode>();
        if (root == null || root.isJsonNull()) {
            return ResearchDocument.empty();
        }
        if (root.isJsonArray()) {
            addNodes(chapters, root.getAsJsonArray());
        } else if (root.isJsonObject()) {
            JsonObject object = root.getAsJsonObject();
            JsonElement entries = object.get("entries");
            if (entries != null && entries.isJsonArray()) {
                addEntryGroups(chapters, entries.getAsJsonArray());
            } else {
                JsonArray array = firstArray(object, "chapters", "categories", "sections", "research", "nodes", "data");
                if (array != null) {
                    addNodes(chapters, array);
                } else {
                    chapters.add(parseNode(object));
                }
            }
        }
        if (chapters.isEmpty()) {
            chapters.add(new ResearchNode("Astral Sorcery", null, Collections.<String>emptyList()));
        }
        return new ResearchDocument(chapters);
    }

    private static void addEntryGroups(List<ResearchNode> output, JsonArray entries) {
        Map<String, ResearchNode> groups = new LinkedHashMap<String, ResearchNode>();
        for (JsonElement element : entries) {
            if (element == null || !element.isJsonObject()) {
                continue;
            }
            JsonObject entry = element.getAsJsonObject();
            String category = firstString(entry, "category", "chapter", "section");
            if (category == null || category.trim().isEmpty()) {
                category = "ASTRALSORCERY";
            }
            ResearchNode group = groups.get(category);
            if (group == null) {
                group = new ResearchNode(categoryTitle(category), FALLBACK_ICON,
                        new ArrayList<String>(), new ArrayList<ResearchNode>());
                groups.put(category, group);
            }
            group.children.add(parseNode(entry));
        }
        output.addAll(groups.values());
    }

    private static String categoryTitle(String category) {
        String normalized = category.toLowerCase(Locale.ROOT);
        String[] keys = new String[]{
                "astralsorcery.journal.category." + normalized + ".name",
                "astralsorcery.journal.cluster." + normalized + ".name"
        };
        for (String key : keys) {
            String translated = I18n.format(key);
            if (!key.equals(translated)) {
                return translated;
            }
        }
        return "Astral Sorcery";
    }

    private static void addNodes(List<ResearchNode> output, JsonArray array) {
        for (JsonElement element : array) {
            if (element != null && element.isJsonObject()) {
                output.add(parseNode(element.getAsJsonObject()));
            }
        }
    }

    private static ResearchNode parseNode(JsonObject object) {
        String title = firstString(object, "title", "name", "displayName", "label", "translationKey", "key", "id");
        if (title == null || title.trim().isEmpty()) {
            title = "Astral Research";
        }
        String icon = firstIcon(object);
        List<String> lines = new ArrayList<String>();
        for (String key : new String[]{"text", "description", "body", "details", "content", "stages"}) {
            addText(lines, object.get(key));
        }
        List<ResearchNode> children = new ArrayList<ResearchNode>();
        for (String key : new String[]{"chapters", "categories", "sections", "research", "entries", "nodes", "children", "pages"}) {
            JsonElement child = object.get(key);
            if (child == null || child.isJsonNull()) {
                continue;
            }
            if (child.isJsonArray()) {
                addNodes(children, child.getAsJsonArray());
            } else if (child.isJsonObject()) {
                children.add(parseNode(child.getAsJsonObject()));
            }
        }
        return new ResearchNode(title, icon, lines, children);
    }

    private static void addText(List<String> output, JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return;
        }
        if (element.isJsonPrimitive()) {
            output.add(element.getAsString());
        } else if (element.isJsonArray()) {
            for (JsonElement child : element.getAsJsonArray()) {
                addText(output, child);
            }
        } else if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            JsonElement nested = object.get("text");
            if (nested == null) {
                nested = object.get("value");
            }
            if (nested == null) {
                nested = object.get("content");
            }
            addText(output, nested);
        }
    }

    private static JsonArray firstArray(JsonObject object, String... keys) {
        for (String key : keys) {
            JsonElement value = object.get(key);
            if (value != null && value.isJsonArray()) {
                return value.getAsJsonArray();
            }
        }
        return null;
    }

    private static String firstString(JsonObject object, String... keys) {
        for (String key : keys) {
            JsonElement value = object.get(key);
            if (value != null && value.isJsonPrimitive()) {
                return value.getAsString();
            }
        }
        return null;
    }

    private static String firstIcon(JsonObject object) {
        for (String key : new String[]{"icon", "icons", "iconItem", "icon_item", "item", "itemStack", "stack", "displayIcon"}) {
            JsonElement value = object.get(key);
            String icon = iconString(value);
            if (icon != null && !icon.trim().isEmpty()) {
                return icon;
            }
        }
        return FALLBACK_ICON;
    }

    private static String iconString(JsonElement value) {
        if (value == null || value.isJsonNull()) {
            return null;
        }
        if (value.isJsonPrimitive()) {
            return value.getAsString();
        }
        if (value.isJsonArray()) {
            for (JsonElement child : value.getAsJsonArray()) {
                String icon = iconString(child);
                if (icon != null && !icon.trim().isEmpty()) {
                    return icon;
                }
            }
            return null;
        }
        if (value.isJsonObject()) {
            JsonObject object = value.getAsJsonObject();
            return firstString(object, "item", "id", "name", "resource", "registryName");
        }
        return null;
    }

    private static ResearchNode selectedChapter(BookState state) {
        List<ResearchNode> chapters = getDocument().chapters;
        if (chapters.isEmpty()) {
            return null;
        }
        state.chapter = Math.max(0, Math.min(state.chapter, chapters.size() - 1));
        return chapters.get(state.chapter);
    }

    private static ResearchNode selectedEntry(BookState state) {
        ResearchNode chapter = selectedChapter(state);
        if (chapter == null) {
            return null;
        }
        if (chapter.children.isEmpty()) {
            return chapter;
        }
        state.entry = Math.max(0, Math.min(state.entry, chapter.children.size() - 1));
        return chapter.children.get(state.entry);
    }

    private static void drawResearchOverlay(GuiScreen gui, BookState state) {
        Minecraft minecraft = Minecraft.getMinecraft();
        int left = (gui.width - 236) / 2;
        int top = (gui.height - 190) / 2;
        int right = left + 236;
        GlStateManager.pushMatrix();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        minecraft.renderEngine.bindTexture(BACKGROUND);
        Gui.drawModalRectWithCustomSizedTexture(left, top, 0.0f, 0.0f, 236, 190, 256.0f, 256.0f);
        Gui.drawRect(left + 6, top + 5, right - 6, top + 25, 0xAA101018);
        Gui.drawRect(left + 6, top + 29, left + 78, top + 168, 0xAA101018);
        Gui.drawRect(left + 79, top + 29, right - 6, top + 168, 0xAA101018);
        Gui.drawRect(right - 54, top + 5, right - 7, top + 24, 0xAA302020);
        minecraft.fontRenderer.drawStringWithShadow("Astral Sorcery", left + 11, top + 11, 0xFFFFFF);
        minecraft.fontRenderer.drawStringWithShadow("Back", right - 45, top + 11, 0xFFFFFF);

        List<ResearchNode> chapters = getDocument().chapters;
        for (int i = 0; i < chapters.size() && i < 6; ++i) {
            int y = top + 31 + i * 22;
            if (i == state.chapter) {
                Gui.drawRect(left + 8, y, left + 76, y + 21, 0xAA665522);
            }
            ResearchNode chapter = chapters.get(i);
            drawItem(chapter.icon, left + 10, y + 3);
            minecraft.fontRenderer.drawString(trim(resolveText(chapter.title), 9), left + 30, y + 7, 0xFFFFFF);
        }

        ResearchNode chapter = selectedChapter(state);
        if (chapter != null) {
            for (int i = 0; i < chapter.children.size() && i < 6; ++i) {
                int y = top + 31 + i * 22;
                if (i == state.entry) {
                    Gui.drawRect(left + 81, y, right - 8, y + 21, 0xAA665522);
                }
                ResearchNode entry = chapter.children.get(i);
                drawItem(entry.icon, left + 83, y + 3);
                minecraft.fontRenderer.drawString(trim(resolveText(entry.title), 19), left + 103, y + 7, 0xFFFFFF);
            }
        }

        ResearchNode selected = selectedEntry(state);
        int textY = top + 174;
        if (selected != null) {
            for (String raw : selected.lines) {
                for (String line : minecraft.fontRenderer.listFormattedStringToWidth(resolveText(raw), 222)) {
                    if (textY > top + 260) {
                        break;
                    }
                    minecraft.fontRenderer.drawString(line, left + 7, textY, 0x202020);
                    textY += 10;
                }
                if (textY > top + 260) {
                    break;
                }
            }
        }
        GlStateManager.popMatrix();
    }

    private static void drawItem(String itemName, int x, int y) {
        ItemStack stack = createIconStack(itemName);
        if (stack == null) {
            stack = createIconStack(FALLBACK_ICON);
        }
        if (stack == null) {
            return;
        }
        RenderHelper.enableGUIStandardItemLighting();
        Minecraft.getMinecraft().getRenderItem().renderItemAndEffectIntoGUI(stack, x, y);
        RenderHelper.disableStandardItemLighting();
    }

    private static ItemStack createIconStack(String iconName) {
        if (iconName == null || iconName.trim().isEmpty()) {
            return null;
        }
        String registryName = iconName.trim();
        int metadata = 0;
        String[] parts = registryName.split(":");
        if (parts.length >= 3) {
            try {
                metadata = Integer.parseInt(parts[parts.length - 1]);
                registryName = parts[0] + ":" + parts[1];
            } catch (NumberFormatException ignored) {
                // The icon is a normal resource location with no metadata.
            }
        }
        Item item = Item.getByNameOrId(registryName);
        return item == null ? null : new ItemStack(item, 1, metadata);
    }

    private static String resolveText(String text) {
        if (text == null) {
            return "";
        }
        String value = text;
        if (value.startsWith("translate:")) {
            value = value.substring("translate:".length());
        }
        String translated = I18n.format(value);
        return translated.equals(value) ? value : translated;
    }

    private static String trim(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, Math.max(0, max - 1)) + "...";
    }

    private static final class BookState {
        private boolean open;
        private int chapter;
        private int entry;
    }

    private static final class ResearchDocument {
        private final List<ResearchNode> chapters;

        private ResearchDocument(List<ResearchNode> chapters) {
            this.chapters = chapters;
        }

        private static ResearchDocument empty() {
            return new ResearchDocument(new ArrayList<ResearchNode>());
        }
    }

    private static final class ResearchNode {
        private final String title;
        private final String icon;
        private final List<String> lines;
        private final List<ResearchNode> children;

        private ResearchNode(String title, String icon, List<String> lines) {
            this(title, icon, lines, new ArrayList<ResearchNode>());
        }

        private ResearchNode(String title, String icon, List<String> lines, List<ResearchNode> children) {
            this.title = title;
            this.icon = icon == null ? FALLBACK_ICON : icon;
            this.lines = lines == null ? new ArrayList<String>() : lines;
            this.children = children == null ? new ArrayList<ResearchNode>() : children;
        }
    }
}
