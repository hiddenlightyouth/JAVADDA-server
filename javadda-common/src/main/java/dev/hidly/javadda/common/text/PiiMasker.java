package dev.hidly.javadda.common.text;

import java.util.regex.Pattern;

/** 서류를 AI에 보내기 전에 이메일, 전화번호, 주민등록번호를 가려요. */
public final class PiiMasker {
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern RESIDENT_ID = Pattern.compile("\\b\\d{6}\\s*-\\s*[1-8]\\d{6}\\b");
    private static final Pattern PHONE = Pattern.compile("(\\+82[\\s-]?|\\b0)(1[016789]|2|[3-6][1-5])[\\s.-]?\\d{3,4}[\\s.-]?\\d{4}\\b");

    private PiiMasker() {
    }

    public static String mask(String text) {
        if (text == null) {
            return "";
        }
        String masked = EMAIL.matcher(text).replaceAll("[이메일]");
        masked = RESIDENT_ID.matcher(masked).replaceAll("[주민등록번호]");
        return PHONE.matcher(masked).replaceAll("[전화번호]");
    }
}
