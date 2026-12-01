package app.tapshade;

import java.util.List;

/** Turns notifications into sentences. No Android code, so it can be tested anywhere. */
final class SpeechText {
    static final int MAX_ITEMS = 5;
    private static final int MAX_BODY = 160;
    private SpeechText() {}

    static final class Item {
        final String app, title, body;
        Item(String app, String title, String body) {
            this.app = clean(app);
            this.title = clean(title);
            this.body = clean(body);
        }
    }

    static String build(List<Item> newestFirst) {
        if (newestFirst.isEmpty()) return "No notifications.";
        int total = newestFirst.size();
        StringBuilder out = new StringBuilder();
        out.append(total).append(total == 1 ? " notification." : " notifications.");
        for (Item item : newestFirst.subList(0, Math.min(total, MAX_ITEMS))) {
            sentence(out, item.app);
            sentence(out, item.title);
            if (!item.body.equals(item.title)) sentence(out, shorten(item.body));
        }
        if (total > MAX_ITEMS) out.append(" And ").append(total - MAX_ITEMS).append(" more.");
        return out.toString();
    }

    private static void sentence(StringBuilder out, String text) {
        if (text.isEmpty()) return;
        out.append(' ').append(text);
        if (".!?".indexOf(text.charAt(text.length() - 1)) < 0) out.append('.');
    }

    private static String shorten(String text) {
        if (text.length() <= MAX_BODY) return text;
        int cut = text.lastIndexOf(' ', MAX_BODY);
        return text.substring(0, cut > 0 ? cut : MAX_BODY);
    }

    private static String clean(String text) {
        return text == null ? "" : text.replaceAll("https?://\\S+", "link").replaceAll("\\s+", " ").trim();
    }
}
