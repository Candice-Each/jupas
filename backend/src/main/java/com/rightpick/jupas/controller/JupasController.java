package com.rightpick.jupas.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rightpick.jupas.dto.JupasDtos.*;
import com.rightpick.jupas.entity.ProgrammeDraft;
import com.rightpick.jupas.entity.QuestionnaireResponse;
import com.rightpick.jupas.repository.ProgrammeDraftRepository;
import com.rightpick.jupas.repository.ProgrammeRepository;
import com.rightpick.jupas.repository.QuestionnaireResponseRepository;
import com.rightpick.jupas.service.HiRagAdviceService;
import com.rightpick.jupas.service.DynamicWeightingService;
import com.rightpick.jupas.service.JupasRuleEngineService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/v1")
@CrossOrigin(origins = "*")
public class JupasController {

    private final JupasRuleEngineService engineService;
    private final DynamicWeightingService weightingService;
    private final ProgrammeDraftRepository draftRepo;
    private final QuestionnaireResponseRepository questionnaireRepo;
    private final ProgrammeRepository programmeRepo;
    private final HiRagAdviceService hiRagAdviceService;
    private final ObjectMapper objectMapper;

    public JupasController(
            JupasRuleEngineService engineService,
            DynamicWeightingService weightingService,
            ProgrammeDraftRepository draftRepo,
            QuestionnaireResponseRepository questionnaireRepo,
            ProgrammeRepository programmeRepo,
            HiRagAdviceService hiRagAdviceService,
            ObjectMapper objectMapper
    ) {
        this.engineService = engineService;
        this.weightingService = weightingService;
        this.draftRepo = draftRepo;
        this.questionnaireRepo = questionnaireRepo;
        this.programmeRepo = programmeRepo;
        this.hiRagAdviceService = hiRagAdviceService;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/jupas/weights-preview")
    public DynamicWeightProfile previewWeights(@RequestBody Map<String, Integer> workPriorityRanks) {
        return weightingService.computeProfile(workPriorityRanks);
    }

    @PostMapping("/jupas/gap-analysis")
    public Map<String, Object> gapAnalysis(@Valid @RequestBody StudentScoresRequest req) {
        return engineService.gapAnalysis(req);
    }

    @PostMapping("/jupas/simulate")
    public Map<String, Object> simulate(@Valid @RequestBody SimulateRequest req) {
        return engineService.simulate(req);
    }

    @PostMapping("/jupas/top20")
    public Map<String, Object> top20(
            @Valid @RequestBody StudentScoresRequest req,
            @RequestParam(defaultValue = "selectivity") String sortMode
    ) {
        return engineService.top20(req, sortMode);
    }

    @PostMapping("/jupas/eligible")
    public Map<String, Object> eligible(@Valid @RequestBody EligibleFilterRequest req) {
        return engineService.eligibleDirectory(req);
    }

    /**
     * 问卷提交接口（对应 Master1 / Google Form 必填项与 0-10 评分矩阵）
     * 自动入库 -> 根据 14 项工作重视度评分推导排位 -> 返回动态佔重与 Top 20 推荐
     */
    @PostMapping("/jupas/questionnaire/submit")
    public Map<String, Object> submitQuestionnaire(@Valid @RequestBody QuestionnaireSubmitRequest req) throws Exception {
        QuestionnaireResponse entity = new QuestionnaireResponse();
        entity.setEmail(req.email());
        entity.setFirstName(req.firstName());
        entity.setLastName(req.lastName());
        entity.setMaskedName(req.maskedName());
        entity.setUniversityName(req.universityName());
        entity.setSidPrefix(req.sidPrefix());
        entity.setProgrammeFullName(req.programmeFullName());
        entity.setJupasCode(req.jupasCode());
        entity.setEntryYear(req.entryYear());
        entity.setYearOfStudy(req.yearOfStudy());
        entity.setSiblingsCount(req.siblingsCount());
        entity.setDseGradesJson(objectMapper.writeValueAsString(req.dseGrades()));
        entity.setPhysicsTopicsJson(req.physicsTopics() != null ? objectMapper.writeValueAsString(req.physicsTopics()) : null);
        entity.setInterestFieldsJson(objectMapper.writeValueAsString(req.interestFields()));
        entity.setInterestSubjectsJson(objectMapper.writeValueAsString(req.interestSubjects()));
        entity.setUniOpinionsJson(req.uniOpinions() != null ? objectMapper.writeValueAsString(req.uniOpinions()) : null);
        entity.setUniLifeGoalsJson(req.uniLifeGoals() != null ? objectMapper.writeValueAsString(req.uniLifeGoals()) : null);
        entity.setDeptOpinionsJson(req.deptOpinions() != null ? objectMapper.writeValueAsString(req.deptOpinions()) : null);
        entity.setWorkPrioritiesJson(objectMapper.writeValueAsString(req.workPriorities()));
        entity.setGraduateSectionJson(req.graduateSection() != null ? objectMapper.writeValueAsString(req.graduateSection()) : null);
        if (req.personalityRatings() != null) {
            entity.setPersonalityW(req.personalityRatings().get("W"));
            entity.setPersonalityS(req.personalityRatings().get("S"));
            entity.setPersonalityC(req.personalityRatings().get("C"));
            entity.setPersonalityI(req.personalityRatings().get("I"));
            entity.setPersonalityR(req.personalityRatings().get("R"));
            entity.setPersonalityE(req.personalityRatings().get("E"));
        }
        QuestionnaireResponse saved = questionnaireRepo.save(entity);

        // 将 14 项「我最重視將來的工作/事業」(0-10) 按分数从高到低自动换算为排位 1, 2, 3...
        Map<String, Integer> derivedRanks = new LinkedHashMap<>();
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(req.workPriorities().entrySet());
        sorted.sort((a, b) -> Integer.compare(b.getValue() == null ? 0 : b.getValue(), a.getValue() == null ? 0 : a.getValue()));
        int rank = 1;
        for (Map.Entry<String, Integer> e : sorted) {
            derivedRanks.put(e.getKey(), rank++);
        }

        Map<String, Double> pScores = new HashMap<>();
        if (req.personalityRatings() != null) {
            req.personalityRatings().forEach((k, v) -> { if (v != null) pScores.put(k, v.doubleValue()); });
        }

        StudentScoresRequest evalReq = new StudentScoresRequest(
                req.dseGrades(), pScores, null, derivedRanks, List.of(), true
        );
        Map<String, Object> topRes = engineService.top20(evalReq);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("responseId", saved.getId());
        out.put("derivedWorkPriorityRanks", derivedRanks);
        out.putAll(topRes);
        return out;
    }

    @PostMapping("/admin/drafts")
    public ProgrammeDraft createDraft(@RequestBody DraftCreateRequest req) {
        ProgrammeDraft d = new ProgrammeDraft();
        d.setJupasCode(req.jupasCode());
        d.setSourceUrl(req.sourceUrl());
        d.setPayloadJson(req.payloadJson());
        d.setDiffSummaryJson(req.diffSummaryJson());
        d.setReviewStatus("DRAFT");
        return draftRepo.save(d);
    }

    @GetMapping("/admin/drafts")
    public List<ProgrammeDraft> listDrafts(@RequestParam(defaultValue = "DRAFT") String status) {
        return draftRepo.findByReviewStatus(status);
    }

    @PostMapping("/admin/drafts/{draftId}/approve")
    public ResponseEntity<Map<String, Object>> approveDraft(@PathVariable Long draftId, @RequestParam String reviewer) {
        return draftRepo.findById(draftId)
                .map(d -> {
                    d.setReviewStatus("APPROVED");
                    d.setReviewer(reviewer);
                    d.setReviewedAt(LocalDateTime.now());
                    draftRepo.save(d);
                    return ResponseEntity.ok(Map.<String, Object>of("status", "APPROVED", "draftId", draftId));
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * AI 升学顾问多轮追问接口（基于当前课程的真实算分结果 + 对话历史）
     */
    @PostMapping("/jupas/ai-chat")
    public ResponseEntity<Map<String, Object>> aiChat(@Valid @RequestBody AiChatRequest req) {
        return programmeRepo.findByJupasCode(req.jupasCode())
                .map(prog -> {
                    StudentScoresRequest evalReq = new StudentScoresRequest(
                            req.grades(), null, null, req.workPriorityRanks(), List.of(req.jupasCode()), false
                    );
                    ProgrammeEvalDto eval = engineService.evaluateProgramme(evalReq, prog);
                    String answer = hiRagAdviceService.chatFollowUp(eval, req.history(), req.question());
                    return ResponseEntity.ok(Map.<String, Object>of(
                            "jupasCode", prog.getJupasCode(),
                            "programmeName", prog.getNameZh() != null ? prog.getNameZh() : prog.getJupasCode(),
                            "answer", answer != null ? answer : "暂未获取到 AI 回复。"
                    ));
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
