package com.rightpick.jupas.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Configuration
@ConfigurationProperties(prefix = "jupas.business")
public class JupasBusinessConfig {

    private Boolean weightBeforeBestN;
    private Double hkust6thBonusRatio;
    private Boolean polyu6thBonusWeighted;
    private Double safeDeltaFromMedian;
    private Double borderlineDeltaFromLq;
    private boolean apiKeyAuthEnabled = false;

    // HiRAG 独立端点（可选，优先于通用 LLM）
    private String hiragEndpoint = "";
    private String hiragApiKey = "";

    // OpenAI 兼容 LLM 配置（Agnes API Hub）
    private String llmBaseUrl = "";
    private String llmModelName = "agnes-2.5-flash";
    private List<String> llmApiKeys = new ArrayList<>();

    private List<String> scienceSubjects = new ArrayList<>();
    private List<String> categoryASubjects = new ArrayList<>();
    private List<String> professionalProgrammeKeywords = new ArrayList<>();
    private Map<String, List<String>> designatedSubjectsByCode = new HashMap<>();

    public Boolean getWeightBeforeBestN() { return weightBeforeBestN; }
    public void setWeightBeforeBestN(Boolean weightBeforeBestN) { this.weightBeforeBestN = weightBeforeBestN; }
    public Double getHkust6thBonusRatio() { return hkust6thBonusRatio; }
    public void setHkust6thBonusRatio(Double hkust6thBonusRatio) { this.hkust6thBonusRatio = hkust6thBonusRatio; }
    public Boolean getPolyu6thBonusWeighted() { return polyu6thBonusWeighted; }
    public void setPolyu6thBonusWeighted(Boolean polyu6thBonusWeighted) { this.polyu6thBonusWeighted = polyu6thBonusWeighted; }
    public Double getSafeDeltaFromMedian() { return safeDeltaFromMedian; }
    public void setSafeDeltaFromMedian(Double safeDeltaFromMedian) { this.safeDeltaFromMedian = safeDeltaFromMedian; }
    public Double getBorderlineDeltaFromLq() { return borderlineDeltaFromLq; }
    public void setBorderlineDeltaFromLq(Double borderlineDeltaFromLq) { this.borderlineDeltaFromLq = borderlineDeltaFromLq; }
    public boolean isApiKeyAuthEnabled() { return apiKeyAuthEnabled; }
    public void setApiKeyAuthEnabled(boolean apiKeyAuthEnabled) { this.apiKeyAuthEnabled = apiKeyAuthEnabled; }
    public String getHiragEndpoint() { return hiragEndpoint; }
    public void setHiragEndpoint(String hiragEndpoint) { this.hiragEndpoint = hiragEndpoint; }
    public String getHiragApiKey() { return hiragApiKey; }
    public void setHiragApiKey(String hiragApiKey) { this.hiragApiKey = hiragApiKey; }
    public String getLlmBaseUrl() { return llmBaseUrl; }
    public void setLlmBaseUrl(String llmBaseUrl) { this.llmBaseUrl = llmBaseUrl; }
    public String getLlmModelName() { return llmModelName; }
    public void setLlmModelName(String llmModelName) { this.llmModelName = llmModelName; }
    public List<String> getLlmApiKeys() { return llmApiKeys; }
    public void setLlmApiKeys(List<String> llmApiKeys) { this.llmApiKeys = llmApiKeys; }
    public List<String> getScienceSubjects() { return scienceSubjects; }
    public void setScienceSubjects(List<String> scienceSubjects) { this.scienceSubjects = scienceSubjects; }
    public List<String> getCategoryASubjects() { return categoryASubjects; }
    public void setCategoryASubjects(List<String> categoryASubjects) { this.categoryASubjects = categoryASubjects; }
    public List<String> getProfessionalProgrammeKeywords() { return professionalProgrammeKeywords; }
    public void setProfessionalProgrammeKeywords(List<String> professionalProgrammeKeywords) {
        this.professionalProgrammeKeywords = professionalProgrammeKeywords;
    }
    public Map<String, List<String>> getDesignatedSubjectsByCode() { return designatedSubjectsByCode; }
    public void setDesignatedSubjectsByCode(Map<String, List<String>> designatedSubjectsByCode) {
        this.designatedSubjectsByCode = designatedSubjectsByCode;
    }
}