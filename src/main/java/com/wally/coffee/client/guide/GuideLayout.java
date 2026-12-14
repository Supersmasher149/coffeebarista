package com.wally.coffee.client.guide;

import java.util.ArrayList;
import java.util.List;

import com.wally.coffee.guide.GuideBook;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Where everything in the guide goes: a screen size, a page and how far each side is scrolled in, a list of things to
 * draw and to click out. It draws nothing and touches no client class, so GuideLayoutTest runs it headless.
 *
 * <p>The book is an open two-page spread with chapter tabs down its right edge, and fits the smallest screen the game
 * scales to (320x240). Text is wrapped to its page, and a side with more on it than it holds scrolls; nothing is cut.
 */
public final class GuideLayout {
    /** The font, as far as layout needs it. */
    public interface Text {
        List<FormattedCharSequence> wrap(Component text, int width);

        int width(FormattedCharSequence line);
    }

    public record Rect(int x, int y, int width, int height) {
        public int right() {
            return this.x + this.width;
        }

        public int bottom() {
            return this.y + this.height;
        }

        public boolean contains(double px, double py) {
            return px >= this.x && px < this.right() && py >= this.y && py < this.bottom();
        }

        public boolean overlaps(Rect other) {
            return this.x < other.right() && other.x < this.right() && this.y < other.bottom() && other.y < this.bottom();
        }

        Rect down(int by) {
            return new Rect(this.x, this.y + by, this.width, this.height);
        }
    }

    /** Something to draw. A non-null clip is the scrolling side it belongs to; the frame of the book has none. */
    public sealed interface Op {
        Rect rect();

        Rect clip();
    }

    public record Fill(Rect rect, int colour, Rect clip) implements Op {}

    public record Words(FormattedCharSequence line, Rect rect, int colour, Rect clip) implements Op {}

    /** A thing drawn to fill {@code rect}; a count above 1 is written over its corner. */
    public record Drawing(GuideBook.Thing thing, Rect rect, int count, Rect clip) implements Op {}

    public enum Kind { TAB, PREVIOUS, NEXT, ENTRY }

    /** Something to click or reach with the keyboard, which turns to {@code page}. */
    public record Control(Kind kind, int page, Rect rect, Component label, Rect clip) {}

    /** The laid-out screen. {@code views}, {@code scroll} and {@code maxScroll} are the left side's then the right's. */
    public record Frame(List<Op> ops, List<Control> controls, Rect book, List<Rect> views, int[] scroll, int[] maxScroll) {}

    static final int LINE = 10;
    private static final int MARGIN = 4;
    private static final int MAX_WIDTH = 360;
    private static final int MAX_HEIGHT = 232;
    private static final int TAB_WIDTH = 20;
    private static final int TAB_HEIGHT = 17;
    private static final int COVER = 5;
    private static final int SPINE = 4;
    private static final int FOOTER = 19;

    // Tier 1 of design/crimson-foundry.md: leather and paper, with brass as the only accent
    private static final int LEATHER = 0xFF4A2E1B;
    private static final int LEATHER_DARK = 0xFF2A190E;
    private static final int PAPER = 0xFFEEE5D5;
    private static final int PAPER_SHADE = 0xFFC9B99E;
    private static final int PAPER_LIGHT = 0xFFF6EFE3;
    private static final int BRASS = 0xFFCFAC70;
    private static final int BRASS_DEEP = 0xFF533B23;
    private static final int INK = 0xFF292B2D;

    private final List<Op> ops = new ArrayList<>();
    private final List<Control> controls = new ArrayList<>();
    private final Text text;

    private GuideLayout(Text text) {
        this.text = text;
    }

    /** The number of pages: the contents, then {@link GuideBook#PAGES}. */
    public static int pages() {
        return GuideBook.PAGES.size() + 1;
    }

    public static Frame of(int screenWidth, int screenHeight, int page, int[] scroll, Text text) {
        return new GuideLayout(text).lay(screenWidth, screenHeight, page, scroll);
    }

