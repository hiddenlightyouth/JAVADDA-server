package dev.hidly.javadda.common.response;

import java.util.Arrays;

/**
 * 응답과 요청에 소문자 값(backend, coverLetter)으로 오가는 enum이에요. DB에는 enum 이름(BACKEND)으로 저장해요.
 */
public interface ApiEnum {
    String getValue();

    /** 값으로 enum을 찾아요. 대소문자는 가리지 않아요(AI가 첫 글자를 대문자로 쓸 때가 있어요). 없는 값이면 유효하지 않은 파라미터 오류예요. */
    static <E extends Enum<E> & ApiEnum> E from(Class<E> type, String value) {
        return Arrays.stream(type.getEnumConstants())
                .filter(item -> item.getValue().equalsIgnoreCase(value == null ? "" : value.strip()))
                .findFirst()
                .orElseThrow(InvalidParameterException::new);
    }

    /** 비어 있으면 null을 돌려줘요. 고르지 않아도 되는 필터에 써요. */
    static <E extends Enum<E> & ApiEnum> E fromNullable(Class<E> type, String value) {
        return value == null || value.isBlank() ? null : from(type, value);
    }
}
