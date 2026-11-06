package dev.hidly.javadda.common.text;

/**
 * 낱말 끝소리에 맞춰 조사를 골라 붙여요. "Kafka를", "MySQL을"처럼 "을(를)" 없이 자연스럽게 써요.
 * 영어와 숫자는 읽는 소리로 어림해요. 대문자 약어는 마지막 글자의 이름(엘, 엠, 엔, 알)으로 봐요.
 */
public final class Josa {
    private Josa() {
    }

    public static String eulReul(String word) {
        return word + (hasBatchim(word) ? "을" : "를");
    }

    public static String iGa(String word) {
        return word + (hasBatchim(word) ? "이" : "가");
    }

    public static String eunNeun(String word) {
        return word + (hasBatchim(word) ? "은" : "는");
    }

    public static String gwaWa(String word) {
        return word + (hasBatchim(word) ? "과" : "와");
    }

    /** "~이에요"와 "~예요" */
    public static String ieyo(String word) {
        return word + (hasBatchim(word) ? "이에요" : "예요");
    }

    static boolean hasBatchim(String word) {
        String trimmed = word == null ? "" : word.strip();
        if (trimmed.isEmpty()) {
            return false;
        }
        char last = trimmed.charAt(trimmed.length() - 1);
        if (last >= 0xAC00 && last <= 0xD7A3) {
            return (last - 0xAC00) % 28 != 0;
        }
        if (Character.isDigit(last)) {
            // 영, 일, 삼, 육, 칠, 팔, 십(0)은 받침이 있어요.
            return "013678".indexOf(last) >= 0;
        }
        if (Character.isLetter(last)) {
            boolean acronym = trimmed.length() <= 4 && trimmed.equals(trimmed.toUpperCase());
            char lower = Character.toLowerCase(last);
            if (acronym) {
                return "lmnr".indexOf(lower) >= 0;
            }
            if (trimmed.toLowerCase().endsWith("ng")) {
                return true;
            }
            return "lmn".indexOf(lower) >= 0;
        }
        return false;
    }
}