    private Frame lay(int screenWidth, int screenHeight, int page, int[] wanted) {
        int width = Math.min(screenWidth - 2 * MARGIN - TAB_WIDTH, MAX_WIDTH);
        int height = Math.min(screenHeight - 2 * MARGIN, MAX_HEIGHT);
        Rect book = new Rect((screenWidth - width - TAB_WIDTH) / 2, (screenHeight - height) / 2, width, height);
        int pageWidth = (width - 2 * COVER - SPINE) / 2;
        Rect left = new Rect(book.x() + COVER, book.y() + COVER, pageWidth, height - 2 * COVER);
        Rect right = new Rect(left.right() + SPINE, left.y(), pageWidth, left.height());
        this.cover(book, left, right);
        this.tabs(book, page);

        List<Rect> views = List.of(view(left), view(right));
        Side first = new Side(views.get(0));
        Side second = new Side(views.get(1));
        if (page == 0) {
            this.contents(first, second);
        } else {
            GuideBook.Page shown = GuideBook.PAGES.get(page - 1);
            this.words(first, shown);
            shown.pictures().forEach(picture -> this.picture(second, picture));
        }
        int[] scroll = new int[2];
        int[] max = new int[2];
        Side[] sides = {first, second};
        for (int i = 0; i < 2; i++) {
            max[i] = Math.max(0, sides[i].height - views.get(i).height());
            scroll[i] = Math.clamp(wanted[i], 0, max[i]);
            sides[i].place(scroll[i]);
            this.scrollbar(views.get(i), sides[i].height, scroll[i], max[i]);
        }
        this.footer(book, left, right, page);
        return new Frame(List.copyOf(this.ops), List.copyOf(this.controls), book, views, scroll, max);
    }

    // The part of a page that holds its content, clear of the footer and the scrollbar
    private static Rect view(Rect page) {
        return new Rect(page.x() + 5, page.y() + 5, page.width() - 12, page.height() - 5 - FOOTER);
    }

    private void fill(int x, int y, int width, int height, int colour) {
        this.ops.add(new Fill(new Rect(x, y, width, height), colour, null));
    }

    private void cover(Rect book, Rect left, Rect right) {
        this.fill(book.x(), book.y(), book.width(), book.height(), LEATHER_DARK);
        this.fill(book.x() + 1, book.y() + 1, book.width() - 2, book.height() - 2, LEATHER);
        // Brass corners
        for (int x : new int[] {book.x() + 1, book.right() - 9}) {
            for (int y : new int[] {book.y() + 1, book.bottom() - 9}) {
                boolean atLeft = x == book.x() + 1;
                boolean atTop = y == book.y() + 1;
                this.fill(x, atTop ? y : y + 5, 8, 3, BRASS);
                this.fill(atLeft ? x : x + 5, y, 3, 8, BRASS);
            }
        }
        for (Rect page : List.of(left, right)) {
            this.fill(page.x() - 1, page.y() - 1, page.width() + 2, page.height() + 2, PAPER_SHADE);
            this.fill(page.x(), page.y(), page.width(), page.height(), PAPER);
        }
        this.fill(left.right() - 3, left.y(), 3, left.height(), PAPER_SHADE);
        this.fill(right.x(), right.y(), 3, right.height(), PAPER_SHADE);
        this.fill(left.right() + 1, left.y(), 2, left.height(), LEATHER_DARK);
    }

    // The contents, then a tab for each chapter; the one holding the open page is paper-coloured, like part of it
    private void tabs(Rect book, int page) {
        List<Integer> chapters = new ArrayList<>(List.of(0));
        chapters.addAll(GuideBook.chapters());
        int open = chapters.stream().filter(start -> start <= page).mapToInt(Integer::intValue).max().orElse(0);
        int y = book.y() + (book.height() - chapters.size() * TAB_HEIGHT) / 2;
        for (int chapter : chapters) {
            Rect tab = new Rect(book.right(), y, TAB_WIDTH, TAB_HEIGHT - 1);
            this.fill(tab.x(), tab.y(), tab.width(), tab.height(), LEATHER_DARK);
            this.fill(tab.x(), tab.y() + 1, tab.width() - 1, tab.height() - 2, chapter == open ? PAPER_LIGHT : PAPER_SHADE);
            if (chapter == open) {
                this.fill(tab.x(), tab.y() + 1, 2, tab.height() - 2, BRASS);
            }
            GuideBook.Thing icon = chapter == 0 ? GuideBook.ICON : GuideBook.PAGES.get(chapter - 1).icon();
            this.ops.add(new Drawing(icon, new Rect(tab.x() + 2, tab.y(), 16, 16), 1, null));
            this.controls.add(new Control(Kind.TAB, chapter, tab, title(chapter), null));
            y += TAB_HEIGHT;
        }
    }

    /** The heading of a page. */
    public static Component title(int page) {
        return Component.translatable(page == 0 ? GuideBook.TITLE_KEY : GuideBook.PAGES.get(page - 1).titleKey());
    }

