package com.wally.coffee.client.guide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonParser;
import com.wally.coffee.guide.GuideBook;

import net.minecraft.client.StringSplitter;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

// Where the guide screen puts everything, at screens from the smallest the game scales to (320x240) up, with vanilla's
// font, with wider fonts and with translations much longer than the English: nothing overlaps, nothing is off the screen
// or wider than its side, and whatever does not fit a side can be scrolled to.
class GuideLayoutTest {
    private static final int[][] SCREENS = {{320, 240}, {321, 241}, {427, 240}, {320, 360}, {480, 270}, {640, 360}, {960, 540}, {1920, 1080}};
    private static final Map<String, String> ENGLISH = new HashMap<>();
    // How many times over each translation is repeated, to stand in for a longer language
    private static int length = 1;
    private static Language previous;

    // How far vanilla's default font moves for each character in 26.3, the glyph and a pixel of spacing
    private static final Map<Integer, Integer> ADVANCES = new HashMap<>();

    static {
        advance(2, "!',.:;i|");
        advance(3, "`l•");
        advance(4, " \"()*I[]t{}");
        advance(5, "<>fk°");
        advance(6, "#$%&+-/0123456789=?ABCDEFGHJKLMNOPQRSTUVWXYZ\\^_abcdeghjmnopqrsuvwxyzé");
        advance(7, "@~«»");
    }

    private static void advance(int pixels, String characters) {
        characters.codePoints().forEach(c -> ADVANCES.put(c, pixels));
    }

    // A font of vanilla's widths, or with every character {@code every} pixels wide (Force Unicode Font and other
    // scripts have their own widths; full-width characters are 9)
    private record Font(int every) implements GuideLayout.Text {
        private float glyph(int codepoint, Style style) {
            int advance = this.every > 0 ? this.every : ADVANCES.getOrDefault(codepoint, 6);
            return advance + (style.isBold() ? 1 : 0);
        }

        @Override
        public List<FormattedCharSequence> wrap(Component text, int width) {
            return new StringSplitter(this::glyph).splitLines(text, width, Style.EMPTY).stream()
                    .map(line -> Language.getInstance().getVisualOrder(line)).toList();
        }

        @Override
        public int width(FormattedCharSequence line) {
            float[] width = {0};
            line.accept((position, style, codepoint) -> {
                width[0] += this.glyph(codepoint, style);
                return true;
            });
            return (int) width[0];
        }
    }

    private static final Font[] FONTS = {new Font(0), new Font(5), new Font(9)};

    @BeforeAll
    static void load() throws IOException {
        try (InputStream in = GuideLayoutTest.class.getResourceAsStream("/assets/coffeebarista/lang/en_us.json")) {
            JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().entrySet()
                    .forEach(entry -> ENGLISH.put(entry.getKey(), entry.getValue().getAsString()));
        }
        previous = Language.getInstance();
        Language.inject(new Language() {
            @Override
            public String getOrDefault(String key, String fallback) {
                String text = ENGLISH.get(key);
                return text == null ? fallback : (text + " ").repeat(length).strip();
            }

            @Override
            public boolean has(String key) {
                return ENGLISH.containsKey(key);
            }

            @Override
            public boolean isDefaultRightToLeft() {
                return false;
            }

            @Override
            public FormattedCharSequence getVisualOrder(FormattedText text) {
                return previous.getVisualOrder(text);
            }
        });
    }

    @AfterAll
    static void restore() {
        length = 1;
        Language.inject(previous);
    }

    @Test
    void nothingOverlapsOrLeavesTheScreen() {
        List<String> problems = new ArrayList<>();
        for (int times : new int[] {1, 3}) {
            length = times;
            for (Font font : FONTS) {
                for (int[] screen : SCREENS) {
                    for (int page = 0; page < GuideLayout.pages(); page++) {
                        String where = screen[0] + "x" + screen[1] + " page " + page + " font " + font.every() + " length x" + times;
                        check(problems, where, screen, GuideLayout.of(screen[0], screen[1], page, new int[2], font));
                    }
                }
            }
        }
        length = 1;
        assertTrue(problems.isEmpty(), problems.size() + " problems, first:\n" + String.join("\n", problems.subList(0, Math.min(20, problems.size()))));
    }

    private static void check(List<String> problems, String where, int[] screen, GuideLayout.Frame frame) {
        GuideLayout.Rect whole = new GuideLayout.Rect(0, 0, screen[0], screen[1]);
        for (GuideLayout.Rect view : frame.views()) {
            if (!inside(view, frame.book())) {
                problems.add(where + ": a side leaves the book");
            }
        }
        List<GuideLayout.Op> solid = new ArrayList<>();
        for (GuideLayout.Op op : frame.ops()) {
            GuideLayout.Rect rect = op.rect();
            GuideLayout.Rect clip = op.clip();
            if (clip == null) {
                if (!inside(rect, whole)) {
                    problems.add(where + ": off the screen " + rect);
                }
            } else {
                // Sideways it must fit; downwards it must be where scrolling can bring it
                int side = frame.views().indexOf(clip);
                if (rect.x() < clip.x() || rect.right() > clip.right() || rect.y() < clip.y()
                        || rect.bottom() > clip.bottom() + frame.maxScroll()[side]) {
                    problems.add(where + ": out of reach " + rect + " in " + clip);
                }
            }
            if (!(op instanceof GuideLayout.Fill)) {
                solid.add(op);
            }
        }
        for (int i = 0; i < solid.size(); i++) {
            for (int j = i + 1; j < solid.size(); j++) {
                GuideLayout.Op a = solid.get(i);
                GuideLayout.Op b = solid.get(j);
                // Within one side, everything counts; otherwise only what is not scissored away
                boolean sameSide = a.clip() != null && a.clip().equals(b.clip());
                if (sameSide ? a.rect().overlaps(b.rect()) : seen(a) != null && seen(b) != null && seen(a).overlaps(seen(b))) {
                    problems.add(where + ": overlap " + solid.get(i).rect() + " and " + solid.get(j).rect());
                }
            }
        }
        List<GuideLayout.Control> controls = frame.controls();
        for (int i = 0; i < controls.size(); i++) {
            GuideLayout.Rect rect = controls.get(i).rect();
            if (controls.get(i).clip() == null && !inside(rect, whole)) {
                problems.add(where + ": control off the screen " + rect);
            }
            for (int j = i + 1; j < controls.size(); j++) {
                boolean sameSide = controls.get(i).clip() != null && controls.get(i).clip().equals(controls.get(j).clip());
                GuideLayout.Rect one = sameSide ? rect : shown(controls.get(i));
                GuideLayout.Rect other = sameSide ? controls.get(j).rect() : shown(controls.get(j));
                if (one != null && other != null && one.overlaps(other)) {
                    problems.add(where + ": controls overlap " + rect + " and " + controls.get(j).rect());
                }
            }
        }
    }

