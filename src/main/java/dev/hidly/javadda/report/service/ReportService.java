package dev.hidly.javadda.report.service;

import dev.hidly.javadda.ai.service.AiService;
import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.posting.data.entity.JobPosting;
import dev.hidly.javadda.posting.service.PostingService;
import dev.hidly.javadda.progress.service.ProgressService;
import dev.hidly.javadda.report.data.dto.ReportRequestDto;
import dev.hidly.javadda.report.data.dto.ReportResponseDto;
import dev.hidly.javadda.report.data.dto.ReportSummaryResponseDto;
import dev.hidly.javadda.report.data.entity.AnalysisReport;
import dev.hidly.javadda.report.data.enums.ReportStatus;
import dev.hidly.javadda.report.data.exception.ReportNotFoundException;
import dev.hidly.javadda.report.data.exception.ReportNotReadyException;
import dev.hidly.javadda.report.data.repository.AnalysisReportRepository;
import dev.hidly.javadda.resume.data.entity.Resume;
import dev.hidly.javadda.resume.data.exception.ResumeNotFoundException;
import dev.hidly.javadda.resume.data.exception.ResumeSkillsEmptyException;
import dev.hidly.javadda.resume.service.ResumeService;
import dev.hidly.javadda.user.data.entity.User;
import dev.hidly.javadda.user.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReportService {
    private final AnalysisReportRepository analysisReportRepository;
    private final AuthService authService;
    private final PostingService postingService;
    private final ResumeService resumeService;
    private final ApplicationEventPublisher eventPublisher;
    private final AiService aiService;
    private final ProgressService progressService;

    // ---------- 다른 도메인이 쓰는 조회 ----------

    private AnalysisReport getReportEntity(User user, Long id) {
        return analysisReportRepository.findByIdAndUser(id, user)
                .orElseThrow(ReportNotFoundException::new);
    }

    /** 다 만든 리포트예요. 서류 검증과 예상 질문은 done인 리포트로만 해요. */
    @Transactional(readOnly = true)
    public AnalysisReport getDoneReportEntity(User user, Long id) {
        AnalysisReport report = getReportEntity(user, id);
        if (report.getStatus() != ReportStatus.DONE) {
            throw new ReportNotReadyException();
        }
        return report;
    }

    // ---------- API ----------

    /**
     * 공고를 진단해요. 같은 공고를 같은 서류로 이미 진단했으면 그 리포트를 돌려주고, 아니면 pending 리포트를 만들어요.
     * 같은 공고를 같은 서류로 만든 예전 리포트(만들지 못한 것)는 새 리포트가 대신하고, 다른 서류로 만든 리포트는 그대로 둬요.
     */
    @Transactional
    public GlobalResponse<ReportResponseDto> createReport(String email, ReportRequestDto reportRequestDto, String aiModel) {
        String model = aiService.resolve(aiModel).map(AiService.AiModel::id).orElse(null);
        User user = authService.getUserEntity(email);
        JobPosting posting = postingService.getPostingEntity(reportRequestDto.getPostingId());
        Resume resume = (reportRequestDto.getResumeId() == null
                ? resumeService.findPrimaryResume(user)
                : resumeService.findResume(user, reportRequestDto.getResumeId()))
                .orElseThrow(ResumeNotFoundException::new);
        if (resume.getSkills().isEmpty()) {
            throw new ResumeSkillsEmptyException();
        }

        AnalysisReport report = analysisReportRepository
                .findFirstByUserAndPostingAndResumeIdAndStatusNot(user, posting, resume.getId(), ReportStatus.FAILED)
                .orElseGet(() -> startReport(user, posting, resume, model));

        return GlobalResponse.ok(ReportResponseDto.from(report));
    }

    /** 같은 공고를 지금의 대표 이력서로 다시 진단해요. 대표가 없으면 그 리포트를 만든 서류로 해요. 다시 진단한 리포트는 새 리포트가 대신해요. */
    @Transactional
    public GlobalResponse<ReportResponseDto> rerunReport(String email, Long id, String aiModel) {
        String model = aiService.resolve(aiModel).map(AiService.AiModel::id).orElse(null);
        User user = authService.getUserEntity(email);
        AnalysisReport previous = getReportEntity(user, id);
        Resume resume = resumeService.findPrimaryResume(user)
                .or(() -> resumeService.findResume(user, previous.getResumeId()))
                .orElseThrow(ResumeNotFoundException::new);
        if (resume.getSkills().isEmpty()) {
            throw new ResumeSkillsEmptyException();
        }

        analysisReportRepository.delete(previous);
        return GlobalResponse.ok(ReportResponseDto.from(startReport(user, previous.getPosting(), resume, model)));
    }

    private AnalysisReport startReport(User user, JobPosting posting, Resume resume, String aiModel) {
        analysisReportRepository.deleteAll(analysisReportRepository.findAllByUserAndPostingAndResumeId(user, posting, resume.getId()));

        AnalysisReport report = analysisReportRepository.save(
                AnalysisReport.builder()
                        .user(user)
                        .posting(posting)
                        .resumeId(resume.getId())
                        .status(ReportStatus.PENDING)
                        .aiModel(aiModel)
                        .createdAt(LocalDateTime.now())
                        .build()
        );
        progressService.forReport(report.getId()).stage("queued", 0, 5);
        eventPublisher.publishEvent(new ReportRequestedEvent(report.getId()));
        log.info("[startReport] 리포트 생성 시작: {} (공고 {}, 서류 {})", report.getId(), posting.getId(), resume.getId());

        return report;
    }

    @Transactional(readOnly = true)
    public GlobalResponse<List<ReportSummaryResponseDto>> getReports(String email) {
        User user = authService.getUserEntity(email);

        return GlobalResponse.ok(
                analysisReportRepository.findAllByUserOrderByCreatedAtDescIdDesc(user).stream()
                        .map(ReportSummaryResponseDto::from)
                        .toList()
        );
    }

    @Transactional(readOnly = true)
    public GlobalResponse<ReportResponseDto> getReport(String email, Long id) {
        User user = authService.getUserEntity(email);
        AnalysisReport report = getReportEntity(user, id);
        return GlobalResponse.ok(ReportResponseDto.from(report,
                report.getStatus() == ReportStatus.DONE ? null : progressService.findReport(report.getId()).orElse(null)));
    }

    @Transactional
    public GlobalResponse<Void> deleteReport(String email, Long id) {
        User user = authService.getUserEntity(email);
        analysisReportRepository.delete(getReportEntity(user, id));
        return GlobalResponse.ok();
    }
}