    private void footer(Rect book, Rect left, Rect right, int page) {
        int y = book.bottom() - COVER - 15;
        if (page > 0) {
            this.arrow(Kind.PREVIOUS, page - 1, new Rect(left.x() + 4, y, 16, 13), "<");
        }
        if (page < pages() - 1) {
            this.arrow(Kind.NEXT, page + 1, new Rect(right.right() - 20, y, 16, 13), ">");
        }
        Component number = Component.literal(page + 1 + " / " + pages());
        FormattedCharSequence line = this.text.wrap(number, left.width()).getFirst();
        int width = this.text.width(line);
        this.ops.add(new Words(line, new Rect(left.x() + (left.width() - width) / 2, y + 3, width, 9), BRASS_DEEP, null));
    }

    private void arrow(Kind kind, int page, Rect rect, String glyph) {
        this.fill(rect.x(), rect.y(), rect.width(), rect.height(), BRASS_DEEP);
        this.fill(rect.x() + 1, rect.y() + 1, rect.width() - 2, rect.height() - 2, BRASS);
        FormattedCharSequence line = this.text.wrap(Component.literal(glyph), 100).getFirst();
        int width = this.text.width(line);
        this.ops.add(new Words(line, new Rect(rect.x() + (rect.width() - width) / 2, rect.y() + 3, width, 9), INK, null));
        Component label = Component.translatable(kind == Kind.NEXT ? "spectatorMenu.next_page" : "spectatorMenu.previous_page");
        this.controls.add(new Control(kind, page, rect, label, null));
    }

    private void scrollbar(Rect view, int height, int scroll, int max) {
        if (max > 0) {
            int thumb = Math.max(12, view.height() * view.height() / height);
            this.fill(view.right() + 2, view.y(), 2, view.height(), PAPER_SHADE);
            this.fill(view.right() + 2, view.y() + (view.height() - thumb) * scroll / max, 2, thumb, BRASS_DEEP);
        }
    }

    // One side of the spread, filled from the top down; positions are those of an unscrolled page until placed
    private final class Side {
        private final Rect view;
        private final List<Op> content = new ArrayList<>();
        private final List<Control> entries = new ArrayList<>();
        private int height;

        private Side(Rect view) {
            this.view = view;
        }

        private void gap(int pixels) {
            if (this.height > 0) {
                this.height += pixels;
            }
        }

        private int y() {
            return this.view.y() + this.height;
        }

        // Wrapped lines from x, which is from the left of the view; returns how tall they are
        private int write(Component component, int x, int y, int colour, boolean centred) {
            List<FormattedCharSequence> lines = GuideLayout.this.text.wrap(component, this.view.width() - x);
            int drawn = 0;
            for (FormattedCharSequence line : lines) {
                int width = GuideLayout.this.text.width(line);
                int left = this.view.x() + x + (centred ? Math.max(0, (this.view.width() - x - width) / 2) : 0);
                this.content.add(new Words(line, new Rect(left, y + drawn, width, 9), colour, this.view));
                drawn += LINE;
            }
            return drawn;
        }

        private void draw(GuideBook.Thing thing, Rect rect, int count) {
            this.content.add(new Drawing(thing, rect, count, this.view));
        }

        private void box(Rect rect, int colour) {
            this.content.add(new Fill(rect, colour, this.view));
        }

        private void heading(GuideBook.Thing icon, Component title) {
            this.draw(icon, new Rect(this.view.x(), this.y(), 16, 16), 1);
            int lines = this.write(title.copy().withStyle(ChatFormatting.BOLD), 20, this.y() + 4, BRASS_DEEP, false);
            this.height += Math.max(16, lines + 4);
            this.box(new Rect(this.view.x(), this.y() + 2, this.view.width(), 1), BRASS);
            this.height += 3;
        }

        private void place(int scroll) {
            for (Op op : this.content) {
                Rect moved = op.rect().down(-scroll);
                GuideLayout.this.ops.add(switch (op) {
                    case Fill fill -> new Fill(moved, fill.colour(), fill.clip());
                    case Words words -> new Words(words.line(), moved, words.colour(), words.clip());
                    case Drawing drawing -> new Drawing(drawing.thing(), moved, drawing.count(), drawing.clip());
                });
            }
            for (Control entry : this.entries) {
                GuideLayout.this.controls.add(new Control(entry.kind(), entry.page(), entry.rect().down(-scroll), entry.label(), entry.clip()));
            }
        }
    }

