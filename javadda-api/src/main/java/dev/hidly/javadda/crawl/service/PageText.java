package dev.hidly.javadda.crawl.service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * HTML에서 사람이 읽는 글자를 꺼내요. 화면을 스크립트로 그리는 페이지(Next.js)는 __NEXT_DATA__ 안의 긴 글도 모아요.
 */
public final class PageText {
    private static final Pattern NEXT_DATA = Pattern.compile("(?is)<script[^>]+id=\"__NEXT_DATA__\"[^>]*>(.*?)</script>");
    private static final Pattern SCRIPT_OR_STYLE = Pattern.compile("(?is)<(script|style|noscript|svg|nav|header|footer)[^>]*>.*?</\\1>");
    private static final Pattern BLOCK_TAG = Pattern.compile("(?i)</?(p|div|br|li|h[1-6]|tr|section|article|ul|ol)[^>]*>");
    private static final Pattern TAG = Pattern.compile("<[^>]+>");
    private static final int MIN_JSON_TEXT = 30;

    private PageText() {
    }

    /** HTML 조각(공고 본문)을 글자로 바꿔요. */
    public static String fromHtml(String html) {
        if (html == null) {
            return "";
        }
        String text = SCRIPT_OR_STYLE.matcher(unescape(html)).replaceAll(" ");
        text = BLOCK_TAG.matcher(text).replaceAll("\n");
        text = TAG.matcher(text).replaceAll(" ");
        return unescape(text).replaceAll("[ \\t\\x0B\\f\\r]+", " ").replaceAll("\\n\\s*\\n+", "\n").strip();
    }

    /** 페이지 전체에서 글자를 꺼내요. */
    public static String fromPage(String html, ObjectMapper objectMapper) {
        StringBuilder text = new StringBuilder(fromHtml(html));
        Matcher matcher = NEXT_DATA.matcher(html == null ? "" : html);
        if (matcher.find()) {
            try {
                List<String> strings = new ArrayList<>();
                collect(objectMapper.readTree(matcher.group(1)), strings);
                text.append('\n').append(String.join("\n", strings));
            } catch (RuntimeException ignored) {
                // 읽지 못하면 보이는 글자만 써요.
            }
        }
        return text.toString();
    }

    /** JSON 안의 긴 글(본문)만 모아요. 주소와 짧은 이름은 빼요. */
    public static void collect(JsonNode node, List<String> out) {
        if (node == null) {
            return;
        }
        if (node.isString()) {
            String value = node.asString("");
            if (value.length() >= MIN_JSON_TEXT && !value.startsWith("http") && !value.startsWith("{")) {
                out.add(fromHtml(value));
            }
        } else if (node.isArray() || node.isObject()) {
            for (JsonNode child : node) {
                collect(child, out);
            }
        }
    }

    public static String limit(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max);
    }

    private static String unescape(String text) {
        return text.replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&#x27;", "'")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&");
    }
}
