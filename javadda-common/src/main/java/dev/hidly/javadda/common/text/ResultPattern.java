package dev.hidly.javadda.common.text;

import java.util.regex.Pattern;

/**
 * 문장에 숫자로 된 성과(1.8초, 40%, 3배, 200명)가 있는지 봐요. EC2, N+1처럼 이름에 들어간 숫자는 성과로 보지 않아요.
 */
public final class ResultPattern {
    private static final Pattern MEASURED = Pattern.compile(
            "(?<![A-Za-z])\\d[\\d,.]*\\s*(%|퍼센트|배|초|ms|밀리초|분|시간|일|주|개월|년|명|건|개|회|번|원|만|천|억|MB|GB|KB|TB|TPS|QPS|RPS|x|X)");

    private ResultPattern() {
    }

    public static boolean hasResult(String text) {
        return text != null && MEASURED.matcher(text).find();
    }
}
