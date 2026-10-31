package dev.hidly.javadda.common.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Slice;

import java.util.List;
import java.util.function.Function;

/** 한 쪽씩 읽는 목록이에요. 전체 수 대신 다음 쪽이 있는지(hasNext)만 알려줘요. 프론트엔드 `Slice`와 같은 모양이에요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SliceResponseDto<T> {
    private List<T> items;
    private int page;
    private int size;
    private boolean hasNext;

    public static <E, T> SliceResponseDto<T> of(Slice<E> slice, Function<E, T> mapper) {
        return SliceResponseDto.<T>builder()
                .items(slice.getContent().stream().map(mapper).toList())
                .page(slice.getNumber())
                .size(slice.getSize())
                .hasNext(slice.hasNext())
                .build();
    }
}
