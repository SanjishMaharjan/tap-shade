package app.tapshade;

import java.util.ArrayList;
import java.util.List;

public class SpeechTextTest {
    public static void main(String[] args) {
        List<SpeechText.Item> items = new ArrayList<>();
        check("No notifications.", SpeechText.build(items));
        items.add(new SpeechText.Item("Chat", "Sam", "See  https://x.y/z now!"));
        check("1 notification. Chat. Sam. See link now!", SpeechText.build(items));
        items.set(0, new SpeechText.Item("", "Same", "Same"));
        check("1 notification. Same.", SpeechText.build(items));
        for (int i = 0; i < 6; i++) items.add(new SpeechText.Item("A", null, "b"));
        if (!SpeechText.build(items).endsWith(" And 2 more.")) throw new AssertionError(SpeechText.build(items));
        items.clear();
        items.add(new SpeechText.Item("A", "T", "word ".repeat(100)));
        if (SpeechText.build(items).length() > 200) throw new AssertionError("not shortened");
        System.out.println("SpeechText tests passed");
    }

    static void check(String want, String got) {
        if (!want.equals(got)) throw new AssertionError("want: " + want + "\n got: " + got);
    }
}
