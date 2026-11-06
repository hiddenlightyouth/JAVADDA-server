package dev.hidly.javadda.infra.redis;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.stereotype.Component;
import java.time.Duration;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class RedisService {
    private final RedisTemplate<String, Object> redisTemplate;
    private final ValueOperations<String, Object> values;

    public RedisService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.values = redisTemplate.opsForValue();
    }

    public void setValues(String key, String data) {
        values.set(key, data);
    }

    public void setValues(String key, String data, Duration duration) {
        values.set(key, data, duration);
    }

    /** 키가 없을 때만 써요. 썼으면 true예요. 여러 서버가 한 일을 하나만 하게 할 때 써요. */
    public boolean setIfAbsent(String key, String data, Duration duration) {
        return Boolean.TRUE.equals(values.setIfAbsent(key, data, duration));
    }

    public Object getValues(String key) {
        return values.get(key);
    }

    /** 값을 읽으면서 바로 지워요. 한 번만 쓰는 코드를 두 요청이 같이 쓰지 못하게 해요. */
    public Object getAndDelete(String key) {
        return values.getAndDelete(key);
    }

    public void deleteValues(String key) {
        redisTemplate.delete(key);
    }

    public boolean hasKey(String key) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(key));
    }

    /** 집합(Set)에 값을 더해요. 계정마다 로그인한 기기 아이디를 모아 둘 때 써요. */
    public void addToSet(String key, String value) {
        redisTemplate.opsForSet().add(key, value);
    }

    public Set<String> getSetMembers(String key) {
        Set<Object> members = redisTemplate.opsForSet().members(key);
        return members == null ? Set.of() : members.stream().map(Object::toString).collect(Collectors.toSet());
    }

    public void removeFromSet(String key, String value) {
        redisTemplate.opsForSet().remove(key, value);
    }

    /** 키가 사라질 때까지 남은 시간을 다시 정해요. */
    public void expire(String key, Duration duration) {
        redisTemplate.expire(key, duration);
    }
}
