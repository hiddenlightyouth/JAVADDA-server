package dev.hidly.javadda.blog.data.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 요즘 고민 하나와, 그 고민이 드러난 글의 아이디예요. 블로그 요약 안에 이 모양 그대로 저장해요. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BlogConcernDto {
    private String title;
    private String body;
    private List<String> posts;
}