    // The chapters, half a side each, as an icon and a name to click
    private void contents(Side left, Side right) {
        left.heading(GuideBook.ICON, title(0));
        // The right side starts level with the left's first entry
        right.height = left.height;
        List<Integer> chapters = GuideBook.chapters();
        int half = (chapters.size() + 1) / 2;
        for (int i = 0; i < chapters.size(); i++) {
            Side side = i < half ? left : right;
            int page = chapters.get(i);
            side.gap(i == half ? 6 : 4);
            if (i == 0) {
                side.gap(2);
            }
            int y = side.y();
            side.draw(GuideBook.PAGES.get(page - 1).icon(), new Rect(side.view.x(), y, 16, 16), 1);
            Component label = Component.literal(i + 1 + ". ").append(title(page));
            int lines = side.write(label, 20, y + 4, INK, false);
            int height = Math.max(16, lines + 6);
            side.entries.add(new Control(Kind.ENTRY, page, new Rect(side.view.x(), y, side.view.width(), height), title(page), side.view));
            side.height += height;
        }
    }

    private void words(Side side, GuideBook.Page page) {
        side.heading(page.icon(), Component.translatable(page.titleKey()));
        for (int point = 1; point <= page.points(); point++) {
            side.gap(point == 1 ? 4 : 5);
            side.write(Component.literal("•"), 0, side.y(), BRASS_DEEP, false);
            // Indented past the bullet, however wide this font makes it
            int indent = this.text.width(this.text.wrap(Component.literal("•"), 100).getFirst()) + 3;
            side.height += side.write(Component.translatable(page.pointKey(point)), indent, side.y(), INK, false);
        }
    }

    private void picture(Side side, GuideBook.Picture picture) {
        side.gap(7);
        switch (picture) {
            case GuideBook.Row row -> this.row(side, row);
            case GuideBook.Craft craft -> this.craft(side, craft);
        }
    }

    private void row(Side side, GuideBook.Row row) {
        if (!row.caption().isEmpty()) {
            side.height += side.write(Component.translatable(row.captionKey()), 0, side.y(), BRASS_DEEP, true) + 1;
        }
        int size = row.large() ? 24 : 18;
        // Break into lines that fit, then centre each
        List<List<GuideBook.Thing>> lines = new ArrayList<>();
        int used = 0;
        for (GuideBook.Thing thing : row.things()) {
            int width = width(thing, size);
            if (lines.isEmpty() || used + width > side.view.width()) {
                lines.add(new ArrayList<>());
                used = 0;
            }
            lines.getLast().add(thing);
            used += width;
        }
        for (List<GuideBook.Thing> line : lines) {
            int x = side.view.x() + (side.view.width() - line.stream().mapToInt(thing -> width(thing, size)).sum()) / 2;
            for (GuideBook.Thing thing : line) {
                if (isArrow(thing)) {
                    side.draw(thing, new Rect(x, side.y() + (size - 12) / 2, 12, 12), 1);
                } else {
                    int drawn = size - 2;
                    side.draw(thing, new Rect(x + 1, side.y() + 1, drawn, drawn), 1);
                }
                x += width(thing, size);
            }
            side.height += size;
        }
    }

    private static boolean isArrow(GuideBook.Thing thing) {
        return thing instanceof GuideBook.Art art && !art.named();
    }

    private static int width(GuideBook.Thing thing, int size) {
        return isArrow(thing) ? 12 : size;
    }

    // A 3x3 grid, an arrow and the result, centred
    private void craft(Side side, GuideBook.Craft craft) {
        int slot = 18;
        int x = side.view.x() + (side.view.width() - (3 * slot + 18 + slot + 2)) / 2;
        int y = side.y();
        for (int i = 0; i < 9; i++) {
            int column = i % 3;
            int row = i / 3;
            Rect cell = new Rect(x + column * slot, y + row * slot, slot, slot);
            slot(side, cell);
            int index = row * craft.width() + column;
            if (column < craft.width() && index < craft.slots().size() && !craft.slots().get(index).isEmpty()) {
                side.draw(GuideBook.item(craft.slots().get(index)), new Rect(cell.x() + 1, cell.y() + 1, 16, 16), 1);
            }
        }
        side.draw(new GuideBook.Art("arrow"), new Rect(x + 3 * slot + 2, y + slot + 1, 14, 14), 1);
        Rect result = new Rect(x + 3 * slot + 18, y + slot - 1, slot + 2, slot + 2);
        slot(side, result);
        side.draw(GuideBook.item(craft.result()), new Rect(result.x() + 2, result.y() + 2, 16, 16), craft.count());
        side.height += 3 * slot;
    }

    private static void slot(Side side, Rect cell) {
        side.box(new Rect(cell.x(), cell.y(), cell.width(), cell.height()), PAPER_SHADE);
        side.box(new Rect(cell.x() + 1, cell.y() + 1, cell.width() - 2, cell.height() - 2), PAPER_LIGHT);
    }
}
