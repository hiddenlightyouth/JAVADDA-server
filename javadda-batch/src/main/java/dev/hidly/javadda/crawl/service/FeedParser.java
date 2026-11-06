package dev.hidly.javadda.crawl.service;

import dev.hidly.javadda.crawl.service.source.CrawlDates;
import dev.hidly.javadda.infra.crawl.CrawlException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * RSS와 Atom 피드를 읽어요. DOCTYPE과 외부 엔티티를 막아서 XML로 서버 파일을 읽게 하는 공격(XXE)을 받지 않아요.
 */
public final class FeedParser {
    private FeedParser() {
    }

    public record FeedItem(String title, String url, LocalDateTime publishedAt, String content) {
    }

    public static List<FeedItem> parse(String xml) {
        Document document = document(xml);
        List<FeedItem> items = new ArrayList<>();
        NodeList rss = document.getElementsByTagName("item");
        for (int i = 0; i < rss.getLength(); i++) {
            Element item = (Element) rss.item(i);
            String content = text(item, "content:encoded");
            items.add(new FeedItem(
                    text(item, "title"),
                    text(item, "link"),
                    CrawlDates.parseFeed(text(item, "pubDate")),
                    content.isBlank() ? text(item, "description") : content));
        }
        NodeList atom = document.getElementsByTagName("entry");
        for (int i = 0; i < atom.getLength(); i++) {
            Element entry = (Element) atom.item(i);
            String published = text(entry, "published");
            String content = text(entry, "content");
            items.add(new FeedItem(
                    text(entry, "title"),
                    atomLink(entry),
                    CrawlDates.parseFeed(published.isBlank() ? text(entry, "updated") : published),
                    content.isBlank() ? text(entry, "summary") : content));
        }
        return items.stream().filter(item -> !item.title().isBlank() && item.url().startsWith("https://")).toList();
    }

    /** XML 1.0에 쓸 수 없는 글자예요. 미디엄 피드에 가끔 섞여 와서 읽기 전에 지워요. */
    private static final java.util.regex.Pattern INVALID_XML =
            java.util.regex.Pattern.compile("[^\\x09\\x0A\\x0D\\x20-\\uD7FF\\uE000-\\uFFFD\\x{10000}-\\x{10FFFF}]");

    /** 외부에서 받은 XML을 안전하게 읽어요. 고용24 응답도 이걸로 읽어요. */
    public static Document document(String raw) {
        String xml = INVALID_XML.matcher(raw == null ? "" : raw).replaceAll("");
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            return builder.parse(new InputSource(new StringReader(xml)));
        } catch (Exception e) {
            throw new CrawlException("피드를 읽지 못했어요: " + e.getMessage());
        }
    }

    private static String text(Element parent, String tag) {
        NodeList nodes = parent.getElementsByTagName(tag);
        for (int i = 0; i < nodes.getLength(); i++) {
            Node node = nodes.item(i);
            // 바로 아래 자식만 봐요(item 안의 다른 요소에 같은 이름이 있을 수 있어요).
            if (node.getParentNode() == parent) {
                return node.getTextContent() == null ? "" : node.getTextContent().strip();
            }
        }
        return "";
    }

    private static String atomLink(Element entry) {
        NodeList links = entry.getElementsByTagName("link");
        String first = "";
        for (int i = 0; i < links.getLength(); i++) {
            Element link = (Element) links.item(i);
            if (link.getParentNode() != entry) {
                continue;
            }
            String href = link.getAttribute("href");
            String rel = link.getAttribute("rel");
            if (rel.isEmpty() || rel.equals("alternate")) {
                return href;
            }
            if (first.isEmpty()) {
                first = href;
            }
        }
        return first;
    }
}
