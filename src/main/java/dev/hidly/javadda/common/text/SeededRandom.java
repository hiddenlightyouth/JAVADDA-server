package dev.hidly.javadda.common.text;

/**
 * 같은 글자로 같은 수를 내는 간단한 난수예요. 프론트엔드 목 자료(`seeded`)와 같은 계산이라
 * 같은 리포트를 다시 열어도 추세 그래프와 질문 확률이 바뀌지 않아요.
 */
public final class SeededRandom {
    private int h;

    public SeededRandom(String seed) {
        int hash = 0x811C9DC5;
        for (int i = 0; i < seed.length(); i++) {
            hash = (hash ^ seed.charAt(i)) * 16777619;
        }
        this.h = hash;
    }

    /** 0 이상 1 미만의 수 */
    public double next() {
        h ^= h << 13;
        h ^= h >>> 17;
        h ^= h << 5;
        return (Integer.toUnsignedLong(h) % 10000) / 10000.0;
    }
}
