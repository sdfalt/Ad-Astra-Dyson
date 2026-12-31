package itprojection.client;

import itprojection.Reference;
import blusunrize.immersiveengineering.api.multiblocks.MultiblockHandler;
import blusunrize.immersiveengineering.api.multiblocks.MultiblockHandler.IMultiblock;
import blusunrize.immersiveengineering.api.multiblocks.TemplateMultiblock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

public class ProjectionScreen extends Screen {
    private static final int ROW_HEIGHT = 20;
    private static final int ROW_WIDTH = 220;
    private static final int VISIBLE_ROWS = 9;
    private static final int TAB_WIDTH = 78;
    private static final int TAB_HEIGHT = 18;
    private static final int TAB_GAP = 4;
    private final List<Entry> allEntries = new ArrayList<>();
    private final List<Entry> shown = new ArrayList<>();
    private String selectedMod;
    private int scroll;

    private static String modLabel(String ns) {
        String key = "desc.itprojection.info.projection.mod." + ns;
        String translated = Component.translatable(key).getString();
        return !translated.equals(key)
                ? translated
                : ModList.get().getModContainerById(ns).map(c -> c.getModInfo().getDisplayName()).orElse(ns);
    }

    public ProjectionScreen() {
        super(Component.translatable("desc.itprojection.info.projection.pick"));
    }

    @Override
    protected void init() {
        this.allEntries.clear();
        for (IMultiblock multiblock : MultiblockHandler.getMultiblocks()) {
            TemplateMultiblock template = ProjectionState.asTemplate(multiblock);
            if (template != null) {
                ResourceLocation id = multiblock.getUniqueName();
                String mod = id == null ? "" : id.getNamespace();
                this.allEntries.add(new Entry(template, multiblock.getDisplayName().getString(), mod));
            }
        }
        this.allEntries.sort(Comparator.comparing(Entry::mod).thenComparing(Entry::name));
        if (this.selectedMod != null && !this.mods().contains(this.selectedMod)) {
            this.selectedMod = null;
        }
        this.scroll = 0;
        Reference.LOGGER.info("[projection] {} entries across mods {}", this.allEntries.size(), this.mods());
        this.rebuild();
    }

    private List<String> mods() {
        Map<String, Boolean> seen = new LinkedHashMap<>();
        for (Entry entry : this.allEntries) {
            if (!entry.mod().isEmpty()) {
                seen.put(entry.mod(), Boolean.TRUE);
            }
        }
        return List.copyOf(seen.keySet());
    }

    private void rebuild() {
        this.clearWidgets();
        List<String> mods = this.mods();
        if (mods.size() > 1) {
            this.rebuildTabs(mods);
        }
        this.shown.clear();
        for (Entry entry : this.allEntries) {
            if (this.selectedMod == null || this.selectedMod.equals(entry.mod())) {
                this.shown.add(entry);
            }
        }
        this.scroll = Math.max(0, Math.min(this.scroll, Math.max(0, this.shown.size() - VISIBLE_ROWS)));
        int left = (this.width - ROW_WIDTH) / 2;
        int top = this.listTop();
        int last = Math.min(this.shown.size(), this.scroll + VISIBLE_ROWS);
        for (int i = this.scroll; i < last; i++) {
            Entry entry = this.shown.get(i);
            boolean current = ProjectionState.selected() == entry.template();
            String label = entry.name() + (current ? " \u2714" : "");
            this.addRenderableWidget(Button.builder(Component.literal(label), b -> this.select(entry))
                    .bounds(left, top + (i - this.scroll) * ROW_HEIGHT, ROW_WIDTH, 18).build());
        }
        this.addRenderableWidget(Button.builder(
                        Component.translatable("desc.itprojection.info.projection.clear"), b -> {
                            ProjectionState.clear();
                            this.onClose();
                        })
                .bounds(left, top + 180 + 6, ROW_WIDTH, 18).build());
    }

    private void rebuildTabs(List<String> mods) {
        List<String> tabs = new ArrayList<>();
        tabs.add(null);
        tabs.addAll(mods);
        int perRow = this.tabsPerRow();
        int columns = Math.min(perRow, tabs.size());
        int x0 = (this.width - (columns * (TAB_WIDTH + TAB_GAP) - TAB_GAP)) / 2;
        for (int i = 0; i < tabs.size(); i++) {
            String mod = tabs.get(i);
            boolean active = Objects.equals(mod, this.selectedMod);
            String label = (mod == null
                    ? Component.translatable("desc.itprojection.info.projection.allMods").getString()
                    : modLabel(mod)) + (active ? " \u2714" : "");
            int x = x0 + i % perRow * (TAB_WIDTH + TAB_GAP);
            int y = this.tabTop() + i / perRow * 22;
            this.addRenderableWidget(Button.builder(Component.literal(label), b -> {
                this.selectedMod = mod;
                this.scroll = 0;
                this.rebuild();
            }).bounds(x, y, TAB_WIDTH, TAB_HEIGHT).build());
        }
    }

    private int tabTop() {
        return 30;
    }

    private int tabsPerRow() {
        return Math.max(1, (this.width - 20 + TAB_GAP) / (TAB_WIDTH + TAB_GAP));
    }

    private int tabRows() {
        int mods = this.mods().size();
        if (mods <= 1) {
            return 0;
        }
        int tabs = mods + 1;
        return (tabs + this.tabsPerRow() - 1) / this.tabsPerRow();
    }

    private int listTop() {
        return this.tabTop() + this.tabRows() * 22 + 8;
    }

    private void select(Entry entry) {
        ProjectionState.select(entry.template(), entry.name());
        this.onClose();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int max = Math.max(0, this.shown.size() - VISIBLE_ROWS);
        int next = Math.max(0, Math.min(max, this.scroll - (int) Math.signum(scrollY)));
        if (next != this.scroll) {
            this.scroll = next;
            this.rebuild();
        }
        return true;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 14, 16777215);
        if (this.shown.size() > VISIBLE_ROWS) {
            graphics.drawCenteredString(this.font,
                    Component.translatable("desc.itprojection.info.projection.scroll",
                            this.scroll + 1, Math.min(this.shown.size(), this.scroll + VISIBLE_ROWS), this.shown.size()),
                    this.width / 2, this.height - 24, 10526880);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private record Entry(TemplateMultiblock template, String name, String mod) {
    }
}
