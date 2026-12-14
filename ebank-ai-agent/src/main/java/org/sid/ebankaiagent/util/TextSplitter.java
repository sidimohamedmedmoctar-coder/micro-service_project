package org.sid.ebankaiagent.util;

import java.util.ArrayList;
import java.util.List;

// Découpe une réponse trop longue (limites : 4096 caractères sur Telegram, 2000 sur Discord)
public final class TextSplitter {

    private TextSplitter() {
    }

    public static List<String> split(String text, int maxLength) {
        List<String> parts = new ArrayList<>();
        if (text == null || text.isBlank()) {
            parts.add("(réponse vide)");
            return parts;
        }
        for (int start = 0; start < text.length(); start += maxLength) {
            parts.add(text.substring(start, Math.min(text.length(), start + maxLength)));
        }
        return parts;
    }
}
