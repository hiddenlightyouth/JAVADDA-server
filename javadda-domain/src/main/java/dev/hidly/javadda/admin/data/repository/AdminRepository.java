package dev.hidly.javadda.admin.data.repository;

import dev.hidly.javadda.common.response.SliceResponseDto;
import dev.hidly.javadda.common.response.InvalidParameterException;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** 관리자 전용 조회를 모아요. JPQL과 정렬은 코드의 상수만 쓰고 검색어는 파라미터로 바인딩해요. */
@Repository
@RequiredArgsConstructor
public class AdminRepository {
    private final EntityManager em;
    public long count(String jpql) { return em.createQuery(jpql, Long.class).getSingleResult(); }
    public List<Object[]> rows(String jpql, Map<String, Object> params) {
        var query = em.createQuery(jpql, Object[].class);
        params.forEach(query::setParameter);
        return query.getResultList();
    }
    public <E> E find(Class<E> type, Object id) { return em.find(type, id); }
    public <E, T> SliceResponseDto<T> page(String jpql, Class<E> type, Map<String, Object> params,
                                           int page, int size, Function<E, T> mapper) {
        if (page < 0 || page > 100000 || size < 1 || size > 100) throw new InvalidParameterException();
        var query = em.createQuery(jpql, type);
        params.forEach(query::setParameter);
        List<E> rows = query.setFirstResult(page * size).setMaxResults(size + 1).getResultList();
        return new SliceResponseDto<>(rows.stream().limit(size).map(mapper).toList(), page, size, rows.size() > size);
    }
}
