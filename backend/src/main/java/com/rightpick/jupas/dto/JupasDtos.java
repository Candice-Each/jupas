package com.rightpick.jupas.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;

public class JupasDtos {

    public static final String DISCLAIMER =
            "数据基于历年收生统计，仅供参考，最终收生要求及计分方法以各大学及 JUPAS 官方最新公布为准。";

    public record StudentScoresRequest(
            @NotEmpty Map<String, String> grades,
            Map<String, Double> personalityScores,
            // 11 维度配合度分（0-100），用于按「佔重」表计算综合匹配分；可选
            Map<String, Double> dimensionScores,
            // 工作元素重要性排序（数字越小越重要，例如 {"高薪": 1, "快樂": 2, "成為專業人士": 3}）
            Map<String, Integer> workPriorityRanks,
            @Size(max = 20) List<String> targetJupasCodes,
            Boolean includeAiAdvice
    ) {}

    public record CalculationStep(
            String subject,
            String rawGrade,
            Double convertedScore,
            double weight,
            Double weightedScore,
            String role
    ) {}

    public record DynamicWeightProfile(
            Map<String, Integer> rawWeights,
            Map<String, Double> normalizedPct,
            int totalWeight,
            boolean prioritizeProfessionalProgrammes,
            List<String> triggeredRules
    ) {}

    public record ProgrammeEvalDto(
            String jupasCode,
            String institution,
            String nameZh,
            Integer categoryId,
            String calculationMethodName,
            Boolean eligible,
            List<String> notes,
            Double weightedTotal,
            List<CalculationStep> steps,
            Double median,
            Double lowerQuartile,
            Double gapToMedian,
            String gapStatus,
            Boolean professionalBoostApplied,
            Double compositeRankScore,
            Double maxPossibleScore,
            Double selectivityPct,
            String aiAdvice
    ) {}

    public record SimulateRequest(
            StudentScoresRequest baseInput,
            @NotEmpty Map<String, Integer> adjustments
    ) {}

    public record SimulateDiffDto(
            String jupasCode,
            String nameZh,
            Double beforeTotal,
            Double afterTotal,
            String beforeStatus,
            String afterStatus,
            List<CalculationStep> afterSteps
    ) {}

    public record EligibleFilterRequest(
            StudentScoresRequest studentInput,
            String institution,
            Integer categoryId,
            String sortBy
    ) {}

    public record DraftCreateRequest(
            String jupasCode,
            String sourceUrl,
            String payloadJson,
            String diffSummaryJson
    ) {}

    public record QuestionnaireSubmitRequest(
            @jakarta.validation.constraints.NotBlank String email,
            @jakarta.validation.constraints.NotBlank String firstName,
            @jakarta.validation.constraints.NotBlank String lastName,
            @jakarta.validation.constraints.NotBlank String maskedName,
            String universityName,
            String sidPrefix,
            String programmeFullName,
            String jupasCode,
            String entryYear,
            String yearOfStudy,
            String siblingsCount,
            @NotEmpty Map<String, String> dseGrades,
            Map<String, Integer> physicsTopics,
            @NotEmpty Map<String, Integer> interestFields,
            @NotEmpty Map<String, Integer> interestSubjects,
            Map<String, Integer> uniOpinions,
            Map<String, Integer> uniLifeGoals,
            Map<String, Integer> deptOpinions,
            @NotEmpty Map<String, Integer> workPriorities,
            Map<String, Object> graduateSection,
            Map<String, Integer> personalityRatings
    ) {}

    public record AiChatMessage(
            String role,
            String content
    ) {}

    public record AiChatRequest(
            @jakarta.validation.constraints.NotBlank String jupasCode,
            @NotEmpty Map<String, String> grades,
            Map<String, Integer> workPriorityRanks,
            List<AiChatMessage> history,
            @jakarta.validation.constraints.NotBlank String question
    ) {}
}