    private static GuideLayout.Rect shown(GuideLayout.Control control) {
        return seen(new GuideLayout.Fill(control.rect(), 0, control.clip()));
    }

    // The part of something that shows: all of it, or what its side's scissor leaves
    private static GuideLayout.Rect seen(GuideLayout.Op op) {
        GuideLayout.Rect rect = op.rect();
        GuideLayout.Rect clip = op.clip();
        if (clip == null) {
            return rect;
        }
        if (!rect.overlaps(clip)) {
            return null;
        }
        int x = Math.max(rect.x(), clip.x());
        int y = Math.max(rect.y(), clip.y());
        return new GuideLayout.Rect(x, y, Math.min(rect.right(), clip.right()) - x, Math.min(rect.bottom(), clip.bottom()) - y);
    }

    private static boolean inside(GuideLayout.Rect rect, GuideLayout.Rect outer) {
        return rect.x() >= outer.x() && rect.y() >= outer.y() && rect.right() <= outer.right() && rect.bottom() <= outer.bottom();
    }

    // In English with vanilla's font, the smallest screen shows every page whole
    @Test
    void englishNeedsNoScrollingOnTheSmallestScreen() {
        List<String> scrolling = new ArrayList<>();
        for (int page = 0; page < GuideLayout.pages(); page++) {
            int[] max = GuideLayout.of(320, 240, page, new int[2], FONTS[0]).maxScroll();
            if (max[0] > 0 || max[1] > 0) {
                scrolling.add("page " + page + " by " + max[0] + " and " + max[1]);
            }
        }
        assertEquals(List.of(), scrolling);
    }

    // Longer text is wrapped and scrolled, never dropped: every word of every point is laid out
    @Test
    void longTextScrollsAndKeepsEveryWord() {
        length = 6;
        try {
            boolean scrolled = false;
            for (int page = 1; page < GuideLayout.pages(); page++) {
                GuideLayout.Frame frame = GuideLayout.of(320, 240, page, new int[2], FONTS[0]);
                scrolled |= frame.maxScroll()[0] > 0;
                StringBuilder drawn = new StringBuilder();
                for (GuideLayout.Op op : frame.ops()) {
                    if (op instanceof GuideLayout.Words words && words.clip() == frame.views().get(0)) {
                        words.line().accept((position, style, codepoint) -> {
                            drawn.appendCodePoint(codepoint);
                            return true;
                        });
                        drawn.append(' ');
                    }
                }
                GuideBook.Page shown = GuideBook.PAGES.get(page - 1);
                String all = drawn.toString().replaceAll("[ •]", "");
                for (int point = 1; point <= shown.points(); point++) {
                    String text = Component.translatable(shown.pointKey(point)).getString().replace(" ", "");
                    assertTrue(all.contains(text), "page " + page + " lost part of point " + point + ": " + text);
                }
            }
            assertTrue(scrolled, "text six times as long scrolls");
            GuideLayout.Frame end = GuideLayout.of(320, 240, 1, new int[] {100000, 100000}, FONTS[0]);
            assertEquals(end.maxScroll()[0], end.scroll()[0], "scrolling stops at the end");
        } finally {
            length = 1;
        }
    }

    @Test
    void tabsContentsAndArrowsLeadToTheRightPages() {
        GuideLayout.Frame contents = GuideLayout.of(320, 240, 0, new int[2], FONTS[0]);
        List<Integer> chapters = GuideBook.chapters();
        assertEquals(chapters, pages(contents, GuideLayout.Kind.ENTRY));
        List<Integer> tabs = new ArrayList<>(List.of(0));
        tabs.addAll(chapters);
        assertEquals(tabs, pages(contents, GuideLayout.Kind.TAB));
        assertEquals(List.of(), pages(contents, GuideLayout.Kind.PREVIOUS));
        assertEquals(List.of(1), pages(contents, GuideLayout.Kind.NEXT));
        int last = GuideLayout.pages() - 1;
        GuideLayout.Frame end = GuideLayout.of(320, 240, last, new int[2], FONTS[0]);
        assertEquals(List.of(last - 1), pages(end, GuideLayout.Kind.PREVIOUS));
        assertEquals(List.of(), pages(end, GuideLayout.Kind.NEXT));
    }

    private static List<Integer> pages(GuideLayout.Frame frame, GuideLayout.Kind kind) {
        return frame.controls().stream().filter(control -> control.kind() == kind).map(GuideLayout.Control::page).toList();
    }
}
