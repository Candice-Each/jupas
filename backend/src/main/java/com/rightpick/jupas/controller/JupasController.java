package com.rightpick.jupas.controller;

import com.rightpick.jupas.dto.JupasDtos.*;
import com.rightpick.jupas.entity.ProgrammeDraft;
import com.rightpick.jupas.repository.ProgrammeDraftRepository;
import com.rightpick.jupas.service.DynamicWeightingService;
import com.rightpick.jupas.service.JupasRuleEngineService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/v1")
@CrossOrigin(origins = "*")
public class JupasController {

    private final JupasRuleEngineService engineService;
    private final DynamicWeightingService weightingService;
    private final ProgrammeDraftRepository draftRepo;

    public JupasController(
            JupasRuleEngineService engineService,
            DynamicWeightingService weightingService,
            ProgrammeDraftRepository draftRepo
    ) {
        this.engineService = engineService;
        this.weightingService = weightingService;
        this.draftRepo = draftRepo;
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
    public Map<String, Object> top20(@Valid @RequestBody StudentScoresRequest req) {
        return engineService.top20(req);
    }

    @PostMapping("/jupas/eligible")
    public Map<String, Object> eligible(@Valid @RequestBody EligibleFilterRequest req) {
        return engineService.eligibleDirectory(req);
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
}
