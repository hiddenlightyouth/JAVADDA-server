package dev.hidly.javadda.progress.service;

import dev.hidly.javadda.progress.data.dto.ProgressResponseDto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * 일 하나의 진행률이에요. 단계(stage)마다 진행률 구간을 정하고, 단계 안에서는 0에서 1의 비율(fraction)로 채워요.
 * 진행률은 줄어들지 않아요. 저장은 1% 이상 바뀌었거나 단계가 바뀌었을 때만 해서 Redis에 자주 쓰지 않아요.
 *
 * 단계 이름: waiting(시작 전), queued(리포트 대기), reading(서류 글자 꺼내기), analyzing(AI가 서류 읽기),
 * preparing(자료 모으기), calculating(적합도 계산), writing(AI가 리포트 쓰기), reviewing(AI가 서류 검증),
 * writingQuestions(AI가 예상 질문 만들기), grading(AI가 답변 채점), saving(저장), done
 */
public class Progress {
    private static final long MIN_WRITE_GAP_MS = 200;

    private final Consumer<ProgressResponseDto> sink;
    private String stage = "waiting";
    private int start;
    private int end;
    private int current;
    private String status = "running";
    private long lastWrite;
    private int lastWritten = -1;
    private String lastStage = "";
    /** 이 진행률을 그대로 따라 보여줄 다른 진행률이에요. 같은 일을 기다리는 다른 요청이 붙어요(SingleFlight). */
    private final List<Progress> mirrors = new CopyOnWriteArrayList<>();

    Progress(Consumer<ProgressResponseDto> sink) {
        this.sink = sink;
    }

    /** 진행률을 남기지 않는 빈 진행률이에요. 화면이 진행률을 묻지 않은 요청에 써요. */
    public static Progress none() {
        return new Progress(null);
    }

    /** 새 단계를 시작해요. 이 단계는 start%에서 end%까지예요. */
    public synchronized Progress stage(String name, int from, int to) {
        this.stage = name;
        this.start = Math.max(current, from);
        this.end = Math.max(this.start, to);
        this.current = this.start;
        write(true);
        return this;
    }

    /** 지금 단계를 이만큼(0에서 1) 했어요. */
    public synchronized void fraction(double value) {
        if (!"running".equals(status)) {
            return;
        }
        double clamped = Math.max(0, Math.min(1, value));
        int next = start + (int) Math.floor((end - start) * clamped);
        if (next > current) {
            current = next;
            write(false);
        }
    }

    public synchronized void complete() {
        current = 100;
        stage = "done";
        status = "done";
        write(true);
    }

    public synchronized void fail() {
        if ("done".equals(status)) {
            return;
        }
        status = "failed";
        write(true);
    }

    public synchronized int current() {
        return current;
    }

    /** 이 일의 진행률을 other에도 그대로 보여줘요. 이미 진행된 값부터 바로 알려요. */
    public void mirrorTo(Progress other) {
        if (other == this) {
            return;
        }
        mirrors.add(other);
        String stageNow;
        int currentNow;
        synchronized (this) {
            stageNow = stage;
            currentNow = current;
        }
        other.follow(stageNow, currentNow);
    }

    private synchronized void follow(String nextStage, int value) {
        if (!"running".equals(status)) {
            return;
        }
        stage = nextStage;
        start = Math.max(current, value);
        end = Math.max(start, end);
        current = Math.max(current, value);
        write(false);
    }

    /**
     * 지금 단계를 count개의 일로 나눠요. 나눈 일이 저마다 0에서 1을 알리면, 이 단계는 그 평균만큼 차요.
     * AI를 여러 번 나란히 부를 때 써요. 나눈 진행률의 단계나 끝은 이 진행률에 영향이 없어요.
     */
    public List<Progress> split(int count) {
        double[] parts = new double[Math.max(1, count)];
        List<Progress> children = new ArrayList<>();
        for (int index = 0; index < parts.length; index++) {
            int slot = index;
            children.add(new Progress(null) {
                @Override
                public void fraction(double value) {
                    double average;
                    synchronized (parts) {
                        parts[slot] = Math.max(parts[slot], Math.max(0, Math.min(1, value)));
                        double sum = 0;
                        for (double part : parts) {
                            sum += part;
                        }
                        average = sum / parts.length;
                    }
                    Progress.this.fraction(average);
                }
            });
        }
        return children;
    }

    private void write(boolean force) {
        if (sink == null && mirrors.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        boolean changed = current != lastWritten || !stage.equals(lastStage);
        if (!changed && !force) {
            return;
        }
        if (!force && now - lastWrite < MIN_WRITE_GAP_MS) {
            return;
        }
        lastWrite = now;
        lastWritten = current;
        lastStage = stage;
        if (sink != null) {
            try {
                sink.accept(ProgressResponseDto.builder()
                        .progress(current)
                        .stage(stage)
                        .status(status)
                        .updatedAt(LocalDateTime.now())
                        .build());
            } catch (RuntimeException ignored) {
                // 진행률을 못 남겨도 본래 일은 계속해요.
            }
        }
        // 따라 보여주는 쪽은 진행 중인 값만 받아요. 끝(done, failed)은 그쪽 요청이 스스로 남겨요.
        if ("running".equals(status)) {
            for (Progress mirror : mirrors) {
                mirror.follow(stage, current);
            }
        }
    }
}
