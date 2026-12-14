package com.wally.coffee.client.guide;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.guide.GuideBook;
import com.wally.coffee.guide.GuideStacks;
import com.wally.coffee.registry.ModSpecies;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;

/**
 * The guide book on screen: it draws what GuideLayout lays out. Items are drawn by the game's item models, shrubs with
 * the sprite of their block state's model and effects with their own icons, so the pictures follow the game.
 *
 * <p>Arrow keys or page up and down turn pages, Home goes to the contents, up and down (or the wheel) scroll a side that
 * is too long, Tab and Enter work the tabs and links, and Esc or the inventory key closes.
 */
public final class GuideScreen extends Screen implements GuideLayout.Text {
    private int page;
    private final int[] scroll = new int[2];
    private GuideLayout.Frame frame;

    private GuideScreen() {
        super(Component.translatable("item.coffeebarista.guide_book"));
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new GuideScreen());
    }

    @Override
    public List<FormattedCharSequence> wrap(Component text, int width) {
        return this.font.split(text, width);
    }

    @Override
    public int width(FormattedCharSequence line) {
        return this.font.width(line);
    }

    @Override
    protected void init() {
        this.refresh();
    }

    // Lays the screen out again and replaces the buttons, keeping the focus on the same one
    private void refresh() {
        GuideLayout.Control focused = this.getFocused() instanceof GuideButton button ? button.control : null;
        this.frame = GuideLayout.of(this.width, this.height, this.page, this.scroll, this);
        System.arraycopy(this.frame.scroll(), 0, this.scroll, 0, 2);
        this.setFocused(null);
        this.clearWidgets();
        for (GuideLayout.Control control : this.frame.controls()) {
            GuideButton button = this.addRenderableWidget(new GuideButton(control));
            if (focused != null && focused.kind() == control.kind()
                    && (focused.page() == control.page() || control.kind() == GuideLayout.Kind.PREVIOUS || control.kind() == GuideLayout.Kind.NEXT)) {
                this.setFocused(button);
            }
        }
    }

    private void turnTo(int target) {
        int clamped = Math.clamp(target, 0, GuideLayout.pages() - 1);
        if (clamped != this.page) {
            this.page = clamped;
            this.scroll[0] = 0;
            this.scroll[1] = 0;
            this.refresh();
            this.triggerImmediateNarration(false);
        }
    }

    private boolean scrollSide(int side, int by) {
        int to = Math.clamp(this.scroll[side] + by, 0, this.frame.maxScroll()[side]);
        if (to == this.scroll[side]) {
            return false;
        }
        this.scroll[side] = to;
        this.refresh();
        return true;
    }

    private static void turnSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (this.minecraft.options.keyInventory.matches(key, scanCode)) {
            this.onClose();
            return true;
        }
        int turn = key == InputConstants.KEY_LEFT || key == InputConstants.KEY_PAGEUP ? -1
                : key == InputConstants.KEY_RIGHT || key == InputConstants.KEY_PAGEDOWN ? 1 : 0;
        if (turn != 0 || key == InputConstants.KEY_HOME) {
            int before = this.page;
            this.turnTo(turn == 0 ? 0 : this.page + turn);
            if (before != this.page) {
                turnSound();
            }
            return true;
        }
        if (key == InputConstants.KEY_UP || key == InputConstants.KEY_DOWN) {
            int by = key == InputConstants.KEY_UP ? -GuideLayout.LINE : GuideLayout.LINE;
            this.scrollSide(0, by);
            this.scrollSide(1, by);
            return true;
        }
        boolean handled = super.keyPressed(key, scanCode, modifiers);
        this.showFocused();
        return handled;
    }

    // Turning a page replaces the buttons, so a click must not leave one focused
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        if (handled) {
            this.setFocused(null);
        }
        return handled;
    }

    // A contents entry reached with Tab may be scrolled out of sight
    private void showFocused() {
        if (this.getFocused() instanceof GuideButton button && button.control.clip() != null) {
            GuideLayout.Rect rect = button.control.rect();
            GuideLayout.Rect view = button.control.clip();
            int by = rect.y() < view.y() ? rect.y() - view.y() : Math.max(0, rect.bottom() - view.bottom());
            this.scrollSide(view.equals(this.frame.views().get(0)) ? 0 : 1, by);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int side = mouseX < this.frame.views().get(1).x() - 4 ? 0 : 1;
        return this.scrollSide(side, (int) Math.round(-scrollY * GuideLayout.LINE * 2))
                || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public Component getNarrationMessage() {
        List<Component> parts = new ArrayList<>(List.of(this.title, GuideLayout.title(this.page)));
        if (this.page > 0) {
            GuideBook.Page shown = GuideBook.PAGES.get(this.page - 1);
            for (int point = 1; point <= shown.points(); point++) {
                parts.add(Component.translatable(shown.pointKey(point)));
            }
        }
        return CommonComponents.joinLines(parts.toArray(Component[]::new));
    }

    // The book is part of the background, so the buttons' focus rings are drawn over it. The world behind is only
    // darkened, as behind vanilla's books, not blurred.
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float a) {
        this.renderTransparentBackground(graphics);
        for (GuideLayout.Op op : this.frame.ops()) {
            clip(graphics, op.clip());
            GuideLayout.Rect rect = op.rect();
            switch (op) {
                case GuideLayout.Fill fill -> graphics.fill(rect.x(), rect.y(), rect.right(), rect.bottom(), fill.colour());
                case GuideLayout.Words words -> graphics.drawString(this.font, words.line(), rect.x(), rect.y(), words.colour(), false);
                case GuideLayout.Drawing drawing -> this.draw(graphics, drawing);
            }
            unclip(graphics, op.clip());
        }
    }

    private static void clip(GuiGraphics graphics, GuideLayout.Rect clip) {
        if (clip != null) {
            graphics.enableScissor(clip.x(), clip.y(), clip.right(), clip.bottom());
        }
    }

    private static void unclip(GuiGraphics graphics, GuideLayout.Rect clip) {
        if (clip != null) {
            graphics.disableScissor();
        }
    }

    private void draw(GuiGraphics graphics, GuideLayout.Drawing drawing) {
        GuideLayout.Rect rect = drawing.rect();
        // The see-through pixels of a texture stay see-through
        RenderSystem.enableBlend();
        switch (drawing.thing()) {
            case GuideBook.Item item -> {
                ItemStack stack = shown(item);
                // Item models draw at 16 pixels, so a larger picture scales them
                graphics.pose().pushPose();
                graphics.pose().translate(rect.x(), rect.y(), 0);
                graphics.pose().scale(rect.width() / 16.0F, rect.height() / 16.0F, 1.0F);
                graphics.renderItem(stack, 0, 0);
                graphics.pose().popPose();
            }
            case GuideBook.Shrub shrub -> graphics.blit(rect.x(), rect.y(), 0, rect.width(), rect.height(),
                    this.minecraft.getBlockRenderer().getBlockModelShaper().getParticleIcon(state(shrub)));
            case GuideBook.Art art -> graphics.blit(
                    ResourceLocation.fromNamespaceAndPath(CoffeeBarista.MODID, "textures/gui/guide/" + art.name() + ".png"),
                    rect.x(), rect.y(), 0, 0, rect.width(), rect.height(), rect.width(), rect.height());
            case GuideBook.Effect effect -> graphics.blit(rect.x(), rect.y(), 0, rect.width(), rect.height(),
                    BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.withDefaultNamespace(effect.id()))
                            .map(this.minecraft.getMobEffectTextures()::get).orElseThrow());
        }
        if (drawing.count() > 1) {
            String count = Integer.toString(drawing.count());
            // In front of the item, which is drawn towards the viewer
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 200);
            graphics.drawString(this.font, count, rect.right() + 1 - this.font.width(count), rect.bottom() - 7, -1, true);
            graphics.pose().popPose();
        }
    }

    // A tag's items take turns, a second each
    private static ItemStack shown(GuideBook.Item item) {
        List<ItemStack> stacks = GuideStacks.of(item);
        return stacks.isEmpty() ? ItemStack.EMPTY : stacks.get((int) (System.currentTimeMillis() / 1000 % stacks.size()));
    }

    private static BlockState state(GuideBook.Shrub shrub) {
        BlockState state = ModSpecies.all().stream().map(entry -> entry.plant().get().defaultBlockState())
                .filter(plant -> BuiltInRegistries.BLOCK.getKey(plant.getBlock()).getPath().startsWith(shrub.species() + "_"))
                .findFirst().orElseThrow();
        return with(with(state, "stage", shrub.stage()), "condition", shrub.condition());
    }

    private static BlockState with(BlockState state, String property, String value) {
        return with(state, state.getBlock().getStateDefinition().getProperty(property), value);
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
        return state.setValue(property, property.getValue(value.toLowerCase(Locale.ROOT)).orElseThrow());
    }

    private Component name(GuideBook.Thing thing) {
        return switch (thing) {
            case GuideBook.Item item -> shown(item).getHoverName();
            case GuideBook.Shrub shrub -> {
                Component stage = Component.translatable("coffeebarista.stage." + shrub.stage());
                Component block = state(shrub).getBlock().getName();
                yield CommonComponents.optionNameValue(block, shrub.condition().equals("healthy") ? stage
                        : Component.translatable("coffeebarista.condition." + shrub.condition()));
            }
            case GuideBook.Art art -> art.named() ? Component.translatable(art.nameKey()) : null;
            case GuideBook.Effect effect -> BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.withDefaultNamespace(effect.id()))
                    .map(found -> found.value().getDisplayName()).orElse(null);
        };
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float a) {
        super.render(graphics, mouseX, mouseY, a);
        Component tooltip = null;
        for (GuideLayout.Control control : this.frame.controls()) {
            if (control.kind() == GuideLayout.Kind.TAB && control.rect().contains(mouseX, mouseY)) {
                tooltip = control.label();
            }
        }
        for (GuideLayout.Op op : this.frame.ops()) {
            // A tab's icon has no clip and shows the chapter's name above instead
            if (op instanceof GuideLayout.Drawing drawing && drawing.clip() != null && drawing.clip().contains(mouseX, mouseY)
                    && drawing.rect().contains(mouseX, mouseY)) {
                tooltip = this.name(drawing.thing());
            }
        }
        if (tooltip != null) {
            graphics.renderTooltip(this.font, this.font.split(tooltip, Math.max(100, this.width / 2)), mouseX, mouseY);
        }
    }

    // A tab, page arrow or contents entry. The book draws their looks; this adds the hover and focus marks.
    private final class GuideButton extends AbstractButton {
        private final GuideLayout.Control control;

        private GuideButton(GuideLayout.Control control) {
            super(control.rect().x(), control.rect().y(), control.rect().width(), control.rect().height(), control.label());
            this.control = control;
        }

        @Override
        public void onPress() {
            GuideScreen.this.turnTo(this.control.page());
        }

        // An entry scrolled out of its side can't be clicked where it would have been
        @Override
        protected boolean clicked(double mouseX, double mouseY) {
            return this.isMouseOver(mouseX, mouseY);
        }

        @Override
        public boolean isMouseOver(double mouseX, double mouseY) {
            return super.isMouseOver(mouseX, mouseY) && (this.control.clip() == null || this.control.clip().contains(mouseX, mouseY));
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float a) {
            clip(graphics, this.control.clip());
            if (this.isFocused()) {
                // Two rings, so that the focus shows on paper and on leather alike
                graphics.renderOutline(this.getX(), this.getY(), this.getWidth(), this.getHeight(), 0xFF533B23);
                graphics.renderOutline(this.getX() + 1, this.getY() + 1, this.getWidth() - 2, this.getHeight() - 2, 0xFFF3DDB0);
            }
            if (this.isMouseOver(mouseX, mouseY)) {
                graphics.fill(this.getX(), this.getY(), this.getRight(), this.getBottom(), 0x33CFAC70);
            }
            unclip(graphics, this.control.clip());
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }

        @Override
        public void playDownSound(SoundManager sounds) {
            turnSound();
        }
    }
}
